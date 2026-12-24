package fr.guetteur;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.phys.Vec3;

/**
 * Observe d'abord : figé quand on le regarde, il s'approche dès qu'on détourne les yeux.
 * Fixé trop longtemps, approché ou frappé, il disparaît ou se met en chasse.
 */
public class GuetteurEntity extends RodeurEntity {
    private static final int TICKS_AVANT_REACTION = 60;
    private static final int DUREE_OBSERVATION = 20 * 60;
    private static final double DISTANCE_CHASSE = 4.5;

    /** Silhouette lointaine : visible même de jour, s'évanouit dès qu'on la fixe ou l'approche. */
    private boolean lointain;
    private int ticksFixe;
    static final float VIE_OMBRE = 90;
    /** Dernière nuit : la forme géante, qui se bat jusqu'au bout. */
    private boolean ombre;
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

    void devenirOmbre(float vie) {
        this.ombre = true;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(VIE_OMBRE);
        this.getAttribute(Attributes.SCALE).setBaseValue(1.6);
        this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        this.setHealth(vie);
        this.setCustomName(Component.translatable("histoire.guetteur.finale.nom"));
        chasser();
    }

    /** Se fond dans le noir et ressort dans le dos du joueur. */
    void surgir(ServerPlayer joueur) {
        Vec3 dos = joueur.position().subtract(Vec3.directionFromRotation(0, joueur.getYRot()).scale(5));
        ((ServerLevel) this.level()).sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 2, this.getZ(), 50, 0.4, 1.2, 0.4, 0.02);
        if (this.randomTeleport(dos.x, dos.y + 1, dos.z, false)) {
            this.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.5F, 0.4F);
        }
    }

    @Override
    protected boolean intouchable() {
        return this.lointain || this.ombre || this.juge != null;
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
        joueur.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
        if (!this.ombre) {
            disparaitre();
        }
    }

    @Override
    protected int dureeChasse() {
        return this.ombre ? Integer.MAX_VALUE : 20 * 20;
    }

    @Override
    protected int usureTalisman() {
        return 25;
    }

    @Override
    protected void crier() {
        this.playSound(SoundEvents.ENDERMAN_SCREAM, 2F, 0.5F);
    }

    @Override
    protected int visage() {
        return 0;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return enChasse() ? SoundEvents.WARDEN_ANGRY : null;
    }
}
