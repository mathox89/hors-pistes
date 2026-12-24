package fr.guetteur;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Silencieuse tant qu'on la regarde de loin ; ses coups de rouleau étourdissent. */
public class MereNoelHorreurEntity extends RodeurEntity {
    public MereNoelHorreurEntity(EntityType<? extends MereNoelHorreurEntity> type, Level monde) {
        super(type, monde);
        this.xpReward = 30;
    }

    public static AttributeSupplier.Builder attributs() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 50)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.ATTACK_KNOCKBACK, 0.6)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }

    @Override
    protected void observer(Player joueur) {
        this.getLookControl().setLookAt(joueur, 30, 30);
        if (this.tickCount % 90 == 0) {
            // Elle fredonne.
            this.playSound(SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM, 1.2F, 0.5F);
        }
        if (this.tickCount % 10 == 0) {
            this.getNavigation().moveTo(joueur, 0.6);
        }
        if (this.distanceTo(joueur) < 9 || this.ticksEtat > 20 * 35) {
            chasser();
        }
    }

    @Override
    protected void apresCoup(ServerPlayer joueur) {
        joueur.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0));
        joueur.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1));
    }

    @Override
    protected int dureeChasse() {
        return 20 * 45;
    }

    @Override
    protected int usureTalisman() {
        return 45;
    }

    @Override
    protected void crier() {
        this.playSound(SoundEvents.WITCH_CELEBRATE, 2F, 0.55F);
        this.playSound(SoundEvents.GHAST_SCREAM, 1F, 0.6F);
    }

    @Override
    protected int visage() {
        return 4;
    }

    @Override
    protected Item remede() {
        return Quetes.objet("boule_neige");
    }

    @Override
    protected EntityType<? extends HabitantEntity> gentil() {
        return Guetteur.MERE_NOEL;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITCH_AMBIENT;
    }

    @Override
    public float getVoicePitch() {
        return 0.65F;
    }
}
