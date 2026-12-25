package fr.guetteur;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Habitant paisible de la montagne. La nuit, quand un joueur s'approche, il peut se figer, le fixer,
 * puis devenir le monstre qu'il cache ; il redevient lui-même à la fin de la chasse ou une fois vaincu.
 */
public abstract class HabitantEntity extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> FIGE = SynchedEntityData.defineId(HabitantEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int DUREE_FIGE = 60;
    private static final double PORTEE = 9;

    private BlockPos maison;
    private int fige;
    /** Tant que ce délai court, il ne peut pas se transformer à nouveau. */
    private int repit;
    private long dernierCadeau = Long.MIN_VALUE;

    protected HabitantEntity(EntityType<? extends HabitantEntity> type, Level monde) {
        super(type, monde);
        ((GroundPathNavigation) this.getNavigation()).setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder attributs(double vitesse) {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, vitesse);
    }

    protected abstract EntityType<? extends RodeurEntity> monstre();

    /** Préfixe des phrases dans les fichiers de langue ; elles sont numérotées à partir de 0. */
    protected abstract String paroles();

    protected abstract int nombreParoles();

    protected abstract ItemStack cadeau();

    /** Une chance sur ce nombre, tirée chaque seconde. */
    protected abstract int rarete();

    protected abstract int rayon();

    protected void apresTransformation(ServerPlayer joueur, RodeurEntity monstre) {
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FIGE, false);
    }

    public boolean estFige() {
        return this.entityData.get(FIGE);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.5));
        this.goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 1));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 6, 0.05F));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85, 0.004F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    void habiter(BlockPos pos, int repit) {
        this.maison = pos;
        this.repit = repit;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.maison == null) {
            this.maison = this.blockPosition();
        }
        if (!this.hasRestriction()) {
            this.restrictTo(this.maison, rayon());
        }
        if (this.repit > 0) {
            this.repit--;
        }
        if (this.fige > 0) {
            figer();
        } else if (this.tickCount % 20 == 0 && this.repit == 0 && this.level().isNight() && this.random.nextInt(rarete()) == 0) {
            ServerPlayer proie = proie();
            if (proie != null) {
                commencer();
            }
        }
    }

    private ServerPlayer proie() {
        ServerLevel monde = (ServerLevel) this.level();
        if (monde.getDifficulty() == Difficulty.PEACEFUL || !monde.getGameRules().getBoolean(Guetteur.NOEL)) {
            return null;
        }
        return monde.getNearestPlayer(this.getX(), this.getY(), this.getZ(), PORTEE, j -> j instanceof Player p && !p.isCreative() && !p.isSpectator()
                && this.hasLineOfSight(p)) instanceof ServerPlayer j && !Renouveau.paisible(j) ? j : null;
    }

    private void commencer() {
        this.fige = DUREE_FIGE;
        this.entityData.set(FIGE, true);
        this.playSound(SoundEvents.SCULK_CLICKING, 1.2F, 0.5F);
    }

    /** Il ne bouge plus et ne quitte plus le joueur des yeux. S'éloigner à temps suffit à l'arrêter. */
    private void figer() {
        this.getNavigation().stop();
        ServerPlayer proie = proie();
        if (proie == null) {
            this.fige = 0;
            this.repit = 200;
            this.entityData.set(FIGE, false);
            return;
        }
        this.getLookControl().setLookAt(proie, 90, 90);
        this.fige--;
        if (this.fige % 15 == 0) {
            GestionPeur.son(proie, SoundEvents.WARDEN_HEARTBEAT, this.position(), 1F, 1F);
        }
        if (this.fige == 0) {
            devenirMonstre(proie);
        }
    }

    /** Renvoie le monstre, ou null s'il n'a pas pu apparaître. */
    RodeurEntity devenirMonstre(ServerPlayer proie) {
        ServerLevel monde = (ServerLevel) this.level();
        RodeurEntity m = monstre().create(monde);
        if (m == null) {
            return null;
        }
        GestionPeur.creer(m, proie, this.blockPosition(), Math.max(1, GestionPeur.phase(proie)));
        m.moveTo(this.position());
        m.origine = this.maison == null ? this.blockPosition() : this.maison;
        m.setCustomName(this.getCustomName());
        if (!monde.addFreshEntity(m)) {
            return null;
        }
        monde.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.8, this.getZ(), 30, 0.25, 0.5, 0.25, 0.02);
        m.chasser();
        GestionPeur.sursauter(proie, m);
        apresTransformation(proie, m);
        this.discard();
        return m;
    }

    @Override
    protected InteractionResult mobInteract(Player joueur, InteractionHand main) {
        if (main != InteractionHand.MAIN_HAND || estFige()) {
            return InteractionResult.PASS;
        }
        if (!this.level().isClientSide) {
            this.getLookControl().setLookAt(joueur, 60, 60);
            // La nuit, ses phrases changent de ton.
            String cle = paroles() + (this.level().isNight() ? ".nuit." : ".jour.") + this.random.nextInt(nombreParoles());
            joueur.displayClientMessage(Component.empty().append(this.getDisplayName().copy().withStyle(ChatFormatting.GOLD))
                    .append(" : ").append(Component.translatable(cle, joueur.getName())), false);
            this.playSound(getAmbientSound(), 1F, this.getVoicePitch());
            long jour = this.level().getDayTime() / 24000;
            if (this.dernierCadeau != jour && this.level().isDay()) {
                this.dernierCadeau = jour;
                this.spawnAtLocation(cadeau(), 0.8F);
            }
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    /** Le frapper la nuit le réveille aussitôt. */
    @Override
    public boolean hurt(DamageSource source, float degats) {
        boolean blesse = super.hurt(source, degats);
        if (blesse && this.isAlive() && this.level() instanceof ServerLevel monde && monde.isNight() && this.fige == 0
                && source.getEntity() instanceof ServerPlayer && proie() != null) {
            commencer();
        }
        return blesse;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        if (this.maison != null) {
            nbt.put("Maison", NbtUtils.writeBlockPos(this.maison));
        }
        nbt.putInt("Repit", this.repit);
        nbt.putLong("DernierCadeau", this.dernierCadeau);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        this.maison = NbtUtils.readBlockPos(nbt, "Maison").orElse(null);
        this.repit = nbt.getInt("Repit");
        this.dernierCadeau = nbt.contains("DernierCadeau") ? nbt.getLong("DernierCadeau") : Long.MIN_VALUE;
    }

    @Override
    protected abstract SoundEvent getAmbientSound();
}
