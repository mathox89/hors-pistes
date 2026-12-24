package fr.guetteur;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lent, massif et annoncé par ses grelots. Il vient droit sur sa proie et ne se lasse pas,
 * mais un biscuit posé au sol suffit à le distraire.
 */
public class PereNoelEntity extends RodeurEntity {
    private static final int DUREE_REPAS = 20 * 8;

    /** Dans la forêt, c'est un géant : seule son apparence change, il se faufile toujours entre les arbres. */
    private static final EntityDataAccessor<Boolean> GEANT = SynchedEntityData.defineId(PereNoelEntity.class, EntityDataSerializers.BOOLEAN);
    /** Au-delà, sa voix n'est plus qu'un écho entre les arbres. */
    private static final double LOIN = 25;

    private int repas;

    public PereNoelEntity(EntityType<? extends PereNoelEntity> type, Level monde) {
        super(type, monde);
        this.xpReward = 40;
    }

    public static AttributeSupplier.Builder attributs() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 9)
                .add(Attributes.ATTACK_KNOCKBACK, 1.2)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GEANT, false);
    }

    public boolean geant() {
        return this.entityData.get(GEANT);
    }

    @Override
    void defiler(Vec3 cap, RodeurEntity meneur, double retard) {
        super.defiler(cap, meneur, retard);
        this.entityData.set(GEANT, true);
    }

    /** Il dépasse largement de sa boîte de collision : sans cela, il disparaîtrait au bord de l'écran. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return geant() ? super.getBoundingBoxForCulling().inflate(2.5, 4, 2.5) : super.getBoundingBoxForCulling();
    }

    /** Le géant ne se baisse pas : il écarte les branches. */
    @Override
    protected float gardePlafond() {
        return geant() ? 0 : super.gardePlafond();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState etat) {
        super.playStepSound(pos, etat);
        if (geant()) {
            this.playSound(SoundEvents.RAVAGER_STEP, 1.6F, 0.5F);
        }
    }

    @Override
    protected void customServerAiStep() {
        if (enCortege()) {
            grelots();
        } else if (this.tickCount == 20) {
            // Il s'annonce : on l'entend rire avant de le voir.
            this.playSound(Sons.RIRE_NOEL, 3F, 1F);
        }
        if (this.repas > 0) {
            manger();
            return;
        }
        super.customServerAiStep();
    }

    private void manger() {
        this.repas--;
        this.getNavigation().stop();
        if (this.repas % 6 == 0 && this.level() instanceof ServerLevel monde) {
            this.playSound(SoundEvents.GENERIC_EAT, 1F, 0.5F);
            monde.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.COOKIE)),
                    this.getX(), this.getEyeY(), this.getZ(), 5, 0.2, 0.2, 0.2, 0.05);
        }
    }

    @Override
    protected void saluer(double distance) {
        // Le volume règle surtout la portée : plus il approche, plus on l'entend fort.
        this.playSound(distance > LOIN ? Sons.JOYEUX_NOEL_LOIN : Sons.JOYEUX_NOEL, 4F, 0.97F + this.random.nextFloat() * 0.06F);
    }

    @Override
    protected void observer(Player joueur) {
        this.getLookControl().setLookAt(joueur, 30, 30);
        grelots();
        if (chercherGourmandise()) {
            return;
        }
        if (tenuADistance(joueur)) {
            this.getNavigation().stop();
            if (this.ticksEtat > 20 * 60) {
                disparaitre();
            }
            return;
        }
        if (this.tickCount % 10 == 0) {
            this.getNavigation().moveTo(joueur, 0.75);
        }
        boolean repere = this.distanceTo(joueur) < 14 && this.hasLineOfSight(joueur);
        if (repere || this.distanceTo(joueur) < 5 || this.ticksEtat > 20 * 45) {
            chasser();
        }
    }

    @Override
    protected void poursuivre(Player joueur) {
        grelots();
        if (!chercherGourmandise() && tenuADistance(joueur)) {
            cesserChasse();
        }
    }

    /** Pendant son chapitre, le talisman l'arrête à quelques pas : le temps de lui jeter un biscuit. */
    private boolean tenuADistance(Player joueur) {
        return joueur instanceof ServerPlayer sp && attenduePar(sp) && this.distanceTo(joueur) < 7
                && sp.getInventory().contains(pile -> pile.is(Guetteur.TALISMAN));
    }

    /** De plus en plus rapprochés quand il charge. */
    private void grelots() {
        if (this.tickCount % (enChasse() ? 11 : 28) == 0) {
            this.playSound(Sons.GRELOTS, 1.6F, 0.8F + this.random.nextFloat() * 0.15F);
        }
    }

    /** Renvoie true s'il va chercher ou mange une friandise tombée au sol. */
    private boolean chercherGourmandise() {
        List<ItemEntity> friandises = this.level().getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(10, 4, 10),
                e -> e.getItem().is(Items.COOKIE) || e.getItem().is(Items.CAKE) || e.getItem().is(Items.PUMPKIN_PIE));
        ItemEntity cible = friandises.stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (cible == null) {
            return false;
        }
        if (enChasse()) {
            cesserChasse();
        }
        if (this.distanceTo(cible) < 1.8) {
            cible.getItem().shrink(1);
            if (cible.getItem().isEmpty()) {
                cible.discard();
            }
            this.repas = DUREE_REPAS;
            if (this.level().getNearestPlayer(this, 32) instanceof ServerPlayer joueur) {
                Histoire.laisserIndice(this, joueur, Histoire.ANSELME);
            }
        } else {
            this.getNavigation().moveTo(cible, 1);
        }
        return true;
    }

    @Override
    protected void apresCoup(ServerPlayer joueur) {
    }

    @Override
    protected int dureeChasse() {
        return 20 * 60;
    }

    @Override
    protected int usureTalisman() {
        return 60;
    }

    @Override
    protected void crier() {
        // Un « ho ho ho » qui tourne mal.
        this.playSound(Sons.HURLEMENT_NOEL, 3F, 0.95F + this.random.nextFloat() * 0.1F);
    }

    @Override
    protected int visage() {
        return 1;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return this.repas == 0 && this.random.nextInt(5) < 2 ? Sons.RIRE_NOEL : Sons.SOUFFLE_NOEL;
    }

    /** Ses râles sont longs : on les espace pour qu'ils ne se chevauchent pas. */
    @Override
    public int getAmbientSoundInterval() {
        return 110;
    }

    @Override
    public void playAmbientSound() {
        if (enCortege()) {
            return; // Seulement les grelots et sa voix.
        }
        this.playSound(getAmbientSound(), 2F, 0.96F + this.random.nextFloat() * 0.08F);
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }
}
