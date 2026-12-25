package fr.guetteur.client;

import fr.guetteur.Epilogue;
import fr.guetteur.Sons;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** La fin du géant, filmée dans le monde lui-même : la caméra quitte le joueur et passe d'un lieu à l'autre. */
public class EpilogueScreen extends Screen {
    /** Un plan : durée en ticks, puis place et visée de la caméra au début et à la fin. */
    private record Vue(int duree, Vec3 de, Vec3 vise, Vec3 vers, Vec3 visera) {
        static Vue de(int duree, double... p) {
            return new Vue(duree, new Vec3(p[0], p[1], p[2]), new Vec3(p[3], p[4], p[5]), new Vec3(p[6], p[7], p[8]), new Vec3(p[9], p[10], p[11]));
        }
    }

    private static final List<Vue> VUES = List.of(
            Vue.de(Epilogue.GLACE, 0.6, 234.9, -126.8, -5.5, 237, -130, -0.4, 235.5, -127.6, -4, 234.7, -129.2),
            Vue.de(Epilogue.AUBE - Epilogue.GLACE, 0.5, 235.6, -129.5, 10, 235.8, -124.8, 3.5, 235.8, -128, 14, 235.8, -122.5),
            Vue.de(180, 12, 236, -123.8, 90, 252, -100, 23, 245, -108, 0, 216, 0),
            Vue.de(100, -29.8, 216, -98.5, -33, 215.5, -105, -31.2, 215.4, -100.3, -33, 215.3, -105),
            Vue.de(110, 34, 221.4, -107.6, 34, 220.2, -117, 34, 221, -110.5, 34, 220.2, -118),
            Vue.de(120, 34, 225.5, -73, 34, 220, -96, 34, 221.6, -83, 34, 220.6, -98),
            Vue.de(140, -34, 231, -20, 0, 221, -6, -31, 237, -26, 0, 226, -8),
            Vue.de(140, -31, 237, -26, 0, 226, -8, -26, 262, -64, 0, 226, -10));
    private static final int[] COULEURS = {0xD01820, 0x1E9A3C, 0xF6D048, 0x3C7BE0};
    private static final float FONDU = 9;
    private static final int DELAI_TOUCHES = 30;

    private final ArmorStand camera;
    private boolean cacheAvant;
    private CameraType vueAvant;
    private float pluieAvant;
    private boolean commence;
    private int ticks;
    private SoundInstance musique;

    public EpilogueScreen(net.minecraft.client.multiplayer.ClientLevel monde) {
        super(Component.translatable("titre.guetteur.histoire"));
        // Jamais ajouté au monde : il ne sert que de point de vue.
        this.camera = new ArmorStand(monde, 0, 0, 0);
    }

    @Override
    protected void init() {
        if (this.commence) {
            return;
        }
        this.commence = true;
        this.cacheAvant = this.minecraft.options.hideGui;
        this.vueAvant = this.minecraft.options.getCameraType();
        this.pluieAvant = this.minecraft.level.getRainLevel(1);
        this.minecraft.options.hideGui = true;
        this.minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        placer(0);
        this.minecraft.setCameraEntity(this.camera);
        GLFW.glfwSetInputMode(this.minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        this.ticks++;
        if (this.minecraft.level == null || this.ticks >= Epilogue.FIN || this.minecraft.player == null || this.minecraft.player.isDeadOrDying()) {
            onClose();
            return;
        }
        if (this.ticks > Epilogue.GLACE) {
            // La neige s'arrête de tomber : on voit enfin le ciel.
            this.minecraft.level.setRainLevel(this.pluieAvant * Mth.clamp((Epilogue.AUBE - this.ticks) / 90F, 0, 1));
        }
        if (this.ticks == Epilogue.AUBE) {
            jouer(Sons.AMBIANCE_JOUR);
        } else if (this.ticks == Epilogue.ECOLE) {
            jouer(Sons.FETE);
        } else if (this.ticks >= Epilogue.FETE && this.ticks % 11 == 0) {
            // Trop loin du joueur pour de vraies fusées : la caméra a les siennes.
            var hasard = this.minecraft.level.getRandom();
            this.minecraft.level.createFireworks(hasard.nextInt(37) - 18, 238 + hasard.nextInt(10), hasard.nextInt(25), 0, 0, 0, List.of(new FireworkExplosion(
                    hasard.nextBoolean() ? FireworkExplosion.Shape.STAR : FireworkExplosion.Shape.LARGE_BALL,
                    IntList.of(COULEURS[hasard.nextInt(COULEURS.length)]), IntList.of(0xFFFFFF), true, true)));
        }
    }

    private void jouer(SoundEvent air) {
        if (this.musique != null) {
            this.minecraft.getSoundManager().stop(this.musique);
        }
        this.musique = SimpleSoundInstance.forMusic(air);
        this.minecraft.getSoundManager().play(this.musique);
    }

    private float instant() {
        return this.ticks + this.minecraft.getTimer().getGameTimeDeltaPartialTick(false);
    }

    private void placer(float t) {
        int i = 0;
        while (i < VUES.size() - 1 && t >= VUES.get(i).duree) {
            t -= VUES.get(i).duree;
            i++;
        }
        Vue v = VUES.get(i);
        float a = Mth.clamp(t / v.duree, 0, 1);
        a = Mth.lerp(0.5F, a, a * a * (3 - 2 * a));
        Vec3 ou = v.de.lerp(v.vers, a);
        Vec3 axe = v.vise.lerp(v.visera, a).subtract(ou);
        float secousse = secousse(Epilogue.IMPACT, 26) + secousse(Epilogue.ECLATS, 34);
        float s = instant();
        float lacet = (float) (Mth.atan2(-axe.x, axe.z) * Mth.RAD_TO_DEG) + Mth.sin(s * 2.9F) * 1.6F * secousse;
        float tangage = (float) (-Mth.atan2(axe.y, axe.horizontalDistance()) * Mth.RAD_TO_DEG) + Mth.sin(s * 3.7F) * 2.2F * secousse;
        this.camera.moveTo(ou.x, ou.y - this.camera.getEyeHeight(), ou.z, lacet, tangage);
        this.camera.setYHeadRot(lacet);
        this.camera.yHeadRotO = lacet;
        this.camera.setOldPosAndRot();
    }

    /** De 1 à 0 après un choc. */
    private float secousse(int quand, float duree) {
        float t = instant() - quand;
        return t < 0 || t > duree ? 0 : (1 - t / duree) * (1 - t / duree);
    }

    @Override
    public void render(GuiGraphics g, int sourisX, int sourisY, float delta) {
        float s = instant();
        placer(s);
        float t = s;
        int i = 0;
        while (i < VUES.size() - 1 && t >= VUES.get(i).duree) {
            t -= VUES.get(i).duree;
            i++;
        }
        boolean carton = i == VUES.size() - 1;
        int duree = VUES.get(i).duree;
        // Le carton final prolonge le plan du village, sans passer par le noir.
        float ouverture = carton ? 1 : t / FONDU;
        float fermeture = i == VUES.size() - 2 ? 1 : (duree - t) / (carton ? 30F : FONDU);
        int noir = (int) (255 * (1 - Mth.clamp(Math.min(ouverture, fermeture), 0, 1)));
        int eclair = (int) (230 * secousse(Epilogue.ECLATS, 18));
        if (eclair > 4) {
            g.fill(0, 0, this.width, this.height, eclair << 24 | 0xE8F4FF);
        }
        if (carton) {
            g.fill(0, 0, this.width, this.height, (int) (110 * Mth.clamp(t / 30, 0, 1)) << 24);
        }
        if (noir > 4) {
            g.fill(0, 0, this.width, this.height, noir << 24);
        }
        int bande = this.height / 9;
        g.fill(0, 0, this.width, bande, 0xFF000000);
        g.fill(0, this.height - bande, this.width, this.height, 0xFF000000);
        if (!carton) {
            g.fillGradient(0, this.height - bande - 80, this.width, this.height - bande, 0, 0xD0000000);
        }
        float lisible = Mth.clamp(Math.min((t - 10) / 14F, (duree - t - 6) / 12F), 0, 1);
        int alpha = (int) (lisible * 255);
        if (alpha > 8) {
            if (carton) {
                CinematiqueScreen.carton(g, this.font, this.width, this.height, alpha);
            } else {
                CinematiqueScreen.sousTitre(g, this.font, Component.translatable("cinematique.guetteur.geant." + i), this.width, this.height - bande, alpha);
            }
        }
        Component passer = Component.translatable("cinematique.guetteur.passer");
        g.drawString(this.font, passer, this.width - 12 - this.font.width(passer), this.height - 14, 0x80FFFFFF, false);
    }

    @Override
    public void renderBackground(GuiGraphics g, int sourisX, int sourisY, float delta) {
    }

    @Override
    public boolean keyPressed(int touche, int code, int modificateurs) {
        if (this.ticks < DELAI_TOUCHES) {
            return true;
        }
        if (touche == GLFW.GLFW_KEY_SPACE || touche == GLFW.GLFW_KEY_ENTER) {
            onClose();
            return true;
        }
        return super.keyPressed(touche, code, modificateurs);
    }

    @Override
    public void removed() {
        GLFW.glfwSetInputMode(this.minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
        this.minecraft.options.hideGui = this.cacheAvant;
        if (this.vueAvant != null) {
            this.minecraft.options.setCameraType(this.vueAvant);
        }
        if (this.minecraft.level != null) {
            this.minecraft.level.setRainLevel(this.pluieAvant);
        }
        if (this.minecraft.player != null) {
            this.minecraft.setCameraEntity(this.minecraft.player);
        }
        if (this.musique != null) {
            this.minecraft.getSoundManager().stop(this.musique);
        }
    }
}
