package fr.guetteur;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Observe d'abord : figé quand on le regarde, il s'approche dès qu'on détourne les yeux.
 * Fixé trop longtemps, approché ou frappé, il disparaît ou se met en chasse.
 */
public class GuetteurEntity extends RodeurEntity {
    private static final DustParticleOptions SANG = new DustParticleOptions(new Vector3f(0.75F, 0.02F, 0.03F), 1.6F);
    private static final int TICKS_AVANT_REACTION = 60;
    private static final int DUREE_OBSERVATION = 20 * 60;
    private static final double DISTANCE_CHASSE = 4.5;

    /** Silhouette lointaine : visible même de jour, s'évanouit dès qu'on la fixe ou l'approche. */
    private boolean lointain;
    private int ticksFixe;
    static final float VIE_OMBRE = 180;
    /** Dernière nuit : la forme géante, qui se bat jusqu'au bout. */
    private boolean ombre;
    /** Fausse Ombre : même allure, mais elle s'évanouit au premier coup donné ou reçu. */
    private boolean leurre;
    /** Dernier chapitre : le joueur qui doit décider de son sort. */
    private ServerPlayer juge;

    public GuetteurEntity(EntityType<? extends GuetteurEntity> type, Level monde) {
        super(type, monde);
    }

    public static AttributeSupplier.Builder attributs() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    void definirPhase(int phase) {
        super.definirPhase(phase);
        if (phase >= 3) {
            this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.36);
        }
    }

    void rendreLointain() {
        this.lointain = true;
    }

    /** Il redevient Élias : immobile, il attend qu'on lui tende la main ou qu'on le frappe. */
    void devenirElias(ServerPlayer juge) {
        this.juge = juge;
        this.setCustomName(Component.literal("Élias"));
    }

    void devenirLeurre(float vie) {
        this.leurre = true;
        this.xpReward = 0;
        this.prochainJumpscare = Integer.MAX_VALUE;
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(3);
        grandir(vie);
    }

    void devenirOmbre(float vie) {
        this.ombre = true;
        grandir(vie);
    }

    private void grandir(float vie) {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(VIE_OMBRE);
        this.getAttribute(Attributes.SCALE).setBaseValue(1.6);
        this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        this.setHealth(vie);
        this.setCustomName(Component.translatable("histoire.guetteur.finale.nom"));
        chasser();
    }

    /** Se fond dans le noir et ressort dans le dos du joueur. */
    void surgir(ServerPlayer joueur) {
        fumee();
        if (rejoindre(joueur, joueur.getYRot() + 180, 5)) {
            this.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.5F, 0.4F);
        }
    }

    /** Se place autour du joueur, dans cette direction, là où le terrain le permet. */
    boolean rejoindre(ServerPlayer joueur, float angle, double distance) {
        for (double d = distance; d >= 3; d -= 1) {
            Vec3 lieu = joueur.position().add(Vec3.directionFromRotation(0, angle).scale(d));
            double y = sol(lieu);
            if (!Double.isNaN(y)) {
                this.getNavigation().stop();
                this.teleportTo(lieu.x, y, lieu.z);
                this.lookAt(joueur, 360, 360);
                this.setYHeadRot(this.getYRot());
                this.setYBodyRot(this.getYRot());
                return true;
            }
        }
        return false;
    }

    /** Hauteur où elle tient debout près de ce point, couches de neige et dalles comprises ; NaN s'il n'y en a pas. */
    private double sol(Vec3 lieu) {
        boolean libre = false;
        for (double y = Math.floor(lieu.y) + 3; y >= lieu.y - 4; y -= 0.125) {
            AABB corps = this.getDimensions(this.getPose()).makeBoundingBox(lieu.x, y, lieu.z);
            boolean passe = this.level().noCollision(this, corps);
            if (libre && !passe) {
                return this.level().containsAnyLiquid(corps) ? Double.NaN : y + 0.125;
            }
            libre = passe;
        }
        return Double.NaN;
    }

    /** Invisible, elle ne bouge plus, n'attaque plus et ne craint aucun coup. */
    void effacer(boolean cachee) {
        fumee();
        this.setInvisible(cachee);
        this.setInvulnerable(cachee);
        this.setNoAi(cachee);
        if (cachee) {
            this.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.5F, 0.4F);
        }
    }

    /** Avance lentement, comme ses doubles : le temps de chercher laquelle est la vraie. */
    void ralentir() {
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.17);
    }

    /** Les blessures de la vraie Ombre laissent couler un sang que ses doubles n'ont pas. */
    void saigner() {
        ((ServerLevel) this.level()).sendParticles(SANG, this.getX(), this.getY() + 2.4, this.getZ(), 7, 0.35, 0.8, 0.35, 0);
    }

    private void fumee() {
        ((ServerLevel) this.level()).sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 2, this.getZ(), 50, 0.4, 1.2, 0.4, 0.02);
    }

    @Override
    protected boolean intouchable() {
        return this.lointain || this.ombre || this.leurre || this.juge != null;
    }

    @Override
    protected InteractionResult mobInteract(Player joueur, InteractionHand main) {
        if (this.juge != null && joueur == this.juge && main == InteractionHand.MAIN_HAND) {
            Rituel.conclure(this.juge, this, true);
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(joueur, main);
    }

    @Override
    public boolean hurt(DamageSource source, float degats) {
        if (this.juge != null) {
            if (source.getEntity() == this.juge) {
                Rituel.conclure(this.juge, this, false);
            }
            return false;
        }
        if (this.leurre) {
            if (source.getEntity() instanceof Player && !this.isRemoved()) {
                disparaitre();
                return true;
            }
            return false;
        }
        return super.hurt(source, degats);
    }

    @Override
    protected void disparaitre() {
        // Une silhouette aperçue compte aussi comme une rencontre ; passée inaperçue, non.
        boolean vu = !intouchable() || this.lointain && this.ticksFixe > 0;
        if (vu && this.level().getNearestPlayer(this, 64) instanceof ServerPlayer joueur && !joueur.isCreative()) {
            if (Histoire.chapitre(joueur) == Histoire.RENCONTRE) {
                Histoire.laisserIndice(this, joueur, Histoire.RENCONTRE);
            } else if (!Histoire.epreuve(joueur)) {
                joueur.sendSystemMessage(Component.translatable("histoire.guetteur.parti").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                Histoire.rappeler(joueur);
            }
        }
        super.disparaitre();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (source.getEntity() instanceof ServerPlayer joueur) {
            Histoire.laisserIndice(this, joueur, Histoire.RENCONTRE);
        }
    }

    @Override
    protected void observer(Player joueur) {
        this.getLookControl().setLookAt(joueur, 90, 90);
        if (this.juge != null) {
            this.setYBodyRot(this.getYHeadRot());
            return;
        }
        if (this.lointain) {
            hanter(joueur);
            return;
        }
        double alignement = alignementRegard(joueur);
        boolean visible = alignement > 0.6 && joueur.hasLineOfSight(this);

        if (visible) {
            this.getNavigation().stop();
            // Le corps suit le regard : il reste toujours tourné vers sa proie.
            this.setYBodyRot(this.getYHeadRot());
        } else if (this.tickCount % 10 == 0) {
            this.getNavigation().moveTo(joueur, 0.8);
        }

        if (visible && alignement > 0.97) {
            this.ticksFixe++;
        }
        if (this.distanceTo(joueur) < DISTANCE_CHASSE) {
            chasser();
        } else if (this.ticksFixe > TICKS_AVANT_REACTION) {
            if (this.random.nextBoolean()) {
                chasser();
            } else {
                disparaitre();
            }
        } else if (this.ticksEtat > DUREE_OBSERVATION) {
            disparaitre();
        }
    }

    private void hanter(Player joueur) {
        this.setYBodyRot(this.getYHeadRot());
        if (alignementRegard(joueur) > 0.985 && joueur.hasLineOfSight(this)) {
            this.ticksFixe++;
        }
        if (this.ticksFixe > 30 || this.distanceTo(joueur) < 14 || this.ticksEtat > 20 * 40) {
            disparaitre();
        }
    }

    @Override
    protected void chasser() {
        if (this.lointain) {
            disparaitre();
        } else {
            super.chasser();
        }
    }

    @Override
    protected void apresCoup(ServerPlayer joueur) {
        if (!this.leurre) {
            joueur.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
        }
        if (!this.ombre) {
            disparaitre();
        }
    }

    @Override
    protected int dureeChasse() {
        return this.ombre || this.leurre ? Integer.MAX_VALUE : 20 * 20;
    }

    @Override
    protected int usureTalisman() {
        return 25;
    }

    @Override
    protected void crier() {
        if (!this.leurre) {
            this.playSound(Sons.CRI_GUETTEUR, 2F, 0.95F + this.random.nextFloat() * 0.1F);
        }
    }

    @Override
    protected int visage() {
        return 0;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return enChasse() ? Sons.MURMURE_GUETTEUR : null;
    }
}
