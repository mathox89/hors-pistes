package fr.guetteur;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Observe d'abord : figé quand on le regarde, il s'approche dès qu'on détourne les yeux.
 * Fixé trop longtemps, approché ou frappé, il disparaît ou se met en chasse.
 */
public class GuetteurEntity extends Monster {
    private static final EntityDataAccessor<Boolean> CHASSE =
            SynchedEntityData.defineId(GuetteurEntity.class, EntityDataSerializers.BOOLEAN);
    private static final TargetingConditions CIBLE = TargetingConditions.forCombat().range(80).ignoreLineOfSight();

    private static final int TICKS_AVANT_REACTION = 60;
    private static final int DUREE_OBSERVATION = 20 * 60;
    private static final int DUREE_CHASSE = 20 * 20;
    private static final double DISTANCE_CHASSE = 4.5;
    private static final double DISTANCE_TALISMAN = 8;

    /** Phase 0 : il observe seulement. 1 : il attaque. 2 : il force portes et vitres. 3 : il est plus rapide. */
    private int phase = 1;
    /** Silhouette lointaine : visible même de jour, s'évanouit dès qu'on la fixe ou l'approche. */
    private boolean lointain;
    /** Côté client : 0 debout, 1 plié sous un plafond bas. */
    private float courbure;
    private float courburePrecedente;
    private int ticksFixe;
    private int ticksEtat;

    public GuetteurEntity(EntityType<? extends GuetteurEntity> type, Level monde) {
        super(type, monde);
        this.xpReward = 15;
    }

    public static AttributeSupplier.Builder attributs() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CHASSE, false);
    }

    public boolean enChasse() {
        return this.entityData.get(CHASSE);
    }

    void definirPhase(int phase) {
        this.phase = phase;
        // Les portes en bois comptent alors comme des passages : il s'y dirige pour les briser.
        ((GroundPathNavigation) this.getNavigation()).setCanOpenDoors(phase >= 2);
        if (phase >= 3) {
            this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.36);
        }
    }

    void rendreLointain() {
        this.lointain = true;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            this.courburePrecedente = this.courbure;
            AABB boite = this.getBoundingBox();
            boolean plafondBas = !this.level().noCollision(this, boite.setMinY(boite.maxY).setMaxY(boite.maxY + 0.75));
            this.courbure = Mth.approach(this.courbure, plafondBas ? 1 : 0, 0.2F);
        }
    }

    public float courbure(float delta) {
        return Mth.lerp(delta, this.courburePrecedente, this.courbure);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, true) {
            @Override
            public boolean canUse() {
                return enChasse() && super.canUse();
            }
        });
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.ticksEtat++;

        if (!this.lointain && this.level().isDay() && this.level().canSeeSky(this.blockPosition())) {
            disparaitre();
            return;
        }

        Player joueur = this.level().getNearestPlayer(CIBLE, this);
        this.setTarget(joueur);
        if (joueur == null) {
            this.getNavigation().stop();
            if (this.ticksEtat > DUREE_CHASSE) {
                disparaitre();
            }
            return;
        }

        if (this.lointain) {
            hanter(joueur);
            return;
        }

        if (this.distanceTo(joueur) < DISTANCE_TALISMAN && joueur instanceof ServerPlayer sp && TalismanItem.proteger(sp, 25)) {
            disparaitre();
            return;
        }

        this.getLookControl().setLookAt(joueur, 90, 90);
        if (enChasse()) {
            if (this.ticksEtat > DUREE_CHASSE) {
                disparaitre();
            } else if (this.phase >= 2 && this.ticksEtat % 12 == 0) {
                forcerPassage(joueur);
            }
        } else {
            observer(joueur);
        }
    }

    private void hanter(Player joueur) {
        this.getLookControl().setLookAt(joueur, 90, 90);
        this.setYBodyRot(this.getYHeadRot());
        if (alignementRegard(joueur) > 0.985 && joueur.hasLineOfSight(this)) {
            this.ticksFixe++;
        }
        if (this.ticksFixe > 30 || this.distanceTo(joueur) < 14 || this.ticksEtat > 20 * 40) {
            disparaitre();
        }
    }

    /** Brise portes, vitres et feuillages qui le séparent de sa proie. */
    private void forcerPassage(Player joueur) {
        if (!(this.level() instanceof ServerLevel monde) || !Evenements.peutModifier(monde)) {
            return;
        }
        Path chemin = this.getNavigation().getPath();
        if (chemin != null && !chemin.isDone()) {
            BlockPos etape = chemin.getNextNodePos();
            if (etape.distToCenterSqr(this.position()) < 6 && (briser(monde, etape) || briser(monde, etape.above()))) {
                return;
            }
        }
        Vec3 direction = joueur.position().subtract(this.position()).multiply(1, 0, 1).normalize();
        for (double avance = 0; avance <= 1.5; avance += 0.5) {
            for (int dy = 0; dy < 3; dy++) {
                if (briser(monde, BlockPos.containing(this.position().add(direction.scale(avance)).add(0, dy, 0)))) {
                    return;
                }
            }
        }
    }

    private boolean briser(ServerLevel monde, BlockPos pos) {
        if (!Evenements.cassable(monde.getBlockState(pos))) {
            return false;
        }
        monde.destroyBlock(pos, true, this);
        this.playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1F, 0.7F);
        return true;
    }

    private void observer(Player joueur) {
        double alignement = alignementRegard(joueur);
        boolean visible = alignement > 0.6 && joueur.hasLineOfSight(this);

        if (visible) {
            this.getNavigation().stop();
            // Le corps suit le regard : il reste toujours tourné vers sa proie.
            this.setYBodyRot(this.getYHeadRot());
        } else if (this.tickCount % 10 == 0) {
            this.getNavigation().moveTo(joueur, 0.8);
        }

        if (visible && alignement > 0.97) {
            this.ticksFixe++;
        }
        if (this.distanceTo(joueur) < DISTANCE_CHASSE) {
            chasser();
        } else if (this.ticksFixe > TICKS_AVANT_REACTION) {
            if (this.random.nextBoolean()) {
                chasser();
            } else {
                disparaitre();
            }
        } else if (this.ticksEtat > DUREE_OBSERVATION) {
            disparaitre();
        }
    }

    /** 1 = le joueur regarde droit vers lui, -1 = il lui tourne le dos. */
    private double alignementRegard(Player joueur) {
        Vec3 vers = this.getEyePosition().subtract(joueur.getEyePosition()).normalize();
        return joueur.getViewVector(1F).dot(vers);
    }

    private void chasser() {
        if (enChasse()) {
            return;
        }
        if (this.phase == 0 || this.lointain) {
            disparaitre();
            return;
        }
        this.entityData.set(CHASSE, true);
        this.ticksEtat = 0;
        this.playSound(SoundEvents.ENDERMAN_SCREAM, 2F, 0.5F);
    }

    private void disparaitre() {
        if (this.level() instanceof ServerLevel monde) {
            monde.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1.3, this.getZ(), 40, 0.25, 0.8, 0.25, 0.01);
            this.playSound(SoundEvents.ENDERMAN_TELEPORT, 0.8F, 0.4F);
        }
        this.discard();
    }

    @Override
    public boolean doHurtTarget(Entity cible) {
        boolean touche = super.doHurtTarget(cible);
        if (touche && cible instanceof ServerPlayer joueur) {
            joueur.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
            if (joueur.isAlive()) {
                GestionPeur.definir(joueur, GestionPeur.lire(joueur) + 20);
            }
            if (joueur.serverLevel().getGameRules().getBoolean(Guetteur.JUMPSCARES)
                    && ServerPlayNetworking.canSend(joueur, JumpscarePayload.TYPE)) {
                ServerPlayNetworking.send(joueur, new JumpscarePayload());
            }
            disparaitre();
        }
        return touche;
    }

    @Override
    public boolean hurt(DamageSource source, float degats) {
        boolean blesse = super.hurt(source, degats);
        if (blesse && !this.level().isClientSide && this.isAlive() && source.getEntity() instanceof LivingEntity) {
            chasser();
        }
        return blesse;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return enChasse() ? SoundEvents.WARDEN_ANGRY : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WARDEN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WARDEN_DEATH;
    }
}
