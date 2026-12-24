package fr.guetteur;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public class LutinEntity extends HabitantEntity {
    public LutinEntity(EntityType<? extends LutinEntity> type, Level monde) {
        super(type, monde);
    }

    @Override
    protected EntityType<? extends RodeurEntity> monstre() {
        return Guetteur.LUTIN_HORREUR;
    }

    @Override
    protected String paroles() {
        return "parole.guetteur.lutin";
    }

    @Override
    protected int nombreParoles() {
        return 5;
    }

    @Override
    protected ItemStack cadeau() {
        return switch (this.random.nextInt(4)) {
            case 0 -> new ItemStack(Decorations.BLOCS.get("cadeau_or"));
            case 1 -> new ItemStack(Decorations.BLOCS.get("cadeau_bleu"));
            case 2 -> new ItemStack(Decorations.BLOCS.get("guirlande_lumineuse"), 4);
            default -> new ItemStack(Items.COOKIE, 2);
        };
    }

    @Override
    protected int rarete() {
        return 45;
    }

    @Override
    protected int rayon() {
        return 10;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VILLAGER_AMBIENT;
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
        return 1.7F + this.random.nextFloat() * 0.2F;
    }
}
