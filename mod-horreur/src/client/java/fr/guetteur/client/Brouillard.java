package fr.guetteur.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.guetteur.Guetteur;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/**
 * Brume et lumières réalistes, posées sur l'image du monde avant la main et l'interface.
 * Un premier passage en demi-résolution calcule la brume, un second éclaire les surfaces et assemble le tout.
 */
public final class Brouillard {
    private static final Path REGLAGE = FabricLoader.getInstance().getConfigDir().resolve("guetteur_brouillard_simple");
    /** Longueur après laquelle le bruit se répète : garde des nombres courts, donc précis, loin du centre du monde. */
    private static final double PERIODE = 256 / 0.07;

    private static ShaderInstance brume;
    private static ShaderInstance lumiere;
    private static RenderTarget demi;
    private static RenderTarget copie;
    private static DynamicTexture bruit;
    private static boolean voulu = !Files.exists(REGLAGE);
    private static float force;
    private static float sol = Float.NaN;
    private static double vent;
    /** Part de ciel au-dessus du joueur : sous un toit, l'air est plus clair, sous terre le jour n'entre pas. */
    private static float ciel = 1;

    private Brouillard() {
    }

    static void initialiser() {
        CoreShaderRegistrationCallback.EVENT.register(c -> {
            c.register(Guetteur.id("brume"), DefaultVertexFormat.POSITION, s -> brume = s);
            c.register(Guetteur.id("lumiere"), DefaultVertexFormat.POSITION, s -> lumiere = s);
        });
    }

    /** De 0, le brouillard ordinaire du jeu, à 1, celui-ci. */
    public static float force() {
        return force;
    }

    static void basculer(Minecraft client) {
        voulu = !voulu;
        try {
            if (voulu) {
                Files.deleteIfExists(REGLAGE);
            } else {
                Files.createDirectories(REGLAGE.getParent());
                Files.writeString(REGLAGE, "");
            }
        } catch (IOException e) {
            // Le choix vaudra au moins pour cette partie.
        }
        client.gui.setOverlayMessage(Component.translatable(!voulu ? "guetteur.brouillard.simple"
                : Minecraft.useShaderTransparency() ? "guetteur.brouillard.fabuleux" : "guetteur.brouillard.realiste"), false);
    }

    static void tick(Minecraft client) {
        if (client.level == null || client.player == null) {
            force = 0;
            sol = Float.NaN;
            return;
        }
        Camera camera = client.gameRenderer.getMainCamera();
        // En graphismes « fabuleux », le jeu garde l'eau, la glace et la neige à part : la brume ne saurait pas où les placer.
        boolean possible = voulu && brume != null && lumiere != null && !Minecraft.useShaderTransparency() && !iris() && camera.getFluidInCamera() == FogType.NONE
                && !client.player.hasEffect(MobEffects.BLINDNESS) && !client.player.hasEffect(MobEffects.DARKNESS);
        force = Mth.approach(force, possible ? 1 : 0, 0.1F);
        if (force <= 0) {
            return;
        }
        Vec3 oeil = camera.getPosition();
        float dessous = Math.min((float) oeil.y - 1.6F,
                client.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(oeil.x), Mth.floor(oeil.z)));
        sol = Float.isNaN(sol) || Math.abs(dessous - sol) > 24 ? dessous : Mth.lerp(0.06F, sol, dessous);
        ciel = Mth.lerp(0.08F, ciel, client.level.getBrightness(LightLayer.SKY, BlockPos.containing(oeil)) / 15F);
        vent = (vent + 0.035) % PERIODE;
        Lumieres.tick(client);
    }

    /** Un paquet de shaders d'Iris a déjà sa propre lumière. */
    private static boolean iris() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) {
            return false;
        }
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return (boolean) api.getMethod("isShaderPackInUse").invoke(api.getMethod("getInstance").invoke(null));
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** Appelé juste avant la neige qui tombe, pour que les flocons restent devant la brume. */
    public static void avantNeige(DeltaTracker temps, Camera camera, Matrix4f vue, Matrix4f projection) {
        if (force <= 0 || Float.isNaN(sol)) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        RenderTarget ecran = client.getMainRenderTarget();
        preparer(ecran.width, ecran.height);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        Donnees d = new Donnees(client, temps.getGameTimeDeltaPartialTick(true), camera, new Matrix4f(projection).mul(vue));
        demi.bindWrite(true);
        passer(brume, ecran, bruit.getId(), d);
        copie.bindWrite(true);
        passer(lumiere, ecran, demi.getColorTextureId(), d);

        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, copie.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, ecran.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, ecran.width, ecran.height, 0, 0, ecran.width, ecran.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        ecran.bindWrite(true);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
    }

    private static void preparer(int largeur, int hauteur) {
        int l = Math.max(1, largeur / 2);
        int h = Math.max(1, hauteur / 2);
        if (copie == null) {
            copie = new TextureTarget(largeur, hauteur, false, Minecraft.ON_OSX);
            demi = new Flottante(l, h);
            demi.setFilterMode(GL11.GL_LINEAR);
            bruit = tirer();
        } else if (copie.width != largeur || copie.height != hauteur) {
            copie.resize(largeur, hauteur, Minecraft.ON_OSX);
            demi.resize(l, h, Minecraft.ON_OSX);
            demi.setFilterMode(GL11.GL_LINEAR);
        }
    }

    /** Hasard pur ; le second canal est le premier décalé, ce qui en fait un bruit à trois dimensions. */
    private static DynamicTexture tirer() {
        int n = 256;
        int[] v = new Random(31).ints(n * n, 0, 256).toArray();
        NativeImage image = new NativeImage(n, n, false);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                image.setPixelRGBA(x, y, 0xFF000000 | v[(y + 17) % n * n + (x + 37) % n] << 8 | v[y * n + x]);
            }
        }
        DynamicTexture t = new DynamicTexture(image);
        t.setFilter(true, false);
        return t;
    }

    private static void passer(ShaderInstance s, RenderTarget ecran, int troisieme, Donnees d) {
        s.setSampler("Profondeur", ecran.getDepthTextureId());
        s.setSampler("Image", ecran.getColorTextureId());
        s.setSampler("Bruit", troisieme);
        s.apply();
        d.envoyer(s.getId());
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        b.addVertex(-1, -1, 0);
        b.addVertex(1, -1, 0);
        b.addVertex(1, 1, 0);
        b.addVertex(-1, 1, 0);
        BufferUploader.draw(b.buildOrThrow());
        s.clear();
    }

    /** Tout ce que les deux passages ont besoin de savoir sur l'instant présent. */
    private static final class Donnees {
        private final float[] versEcran = new float[16];
        private final float[] versMonde = new float[16];
        private final float[] lampes = new float[Lumieres.NOMBRE * 4];
        private final float[] couleurs = new float[Lumieres.NOMBRE * 3];
        private final Vector3f derive;
        private final Vector3f ambiance;
        private final Vector3f astre;
        private final Vector3f couleurAstre;
        private final Vector3f regard;
        private final Vector3f torche;
        private final float dessous;
        private final float densite;
        private final float forceTorche;

        private Donnees(Minecraft client, float delta, Camera camera, Matrix4f m) {
            Vec3 oeil = camera.getPosition();
            Level monde = client.level;
            m.get(this.versEcran);
            m.invert().get(this.versMonde);
            this.derive = new Vector3f((float) ((oeil.x + vent + 0.035 * delta) % PERIODE), (float) ((oeil.y - vent * 0.1) % PERIODE),
                    (float) ((oeil.z + vent * 0.4) % PERIODE));
            this.dessous = (float) (sol - oeil.y);

            float brume = GuetteurClient.brume();
            // Sans brume, il reste l'humidité de l'air : assez pour un halo autour des lampes.
            this.densite = 0.0035F + (Math.min(1, brume * 2) * 0.042F + Math.max(0, brume * 2 - 1) * 0.055F) * (0.3F + 0.7F * ciel) / (1 + 0.45F * GuetteurClient.lampe());

            float angle = monde.getSunAngle(delta);
            float hauteur = Mth.cos(angle);
            float jour = Mth.clamp(hauteur * 2 + 0.5F, 0, 1);
            float couchant = Mth.clamp(1 - Math.abs(hauteur) * 3.2F, 0, 1);
            boolean soleil = hauteur > -0.12F;
            this.astre = new Vector3f(-Mth.sin(angle), hauteur, 0).mul(soleil ? 1 : -1);
            this.ambiance = new Vector3f(0.085F, 0.100F, 0.135F).lerp(new Vector3f(0.60F, 0.65F, 0.71F), jour).lerp(new Vector3f(0.40F, 0.33F, 0.36F), couchant * jour * 0.7F)
                    .mul(0.12F + 0.88F * ciel);
            float eclat = Mth.clamp((Math.abs(hauteur + 0.12F) - 0.02F) * 6, 0, 1);
            this.couleurAstre = (soleil ? new Vector3f(0.42F, 0.36F, 0.27F).lerp(new Vector3f(0.85F, 0.38F, 0.14F), couchant)
                    : new Vector3f(0.20F, 0.26F, 0.38F).mul(0.35F + 0.65F * monde.getMoonBrightness())).mul(ciel * eclat * (1 - 0.6F * monde.getRainLevel(delta)));

            this.regard = new Vector3f(camera.getLookVector());
            // Tenue dans la main droite : le faisceau part de côté, on le voit traverser la brume.
            this.torche = new Vector3f(camera.getLeftVector()).mul(-0.38F).add(new Vector3f(camera.getUpVector()).mul(-0.32F));
            if (camera.isDetached()) {
                this.regard.set(client.player.getViewVector(delta).toVector3f());
                this.torche.set(client.player.getEyePosition(delta).subtract(oeil).toVector3f()).add(0, -0.4F, 0);
            }
            // En plein jour, une lampe ne se remarque presque pas.
            this.forceTorche = GuetteurClient.lampe() * (1 - 0.75F * jour * ciel);
            double secondes = (monde.getGameTime() % 72000 + delta) / 20.0;
            int i = 0;
            for (Lumieres.Lampe l : Lumieres.actives()) {
                if (i >= Lumieres.NOMBRE) {
                    break;
                }
                this.lampes[i * 4] = (float) (l.lieu.x - oeil.x);
                this.lampes[i * 4 + 1] = (float) (l.lieu.y - oeil.y);
                this.lampes[i * 4 + 2] = (float) (l.lieu.z - oeil.z);
                this.lampes[i * 4 + 3] = l.force(delta, secondes);
                System.arraycopy(l.couleur, 0, this.couleurs, i * 3, 3);
                i++;
            }
        }

        private void envoyer(int p) {
            GL20.glUniformMatrix4fv(GL20.glGetUniformLocation(p, "VersMonde"), false, this.versMonde);
            GL20.glUniformMatrix4fv(GL20.glGetUniformLocation(p, "VersEcran"), false, this.versEcran);
            GL20.glUniform4fv(GL20.glGetUniformLocation(p, "Lampes"), this.lampes);
            GL20.glUniform3fv(GL20.glGetUniformLocation(p, "Couleurs"), this.couleurs);
            vecteur(p, "Derive", this.derive);
            vecteur(p, "Ambiance", this.ambiance);
            vecteur(p, "Astre", this.astre);
            vecteur(p, "CouleurAstre", this.couleurAstre);
            vecteur(p, "Regard", this.regard);
            vecteur(p, "Torche", this.torche);
            GL20.glUniform1f(GL20.glGetUniformLocation(p, "Sol"), this.dessous);
            GL20.glUniform1f(GL20.glGetUniformLocation(p, "Densite"), this.densite);
            GL20.glUniform1f(GL20.glGetUniformLocation(p, "ForceTorche"), this.forceTorche);
            GL20.glUniform1f(GL20.glGetUniformLocation(p, "Force"), force);
        }

        private static void vecteur(int p, String nom, Vector3f v) {
            GL20.glUniform3f(GL20.glGetUniformLocation(p, nom), v.x, v.y, v.z);
        }
    }

    /** Couleurs à virgule : en huit bits, une brume sombre ferait des marches d'escalier. */
    private static final class Flottante extends TextureTarget {
        private Flottante(int largeur, int hauteur) {
            super(largeur, hauteur, false, Minecraft.ON_OSX);
        }

        @Override
        public void createBuffers(int largeur, int hauteur, boolean erreurs) {
            super.createBuffers(largeur, hauteur, erreurs);
            GlStateManager._bindTexture(this.colorTextureId);
            GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F, largeur, hauteur, 0, GL11.GL_RGBA, GL11.GL_FLOAT, null);
            GlStateManager._bindTexture(0);
        }
    }
}
