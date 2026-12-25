package fr.guetteur;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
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
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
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

    /** Dans sa tanière, il se bat : grand pour de bon, il frappe le sol et fait tomber la voûte. */
    private static final EntityDataAccessor<Boolean> GARDIEN = SynchedEntityData.defineId(PereNoelEntity.class, EntityDataSerializers.BOOLEAN);
    /** Vrai pendant qu'il lève les bras, avant de frapper le sol. */
    private static final EntityDataAccessor<Boolean> LEVE = SynchedEntityData.defineId(PereNoelEntity.class, EntityDataSerializers.BOOLEAN);
    static final float VIE_GARDIEN = 260;
    private static final int ELAN = 22;
    private static final double RAYON_CHOC = 7.5;

    /** Ticks avant qu'il ne puisse frapper le sol, puis ticks écoulés bras levés ; -1 s'il ne frappe pas. */
    private int reposChoc = 80;
    private int elan = -1;
    /** Côté client : 0 bras baissés, 1 bras levés. */
    private float leve;
    private float levePrecedent;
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
        builder.define(GARDIEN, false);
        builder.define(LEVE, false);
    }

    public boolean geant() {
        return this.entityData.get(GEANT);
    }

    /** Fait de lui le maître de la tanière, avec les blessures qu'il lui restait. */
    void garder(float vie) {
        this.entityData.set(GEANT, true);
        this.entityData.set(GARDIEN, true);
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(VIE_GARDIEN);
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.27);
        this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        this.setHealth(vie);
        this.xpReward = 300;
        // Un seul visage en plein écran pour tout le combat.
        this.prochainJumpscare = 20 * 20;
    }

    public boolean gardien() {
        return this.entityData.get(GARDIEN);
    }

    public float leve(float delta) {
        return Mth.lerp(delta, this.levePrecedent, this.leve);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> donnee) {
        super.onSyncedDataUpdated(donnee);
        if (GARDIEN.equals(donnee)) {
            refreshDimensions();
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return gardien() ? EntityDimensions.scalable(1.5F, 4.4F).withEyeHeight(4) : super.getDefaultDimensions(pose);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            this.levePrecedent = this.leve;
            this.leve = Mth.approach(this.leve, this.entityData.get(LEVE) ? 1 : 0, this.entityData.get(LEVE) ? 0.07F : 0.34F);
        }
    }

    /** Le maître de la tanière met plusieurs secondes à s'écrouler. */
    @Override
    protected void tickDeath() {
        if (!gardien()) {
            super.tickDeath();
            return;
        }
        this.deathTime++;
        if (!(this.level() instanceof ServerLevel monde) || this.isRemoved()) {
            return;
        }
        if (this.deathTime == 8 || this.deathTime == 42) {
            this.playSound(this.deathTime == 8 ? Sons.HURLEMENT_NOEL : SoundEvents.RAVAGER_STEP, 3F, 0.6F);
        }
        if (this.deathTime == Epilogue.IMPACT) {
            this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 3F, 0.5F);
            monde.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()),
                    this.getX(), this.getY() + 0.2, this.getZ(), 220, 2.4, 0.2, 2.4, 0.2);
            monde.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.2, this.getZ(), 40, 2.2, 0.1, 2.2, 0.05);
        }
        if (this.deathTime >= Epilogue.GLACE) {
            monde.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 0.6, this.getZ(), 160, 2, 0.5, 2, 0.05);
            this.remove(RemovalReason.KILLED);
        }
    }

    /** Ticks écoulés depuis qu'il s'écroule, ou -1. */
    public float chute(float delta) {
        return gardien() && this.deathTime > 0 ? this.deathTime + delta : -1;
    }

    /** Pris dans la glace d'Anna, il craque : les coups portent deux fois plus. */
    @Override
    public boolean hurt(DamageSource source, float degats) {
        if (gardien() && source.is(DamageTypes.IN_WALL)) {
            return false;
        }
        boolean gele = gardien() && estGele();
        boolean touche = super.hurt(source, gele ? degats * 2 : degats);
        if (touche && gele && this.level() instanceof ServerLevel monde) {
            monde.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()),
                    this.getX(), this.getY() + 2, this.getZ(), 30, 0.6, 1.2, 0.6, 0.1);
            this.playSound(SoundEvents.GLASS_BREAK, 1.5F, 0.7F);
        }
        return touche;
    }

    private void combattre() {
        this.ticksEtat = 0;
        Player joueur = this.level().getNearestPlayer(this.getX(), this.getY(), this.getZ(), 40, e -> !e.isSpectator() && !((Player) e).isCreative());
        this.setTarget(joueur);
        if (joueur == null) {
            this.getNavigation().stop();
            return;
        }
        this.getLookControl().setLookAt(joueur, 90, 90);
        grelots();
        if (!enChasse()) {
            chasser();
        }
        if (this.elan >= 0) {
            this.getNavigation().stop();
            if (++this.elan >= ELAN) {
                this.elan = -1;
                this.entityData.set(LEVE, false);
                choc();
            }
            return;
        }
        if (--this.reposChoc <= 0 && this.distanceTo(joueur) < 11) {
            this.elan = 0;
            this.reposChoc = (this.getHealth() < VIE_GARDIEN / 2 ? 90 : 140) + this.random.nextInt(40);
            this.entityData.set(LEVE, true);
            this.playSound(Sons.SOUFFLE_NOEL, 3F, 0.8F);
        }
    }

    /** Ses poings s'abattent : tout ce qui touche terre est soulevé. Sauter au bon moment suffit à l'éviter. */
    private void choc() {
        ServerLevel monde = (ServerLevel) this.level();
        for (int i = 0; i < 60; i++) {
            double a = i * Math.PI / 30;
            double r = 1.5 + i % 3 * 2.6;
            BlockPos dessous = BlockPos.containing(this.getX() + Math.cos(a) * r, this.getY() - 0.5, this.getZ() + Math.sin(a) * r);
            BlockState etat = monde.getBlockState(dessous);
            monde.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, etat.isAir() ? Blocks.PACKED_ICE.defaultBlockState() : etat),
                    this.getX() + Math.cos(a) * r, this.getY() + 0.2, this.getZ() + Math.sin(a) * r, 4, 0.2, 0.3, 0.2, 0.1);
        }
        this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 2F, 0.6F);
        this.playSound(SoundEvents.RAVAGER_ROAR, 1.5F, 0.5F);
        for (ServerPlayer p : monde.getEntitiesOfClass(ServerPlayer.class, this.getBoundingBox().inflate(RAYON_CHOC, 1, RAYON_CHOC),
                e -> !e.isSpectator() && e.onGround() && this.distanceTo(e) < RAYON_CHOC)) {
            if (p.hurt(this.damageSources().mobAttack(this), 7 * Niveau.de(monde).force)) {
                Vec3 loin = p.position().subtract(this.position()).multiply(1, 0, 1).normalize();
                p.setDeltaMovement(loin.x * 0.7, 0.65, loin.z * 0.7);
                p.hurtMarked = true;
            }
        }
        if (this.getTarget() != null && this.getHealth() < VIE_GARDIEN * 0.6F) {
            stalactites(monde, this.getTarget());
        }
    }

    /** La voûte lâche autour du joueur ; un nuage de givre montre où, une seconde avant. */
    private void stalactites(ServerLevel monde, LivingEntity cible) {
        for (int i = 0; i < 6; i++) {
            BlockPos sol = cible.blockPosition().offset(i == 0 ? 0 : this.random.nextInt(9) - 4, 0, i == 0 ? 0 : this.random.nextInt(9) - 4);
            BlockPos haut = sol;
            while (haut.getY() < sol.getY() + 12 && monde.getBlockState(haut.above()).getCollisionShape(monde, haut.above()).isEmpty()) {
                haut = haut.above();
            }
            if (haut.getY() < sol.getY() + 4) {
                continue;
            }
            BlockPos depart = haut;
            for (int t = 0; t < 20; t += 5) {
                Evenements.apres(1 + t, () -> monde.sendParticles(ParticleTypes.SNOWFLAKE, sol.getX() + 0.5, sol.getY() + 0.2, sol.getZ() + 0.5, 12, 0.4, 0.1, 0.4, 0.01));
            }
            Evenements.apres(22 + i * 3, () -> {
                if (this.isAlive() && monde.isEmptyBlock(depart)) {
                    FallingBlockEntity bloc = FallingBlockEntity.fall(monde, depart, Blocks.PACKED_ICE.defaultBlockState());
                    bloc.setHurtsEntities(1.2F * Niveau.de(monde).force, 8);
                    bloc.disableDrop();
                }
            });
        }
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
        if (gardien()) {
            combattre();
            return;
        }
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
