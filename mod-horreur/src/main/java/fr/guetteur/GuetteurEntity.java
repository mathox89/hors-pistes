package fr.guetteur;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Observe d'abord : figé quand on le regarde, il s'approche dès qu'on détourne les yeux.
 * Fixé trop longtemps, approché ou frappé, il disparaît ou se met en chasse.
 */
public class GuetteurEntity extends Monster {
    private static final EntityDataAccessor<Boolean> CHASSE =
            SynchedEntityData.defineId(GuetteurEntity.class, EntityDataSerializers.BOOLEAN);
    private static final TargetingConditions CIBLE = TargetingConditions.forCombat().range(48).ignoreLineOfSight();

    private static final int TICKS_AVANT_REACTION = 60;
    private static final int DUREE_OBSERVATION = 20 * 60;
    private static final int DUREE_CHASSE = 20 * 20;
    private static final double DISTANCE_CHASSE = 4.5;
    private static final double DISTANCE_TALISMAN = 8;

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

        if (this.level().isDay() && this.level().canSeeSky(this.blockPosition())) {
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

        if (this.distanceTo(joueur) < DISTANCE_TALISMAN && joueur instanceof ServerPlayer sp && TalismanItem.proteger(sp, 25)) {
            disparaitre();
            return;
        }

        this.getLookControl().setLookAt(joueur, 90, 90);
        if (enChasse()) {
            if (this.ticksEtat > DUREE_CHASSE) {
                disparaitre();
            }
        } else {
            observer(joueur);
        }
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
