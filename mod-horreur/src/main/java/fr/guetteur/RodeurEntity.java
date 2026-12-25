package fr.guetteur;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Base des créatures du mod : approche, traque, portes brisées, passages bas et disparition au jour. */
public abstract class RodeurEntity extends Monster {
    private static final EntityDataAccessor<Boolean> CHASSE =
            SynchedEntityData.defineId(RodeurEntity.class, EntityDataSerializers.BOOLEAN);
    private static final TargetingConditions CIBLE = TargetingConditions.forCombat().range(80).ignoreLineOfSight();
    private static final double DISTANCE_TALISMAN = 8;
    private static final int DUREE_MUSIQUE = 20 * 54;
    private static final int DELAI_JUMPSCARE = 200;

    /** Phase 0 : il observe seulement. 1 : il attaque. 2 : il force portes et vitres. 3 : il est plus rapide. */
    protected int phase = 1;
    protected int ticksEtat;
    /** L'histoire ne fait tomber qu'un indice par créature. */
    boolean indiceLaisse;
    /** Maison de l'habitant qu'il était avant sa transformation ; null s'il est né de la nuit. */
    BlockPos origine;
    protected int prochainJumpscare;
    /** Côté client : 0 debout, 1 plié sous un plafond bas. */
    private float courbure;
    private float courburePrecedente;

    /** Cap suivi en cortège ; null hors cortège. Il traverse la forêt sans se soucier de personne, et n'est jamais sauvegardé. */
    private Vec3 cap;
    /** Celui que l'on suit en cortège, et de combien on traîne ; null pour celui qui mène. */
    private RodeurEntity meneur;
    private double retard;
    /** Ticks écoulés depuis qu'un joueur s'est approché du cortège. */
    private int salut;
    /** Ticks passés arrêté entre les arbres à fixer le joueur ; il ne le fait qu'une fois. */
    private int arret;
    /** Vrai une fois arrivé à hauteur du joueur. */
    private boolean croise;
    /** Où il était une seconde plus tôt, et depuis combien de secondes il piétine. */
    private Vec3 trace = Vec3.ZERO;
    private int coince;
    /** Ticks à passer pris dans la glace. */
    private int gel;

    protected RodeurEntity(EntityType<? extends RodeurEntity> type, Level monde) {
        super(type, monde);
        this.xpReward = 15;
    }

    /** Appelé à chaque tick tant qu'il ne chasse pas. */
    protected abstract void observer(Player joueur);

    /** Appelé à chaque tick pendant la chasse. */
    protected void poursuivre(Player joueur) {
    }

    /** Appelé quand un coup a touché un joueur encore en vie ou non. */
    protected abstract void apresCoup(ServerPlayer joueur);

    protected abstract int dureeChasse();

    protected abstract int usureTalisman();

    protected abstract void crier();

    /** Numéro du visage affiché en plein écran chez la victime. */
    protected abstract int visage();

    /** Boîte à musique qui accompagne la créature et se tait avec elle ; null pour aucune. */
    protected SoundEvent musique() {
        return null;
    }

    /** Hauteur libre exigée au-dessus de la tête pour rester debout. */
    protected float gardePlafond() {
        return 0.75F;
    }

    /** Forme paisible reprise à la fin de la chasse ; null si la créature n'en a pas. */
    protected EntityType<? extends HabitantEntity> gentil() {
        return null;
    }

    /** Ce qui rend la mémoire à la créature quand on le lui offre ; null si rien n'y fait. */
    protected Item remede() {
        return null;
    }

    /** Redevient paisible pour de bon, là où elle se trouve. */
    void liberer() {
        if (this.level() instanceof ServerLevel monde) {
            monde.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.2, this.getZ(), 12, 0.4, 0.5, 0.4, 0);
        }
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 2F, 1F);
        this.origine = this.blockPosition();
        disparaitre();
    }

    @Override
    protected InteractionResult mobInteract(Player joueur, InteractionHand main) {
        ItemStack pile = joueur.getItemInHand(main);
        if (remede() == null || !pile.is(remede()) || !this.isAlive()) {
            return super.mobInteract(joueur, main);
        }
        if (joueur instanceof ServerPlayer sp) {
            pile.consume(1, joueur);
            Quetes.guerir(sp, this);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    /** Rend la place à l'habitant. Sans effet si la créature n'en était pas un. */
    private void redevenir() {
        if (this.origine == null || gentil() == null || !(this.level() instanceof ServerLevel monde)) {
            return;
        }
        HabitantEntity h = gentil().create(monde);
        if (h != null) {
            h.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0);
            h.habiter(this.origine, 24000);
            h.setCustomName(this.getCustomName());
            monde.addFreshEntity(h);
        }
        this.origine = null;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        redevenir();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return this.origine == null;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return this.origine == null;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        if (this.origine != null) {
            nbt.put("Origine", NbtUtils.writeBlockPos(this.origine));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        this.origine = NbtUtils.readBlockPos(nbt, "Origine").orElse(null);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CHASSE, false);
    }

    public boolean enChasse() {
        return this.entityData.get(CHASSE);
    }

    void definirPhase(int phase) {
        this.phase = phase;
        // Les portes en bois comptent alors comme des passages : il s'y dirige pour les briser.
        ((GroundPathNavigation) this.getNavigation()).setCanOpenDoors(phase >= 2);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true) {
            @Override
            public boolean canUse() {
                return enChasse() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return enChasse() && super.canContinueToUse();
            }
        });
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.tickCount % 20 == 1) {
            this.getAttribute(Attributes.ATTACK_DAMAGE).addOrUpdateTransientModifier(new AttributeModifier(Guetteur.id("niveau"),
                    Niveau.de(this.level()).force - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if (this.gel > 0) {
            this.gel--;
            this.setTicksFrozen(getTicksRequiredToFreeze() + 4);
        }
        if (this.level().isClientSide) {
            this.courburePrecedente = this.courbure;
            AABB boite = this.getBoundingBox();
            float garde = gardePlafond();
            boolean plafondBas = garde > 0 && !this.level().noCollision(this, boite.setMinY(boite.maxY).setMaxY(boite.maxY + garde));
            this.courbure = Mth.approach(this.courbure, plafondBas ? 1 : 0, 0.2F);
        }
    }

    /** Pris dans la glace : ni pas, ni coup, ni cri. */
    void geler(int duree) {
        this.gel = duree;
        this.getNavigation().stop();
    }

    boolean estGele() {
        return this.gel > 0;
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.gel > 0;
    }

    @Override
    public boolean canFreeze() {
        return false;
    }

    public float courbure(float delta) {
        return Mth.lerp(delta, this.courburePrecedente, this.courbure);
    }

    /** Une apparition qui ne craint ni le jour ni le talisman, comme la silhouette lointaine. */
    protected boolean intouchable() {
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.ticksEtat++;
        if (enCortege()) {
            defiler();
            return;
        }
        // Quelques ticks de retard : le client doit déjà connaître la créature pour attacher le son.
        if (musique() != null && this.tickCount % DUREE_MUSIQUE == 10) {
            this.level().playSound(null, this, musique(), SoundSource.HOSTILE, 1F, 1F);
        }

        // Habitant transformé : le jour ou la paix le rendent à lui-même, même à l'abri.
        if (this.origine != null && (this.level().isDay() || this.level().getDifficulty() == Difficulty.PEACEFUL)) {
            disparaitre();
            return;
        }
        if (!intouchable() && this.level().isDay() && this.level().canSeeSky(this.blockPosition())) {
            disparaitre();
            return;
        }
        Player joueur = this.level().getNearestPlayer(CIBLE, this);
        this.setTarget(joueur);
        if (joueur == null) {
            this.getNavigation().stop();
            if (this.ticksEtat > dureeChasse()) {
                disparaitre();
            }
            return;
        }
        if (!intouchable() && this.distanceTo(joueur) < DISTANCE_TALISMAN
                && joueur instanceof ServerPlayer sp && !attenduePar(sp) && TalismanItem.proteger(sp, usureTalisman())) {
            disparaitre();
            return;
        }
        if (remede() != null && joueur.isHolding(remede()) && this.distanceTo(joueur) < 3.5) {
            // Elle hésite devant ce qu'on lui tend.
            if (enChasse()) {
                cesserChasse();
            }
            this.getNavigation().stop();
            this.getLookControl().setLookAt(joueur, 90, 90);
            return;
        }
        if (!enChasse()) {
            observer(joueur);
            return;
        }
        this.getLookControl().setLookAt(joueur, 90, 90);
        if (this.ticksEtat > dureeChasse()) {
            disparaitre();
            return;
        }
        if (this.phase >= 2 && this.ticksEtat % 12 == 0) {
            forcerPassage(joueur);
        }
        poursuivre(joueur);
    }

    /** L'histoire a besoin de lui : le talisman ne doit pas le chasser avant qu'il ait joué son rôle. */
    protected boolean attenduePar(ServerPlayer joueur) {
        Creature attendue = Histoire.attendue(joueur);
        return attendue != null && attendue.type() == this.getType() || Finale.enCours(joueur) || Assaut.enCours(joueur)
                || Geant.enCours(joueur);
    }

    void defiler(Vec3 cap, RodeurEntity meneur, double retard) {
        this.cap = cap;
        this.meneur = meneur;
        this.retard = retard;
    }

    protected boolean enCortege() {
        return this.cap != null;
    }

    /** Ce que dit celui qui mène le cortège, à {@code distance} blocs du joueur le plus proche. */
    protected void saluer(double distance) {
    }

    private void defiler() {
        if (this.meneur != null) {
            if (this.meneur.isRemoved()) {
                disparaitre();
            } else if (this.meneur.salut > 0 || this.meneur.enArret()) {
                fixer(this.level().getNearestPlayer(this, 48));
            } else if (this.ticksEtat % 10 == 1) {
                Vec3 but = this.meneur.position().subtract(this.meneur.cap.scale(this.retard));
                this.getNavigation().moveTo(but.x, but.y, but.z, this.distanceToSqr(but) > 9 ? 0.95 : 0.7);
            }
            return;
        }
        Player joueur = this.level().getNearestPlayer(this, 60);
        double distance = joueur == null ? 0 : this.distanceTo(joueur);
        if (joueur == null || this.ticksEtat > 20 * 75 || this.croise && distance > 34) {
            disparaitre();
            return;
        }
        if (this.salut > 0 || !joueur.isSpectator() && distance < 7 && this.hasLineOfSight(joueur)) {
            // Ils s'arrêtent, se tournent tous les trois, il souhaite un joyeux Noël... et il n'y a plus personne.
            if (this.salut++ == 12) {
                saluer(distance);
            }
            fixer(joueur);
            if (this.salut > 100) {
                if (joueur instanceof ServerPlayer sp && distance < 14) {
                    sursauter(sp);
                }
                disparaitre();
            }
            return;
        }
        if (enArret()) {
            // Entre deux arbres, il s'immobilise et tourne lentement la tête vers le joueur.
            if (this.arret++ == 25) {
                saluer(distance);
            }
            fixer(joueur);
            return;
        }
        if (this.arret == 0 && distance < 19 && this.hasLineOfSight(joueur)) {
            this.arret = 1;
            return;
        }
        if (this.ticksEtat % 190 == 20) {
            saluer(distance);
        }
        if (this.ticksEtat % 20 == 1) {
            // Il vient de loin, en visant à côté du joueur ; une fois à sa hauteur, il poursuit tout droit.
            Vec3 vers = joueur.position().subtract(this.position()).multiply(1, 0, 1);
            this.croise |= vers.length() < 16;
            if (!this.croise) {
                Vec3 ecart = new Vec3(-vers.z, 0, vers.x).normalize().scale((this.getId() & 1) == 0 ? 12 : -12);
                this.cap = vers.add(ecart).normalize();
            }
            this.coince = this.position().distanceToSqr(this.trace) < 0.25 ? this.coince + 1 : 0;
            this.trace = this.position();
            if (this.coince > 1 && (distance > 24 || !this.hasLineOfSight(joueur))) {
                contourner();
            }
            Vec3 but = this.position().add(this.cap.scale(12));
            int y = this.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(but.x), Mth.floor(but.z));
            this.getNavigation().moveTo(but.x, y, but.z, 0.8);
        }
    }

    /** Son visage en plein écran, si la partie l'autorise. */
    private void sursauter(ServerPlayer joueur) {
        if (joueur.serverLevel().getGameRules().getBoolean(Guetteur.JUMPSCARES) && ServerPlayNetworking.canSend(joueur, JumpscarePayload.TYPE)) {
            ServerPlayNetworking.send(joueur, new JumpscarePayload(visage(), false));
        }
    }

    /** Bloqué par un trou ou un rocher et hors de vue : il reprend sa route un peu plus loin. */
    private void contourner() {
        for (int pas = 4; pas <= 12; pas += 2) {
            BlockPos lieu = this.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(this.position().add(this.cap.scale(pas))));
            if (Math.abs(lieu.getY() - this.getY()) < 9 && GestionPeur.placeLibre((ServerLevel) this.level(), lieu)) {
                this.moveTo(lieu.getX() + 0.5, lieu.getY(), lieu.getZ() + 0.5, this.getYRot(), 0);
                this.getNavigation().stop();
                this.coince = 0;
                return;
            }
        }
    }

    private boolean enArret() {
        return this.arret > 0 && this.arret < 125;
    }

    private void fixer(Player joueur) {
        this.getNavigation().stop();
        if (joueur != null) {
            this.getLookControl().setLookAt(joueur, 90, 90);
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return !enCortege() && super.shouldBeSaved();
    }

    /** 1 = le joueur regarde droit vers lui, -1 = il lui tourne le dos. */
    protected double alignementRegard(Player joueur) {
        Vec3 vers = this.getEyePosition().subtract(joueur.getEyePosition()).normalize();
        return joueur.getViewVector(1F).dot(vers);
    }

    protected void chasser() {
        if (enChasse()) {
            return;
        }
        if (this.phase == 0) {
            disparaitre();
            return;
        }
        this.entityData.set(CHASSE, true);
        this.ticksEtat = 0;
        crier();
    }

    protected void cesserChasse() {
        this.entityData.set(CHASSE, false);
        this.getNavigation().stop();
        this.ticksEtat = 0;
    }

    protected void disparaitre() {
        if (this.level() instanceof ServerLevel monde) {
            monde.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1.3, this.getZ(), 40, 0.25, 0.8, 0.25, 0.01);
            this.playSound(SoundEvents.ENDERMAN_TELEPORT, 0.8F, 0.4F);
        }
        redevenir();
        this.discard();
    }

    /** Brise portes, vitres et feuillages qui le séparent de sa proie. */
    private void forcerPassage(Player joueur) {
        if (!(this.level() instanceof ServerLevel monde) || !Evenements.peutModifier(monde)) {
            return;
        }
        Path chemin = this.getNavigation().getPath();
        if (chemin != null && !chemin.isDone()) {
            BlockPos etape = chemin.getNextNodePos();
            if (etape.distToCenterSqr(this.position()) < 6 && (briser(monde, etape) || briser(monde, etape.above()))) {
                return;
            }
        }
        Vec3 direction = joueur.position().subtract(this.position()).multiply(1, 0, 1).normalize();
        for (double avance = 0; avance <= 1.5; avance += 0.5) {
            for (int dy = 0; dy < 3; dy++) {
                if (briser(monde, BlockPos.containing(this.position().add(direction.scale(avance)).add(0, dy, 0)))) {
                    return;
                }
            }
        }
    }

    private boolean briser(ServerLevel monde, BlockPos pos) {
        if (!Evenements.cassable(monde.getBlockState(pos))) {
            return false;
        }
        monde.destroyBlock(pos, true, this);
        this.playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1F, 0.7F);
        return true;
    }

    @Override
    public boolean doHurtTarget(Entity cible) {
        boolean touche = super.doHurtTarget(cible);
        if (touche && cible instanceof ServerPlayer joueur) {
            if (joueur.isAlive()) {
                GestionPeur.definir(joueur, GestionPeur.lire(joueur) + 20);
            }
            // Un seul jumpscare par assaut : au-delà, il masquerait le combat.
            if (this.tickCount >= this.prochainJumpscare && joueur.serverLevel().getGameRules().getBoolean(Guetteur.JUMPSCARES)
                    && ServerPlayNetworking.canSend(joueur, JumpscarePayload.TYPE)) {
                this.prochainJumpscare = this.tickCount + Math.round(DELAI_JUMPSCARE * Niveau.de(this.level()).repit);
                ServerPlayNetworking.send(joueur, new JumpscarePayload(visage(), false));
                // L'image cache l'écran : on ne meurt pas sans rien voir.
                joueur.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 4, false, false, false));
            }
            apresCoup(joueur);
        }
        return touche;
    }

    @Override
    public boolean hurt(DamageSource source, float degats) {
        if (enCortege() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // Le coup traverse de la fumée.
            if (!this.level().isClientSide && source.getEntity() instanceof LivingEntity) {
                disparaitre();
            }
            return false;
        }
        if (!this.level().isClientSide && source.getEntity() instanceof ServerPlayer) {
            degats *= Niveau.de(this.level()).fragilite;
        }
        boolean blesse = super.hurt(source, degats);
        if (blesse && !this.level().isClientSide && this.isAlive() && source.getEntity() instanceof LivingEntity) {
            chasser();
        }
        return blesse;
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
