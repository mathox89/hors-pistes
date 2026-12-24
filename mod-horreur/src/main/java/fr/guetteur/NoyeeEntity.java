package fr.guetteur;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * La Noyée du lac. Aveugle, elle erre dans la grotte de glace et chasse à l'oreille : marcher, courir ou creuser l'attire ;
 * accroupi ou immobile, on peut passer à côté d'elle.
 */
public class NoyeeEntity extends RodeurEntity {
    private static final double PORTEE_COURSE = 26;
    private static final double PORTEE_GESTE = 18;
    private static final double PORTEE_MARCHE = 13;
    /** À cette distance, elle sent le souffle de sa proie. */
    private static final double CONTACT = 1.7;
    /** Ticks de silence avant qu'elle ne perde la trace. */
    private static final int OUBLI = 50;
    private static final int COUPS_MAX = 2;
    private static final int PATIENCE = 20 * 30;

    /** Née dans la grotte : elle n'en sort pas. */
    boolean captive;
    private Vec3 dernierePosition;
    private int proie = -1;
    private int silence;
    private int alerte;
    private int coups;
    private int seule;
    /** Côté client : 0 debout, 1 à quatre pattes. */
    private float rampe;
    private float rampePrecedente;

    public NoyeeEntity(EntityType<? extends NoyeeEntity> type, Level monde) {
        super(type, monde);
        this.xpReward = 30;
    }

    public static AttributeSupplier.Builder attributs() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60)
                .add(Attributes.MOVEMENT_SPEED, 0.31)
                .add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.SAFE_FALL_DISTANCE, 20)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    /** De si loin on entend ce que ce joueur vient de faire ; 0 s'il est silencieux. */
    private double bruit(Player joueur) {
        Vec3 position = joueur.position();
        double pas = this.proie == joueur.getId() && this.dernierePosition != null ? position.distanceTo(this.dernierePosition) : 0;
        this.proie = joueur.getId();
        this.dernierePosition = position;
        double portee = joueur.swinging ? PORTEE_GESTE : 0;
        // Accroupi, on avance de 0,065 bloc par tick ; en marchant, de 0,216.
        if (pas > 0.09 && !joueur.isShiftKeyDown()) {
            portee = Math.max(portee, joueur.isSprinting() ? PORTEE_COURSE : PORTEE_MARCHE);
        }
        return portee;
    }

    @Override
    protected void observer(Player joueur) {
        double distance = this.distanceTo(joueur);
        if (this.captive && !Grotte.dedans(joueur)) {
            // Plus personne à écouter : elle retourne à l'eau.
            if (++this.seule > PATIENCE) {
                this.discard();
            }
            errer();
            return;
        }
        this.seule = 0;
        double portee = bruit(joueur);
        if (distance < CONTACT) {
            reperer();
            return;
        }
        if (distance < portee) {
            // Un seul pas la fait dresser l'oreille ; insister la fait venir.
            this.alerte += distance < portee * 0.45 ? 3 : 1;
            this.getLookControl().setLookAt(joueur, 60, 60);
            if (this.alerte == 1 || this.alerte == 2 || this.alerte == 3) {
                this.playSound(SoundEvents.GLASS_BREAK, 0.5F, 0.5F);
            }
            if (this.alerte > 26) {
                reperer();
            } else if (this.alerte % 8 == 0) {
                this.getNavigation().moveTo(joueur.getX(), joueur.getY(), joueur.getZ(), 0.75);
            }
            return;
        }
        if (this.alerte > 0 && this.tickCount % 3 == 0) {
            this.alerte--;
        }
        errer();
    }

    private void reperer() {
        this.alerte = 0;
        this.silence = 0;
        chasser();
    }

    private void errer() {
        if (this.tickCount % 50 != 0 || this.getNavigation().isInProgress()) {
            return;
        }
        Vec3 but = DefaultRandomPos.getPos(this, 14, 5);
        if (but != null) {
            this.getNavigation().moveTo(but.x, but.y, but.z, 0.55);
        }
    }

    @Override
    protected void poursuivre(Player joueur) {
        double distance = this.distanceTo(joueur);
        this.silence = bruit(joueur) > distance || distance < CONTACT + 0.8 ? 0 : this.silence + 1;
        if (this.silence > OUBLI) {
            this.playSound(Sons.NOYEE, 1F, 0.8F);
            cesserChasse();
        } else if (this.captive && this.getY() > Grotte.SORTIE) {
            disparaitre();
        }
    }

    @Override
    protected void apresCoup(ServerPlayer joueur) {
        joueur.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
        joueur.setTicksFrozen(Math.max(joueur.getTicksFrozen(), joueur.getTicksRequiredToFreeze() + 60));
        if (++this.coups >= COUPS_MAX) {
            disparaitre();
        }
    }

    @Override
    protected void disparaitre() {
        if (this.level() instanceof ServerLevel monde) {
            monde.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 1, this.getZ(), 60, 0.4, 0.8, 0.4, 0.05);
        }
        super.disparaitre();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            this.rampePrecedente = this.rampe;
            this.rampe = Mth.approach(this.rampe, enChasse() ? 0.85F : 0, 0.08F);
        }
    }

    /** En chasse, elle court à quatre pattes. */
    @Override
    public float courbure(float delta) {
        return Math.max(super.courbure(delta), Mth.lerp(delta, this.rampePrecedente, this.rampe));
    }

    @Override
    protected int dureeChasse() {
        return 20 * 60 * 3;
    }

    @Override
    protected int usureTalisman() {
        return 40;
    }

    @Override
    protected void crier() {
        this.playSound(Sons.CRI_NOYEE, 2.2F, 0.95F + this.random.nextFloat() * 0.1F);
    }

    @Override
    protected int visage() {
        return 5;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return enChasse() ? null : Sons.NOYEE;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 110;
    }

    @Override
    protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        return SoundEvents.PLAYER_HURT_FREEZE;
    }
}
