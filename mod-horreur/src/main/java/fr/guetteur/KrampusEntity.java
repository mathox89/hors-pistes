package fr.guetteur;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/** Rapide et bondissant, il traîne ses chaînes. Il ne supporte pas la lumière des torches et des lanternes. */
public class KrampusEntity extends RodeurEntity {
    private static final int LUMIERE_INSUPPORTABLE = 10;
    private static final int DELAI_LANTERNE = 20 * 3;
    private static final int COUPS_MAX = 3;
    private static final int RECULS_MAX = 3;

    private int coups;
    private int reculs;
    private int fuite;

    public KrampusEntity(EntityType<? extends KrampusEntity> type, Level monde) {
        super(type, monde);
        this.xpReward = 25;
    }

    public static AttributeSupplier.Builder attributs() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 50)
                .add(Attributes.MOVEMENT_SPEED, 0.36)
                .add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.SAFE_FALL_DISTANCE, 12)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new LeapAtTargetGoal(this, 0.45F) {
            @Override
            public boolean canUse() {
                return enChasse() && super.canUse();
            }
        });
    }

    @Override
    protected void observer(Player joueur) {
        if (this.fuite > 0) {
            this.fuite--;
            fuir(joueur);
            return;
        }
        this.getLookControl().setLookAt(joueur, 90, 90);
        this.setYBodyRot(this.getYHeadRot());
        chaines(25);
        // Quelques secondes tapi dans le noir, le temps qu'on entende les chaînes.
        if (this.ticksEtat > (this.reculs > 0 ? 130 : 70) || this.distanceTo(joueur) < 7) {
            chasser();
        }
    }

    @Override
    protected void poursuivre(Player joueur) {
        chaines(7);
        // Pendant son chapitre, il finit par lâcher la lanterne même si personne n'a de torche.
        if (this.ticksEtat > DELAI_LANTERNE && joueur instanceof ServerPlayer sp) {
            Histoire.laisserIndice(this, sp, Histoire.KRAMPUS);
        }
        if (this.level().getBrightness(LightLayer.BLOCK, this.blockPosition()) >= LUMIERE_INSUPPORTABLE) {
            reculer(joueur);
        }
    }

    @Override
    protected boolean attenduePar(ServerPlayer joueur) {
        return super.attenduePar(joueur) || Histoire.chapitre(joueur) == Histoire.REPAIRE;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (source.getEntity() instanceof ServerPlayer sp) {
            Histoire.laisserIndice(this, sp, Histoire.KRAMPUS);
            Histoire.laisserIndice(this, sp, Histoire.REPAIRE);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float degats) {
        boolean blesse = super.hurt(source, degats);
        if (blesse && source.getEntity() instanceof ServerPlayer sp) {
            Histoire.laisserIndice(this, sp, Histoire.KRAMPUS);
        }
        return blesse;
    }

    private void reculer(Player joueur) {
        this.playSound(SoundEvents.GOAT_SCREAMING_HURT, 1.5F, 0.5F);
        if (joueur instanceof ServerPlayer sp) {
            Histoire.laisserIndice(this, sp, Histoire.KRAMPUS);
            Histoire.laisserIndice(this, sp, Histoire.REPAIRE);
        }
        if (++this.reculs > RECULS_MAX) {
            disparaitre();
            return;
        }
        cesserChasse();
        this.fuite = 80;
    }

    private void fuir(Player joueur) {
        if (this.getNavigation().isInProgress()) {
            return;
        }
        Vec3 refuge = DefaultRandomPos.getPosAway(this, 16, 6, joueur.position());
        if (refuge != null) {
            this.getNavigation().moveTo(refuge.x, refuge.y, refuge.z, 1.3);
        }
    }

    private void chaines(int intervalle) {
        if (this.tickCount % intervalle == 0) {
            this.playSound(Sons.CHAINES, 1.3F, 0.75F + this.random.nextFloat() * 0.2F);
        }
    }

    @Override
    protected void apresCoup(ServerPlayer joueur) {
        joueur.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
        if (++this.coups >= COUPS_MAX) {
            disparaitre();
        }
    }

    @Override
    protected int dureeChasse() {
        return 20 * 30;
    }

    @Override
    protected int usureTalisman() {
        return 40;
    }

    @Override
    protected void crier() {
        this.playSound(SoundEvents.GOAT_SCREAMING_PREPARE_RAM, 2F, 0.5F);
    }

    @Override
    protected SoundEvent musique() {
        return Sons.MUSIQUE_NOEL;
    }

    @Override
    protected int visage() {
        return 2;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.GOAT_SCREAMING_AMBIENT;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }
}
