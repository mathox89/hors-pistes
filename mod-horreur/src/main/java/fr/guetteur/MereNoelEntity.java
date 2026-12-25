package fr.guetteur;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public class MereNoelEntity extends HabitantEntity {
    public MereNoelEntity(EntityType<? extends MereNoelEntity> type, Level monde) {
        super(type, monde);
    }

    @Override
    protected EntityType<? extends RodeurEntity> monstre() {
        return Guetteur.MERE_NOEL_HORREUR;
    }

    @Override
    protected String paroles() {
        return "parole.guetteur.mere_noel";
    }

    @Override
    protected int nombreParoles() {
        return 4;
    }

    /** Les biscuits servent aussi à distraire le père Noël. */
    @Override
    protected ItemStack cadeau() {
        return this.random.nextBoolean() ? new ItemStack(Guetteur.CHOCOLAT, 2) : new ItemStack(Items.COOKIE, 6);
    }

    @Override
    protected int rarete() {
        return 25;
    }

    @Override
    protected int rayon() {
        return 7;
    }

    /** Une fois sur trois, son mari répond à son cri. */
    @Override
    protected void apresTransformation(ServerPlayer joueur, RodeurEntity monstre) {
        if (this.random.nextInt(3) == 0) {
            GestionPeur.placer(joueur, Creature.PERE_NOEL, 12, 24, 7, 1);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 1.25F;
    }
}
