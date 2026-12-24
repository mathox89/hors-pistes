package fr.guetteur;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Petit, rapide et bondissant : il rit, puis il saute au visage. */
public class LutinHorreurEntity extends RodeurEntity {
    public LutinHorreurEntity(EntityType<? extends LutinHorreurEntity> type, Level monde) {
        super(type, monde);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder attributs() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24)
                .add(Attributes.MOVEMENT_SPEED, 0.31)
                .add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new LeapAtTargetGoal(this, 0.42F) {
            @Override
            public boolean canUse() {
                return enChasse() && super.canUse();
            }
        });
    }

    @Override
    protected void observer(Player joueur) {
        this.getLookControl().setLookAt(joueur, 90, 90);
        if (this.tickCount % 60 == 0) {
            rire(0.8F);
        }
        if (this.tickCount % 10 == 0) {
            this.getNavigation().moveTo(joueur, 0.7);
        }
        if (this.distanceTo(joueur) < 8 || this.ticksEtat > 20 * 25) {
            chasser();
        }
    }

    @Override
    protected void poursuivre(Player joueur) {
        if (this.ticksEtat % 45 == 0) {
            rire(1.2F);
        }
    }

    private void rire(float volume) {
        this.playSound(SoundEvents.WITCH_CELEBRATE, volume, 1.7F + this.random.nextFloat() * 0.25F);
    }

    @Override
    protected void apresCoup(ServerPlayer joueur) {
    }

    @Override
    protected int dureeChasse() {
        return 20 * 35;
    }

    @Override
    protected int usureTalisman() {
        return 20;
    }

    @Override
    protected void crier() {
        rire(2F);
        this.playSound(SoundEvents.FOX_SCREECH, 1.5F, 0.6F);
    }

    @Override
    protected int visage() {
        return 3;
    }

    @Override
    protected float gardePlafond() {
        return 0;
    }

    @Override
    protected Item remede() {
        return Quetes.objet("sucre_orge");
    }

    @Override
    protected EntityType<? extends HabitantEntity> gentil() {
        return Guetteur.LUTIN;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITCH_AMBIENT;
    }

    @Override
    public float getVoicePitch() {
        return 1.8F;
    }
}
