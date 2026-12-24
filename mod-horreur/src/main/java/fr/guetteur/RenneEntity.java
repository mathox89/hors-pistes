package fr.guetteur;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Vit en harde dans la neige. Fuit les créatures de la nuit : un troupeau qui détale est un avertissement. */
public class RenneEntity extends Animal {
    public RenneEntity(EntityType<? extends RenneEntity> type, Level monde) {
        super(type, monde);
    }

    public static AttributeSupplier.Builder attributs() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.STEP_HEIGHT, 1.05);
    }

    static boolean peutApparaitre(EntityType<RenneEntity> type, LevelAccessor monde, MobSpawnType raison, BlockPos pos, RandomSource hasard) {
        BlockState sol = monde.getBlockState(pos.below());
        BlockState place = monde.getBlockState(pos);
        return (sol.is(BlockTags.DIRT) || sol.is(BlockTags.SNOW))
                && !(place.is(Blocks.SNOW) && place.getValue(SnowLayerBlock.LAYERS) > 7)
                && monde.getRawBrightness(pos, 0) > 8;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.9));
        this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, RodeurEntity.class, 20, 1.5, 1.9));
        this.goalSelector.addGoal(3, new BreedGoal(this, 1));
        this.goalSelector.addGoal(4, new TemptGoal(this, 1.15, this::isFood, false));
        this.goalSelector.addGoal(5, new FollowParentGoal(this, 1.15));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.9));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, net.minecraft.world.entity.player.Player.class, 9));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean isFood(ItemStack pile) {
        return pile.is(Items.CARROT) || pile.is(Items.WHEAT) || pile.is(Items.APPLE);
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel monde, AgeableMob autre) {
        return Guetteur.RENNE.create(monde);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState etat) {
        super.playStepSound(pos, etat);
        if (this.random.nextInt(3) == 0) {
            this.playSound(Sons.GRELOTS, 0.12F, 1.5F + this.random.nextFloat() * 0.2F);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return this.random.nextInt(3) == 0 ? SoundEvents.HORSE_BREATHE : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GOAT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GOAT_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.75F;
    }
}
