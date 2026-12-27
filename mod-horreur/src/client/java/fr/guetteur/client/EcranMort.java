package fr.guetteur.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.guetteur.Guetteur;
import fr.guetteur.Sons;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/** Remplace l'écran de mort du jeu. Le décor est confié à une {@link Mort} ; ici, les boutons, le temps qui passe et ce qui a tué. */
public final class EcranMort extends DeathScreen {
    private static ShaderInstance gel;
    private static ShaderInstance camera;
    private static ShaderInstance visage;
    /** Dernière cause connue : le jeu ne la redonne pas s'il doit rouvrir l'écran. */
    private static Component derniere;

    final Ecriture encre = new Ecriture();
    /** Qui a frappé, ou la phrase du jeu si ce n'est pas un monstre du mod. */
    final String cause;
    /** Numéro du visage de l'assassin, comme dans {@link Sursaut} ; -1 si ce n'est pas un monstre du mod. */
    final int tueur;
    final long graine = System.nanoTime();
    private final boolean definitif;
    private final Mort decor;
    private RenderTarget monde;
    private boolean interfaceAvant;
    private boolean ouvert;
    private boolean choisi;
    private SoundInstance son;
    private int ticks;

    public EcranMort(Component cause, boolean definitif) {
        super(cause, definitif);
        if (cause != null) {
            derniere = cause;
        }
        this.definitif = definitif;
        this.tueur = tueur(derniere);
        this.cause = this.tueur >= 0 ? I18n.get("guetteur.mort.tueur." + this.tueur) : derniere == null ? "" : derniere.getString();
        this.decor = Mort.choisir();
    }

    static void initialiser() {
        CoreShaderRegistrationCallback.EVENT.register(c -> {
            c.register(Guetteur.id("mort_gel"), DefaultVertexFormat.POSITION, s -> gel = s);
            c.register(Guetteur.id("mort_camera"), DefaultVertexFormat.POSITION, s -> camera = s);
            c.register(Guetteur.id("mort_visage"), DefaultVertexFormat.POSITION, s -> visage = s);
        });
    }

    static ShaderInstance gel() {
        return gel;
    }

    static ShaderInstance camera() {
        return camera;
    }

    static ShaderInstance visage() {
        return visage;
    }

    private static int tueur(Component c) {
        if (c == null || !(c.getContents() instanceof TranslatableContents t) || t.getArgs().length < 2 || !(t.getArgs()[1] instanceof Component nom)) {
            return -1;
        }
        HoverEvent bulle = nom.getStyle().getHoverEvent();
        HoverEvent.EntityTooltipInfo qui = bulle == null ? null : bulle.getValue(HoverEvent.Action.SHOW_ENTITY);
        EntityType<?> type = qui == null ? null : qui.type;
        return type == Guetteur.ENTITE ? 0 : type == Guetteur.PERE_NOEL ? 1 : type == Guetteur.KRAMPUS ? 2 : type == Guetteur.LUTIN_HORREUR ? 3
                : type == Guetteur.MERE_NOEL_HORREUR ? 4 : type == Guetteur.NOYEE ? 5 : -1;
    }

    String nom() {
        return this.minecraft.getUser().getName();
    }

    long jour() {
        return this.minecraft.level == null ? 1 : this.minecraft.level.getDayTime() / 24000 + 1;
    }

    @Override
    protected void init() {
        if (!this.ouvert) {
            this.ouvert = true;
            this.interfaceAvant = this.minecraft.options.hideGui;
            this.minecraft.options.hideGui = true;
        }
        this.encre.effacer();
        addRenderableWidget(new Choix(0, Component.translatable(this.definitif ? "deathScreen.spectate" : "deathScreen.respawn"), () -> this.minecraft.player.respawn()));
        addRenderableWidget(new Choix(1, Component.translatable("deathScreen.titleScreen"), () -> {
            if (this.minecraft.level != null) {
                this.minecraft.level.disconnect();
            }
            this.minecraft.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
            this.minecraft.setScreen(new EcranTitre());
        }));
    }

    @Override
    public void tick() {
        if (Sursaut.crie()) {
            return;
        }
        if (this.ticks++ == 0) {
            Sursaut.arreter();
            this.son = SimpleSoundInstance.forUI(Sons.MORTS[this.decor.numero()], 1F, 1F);
            this.minecraft.getSoundManager().play(this.son);
        }
    }

    @Override
    public void removed() {
        this.minecraft.options.hideGui = this.interfaceAvant;
        if (this.son != null) {
            this.minecraft.getSoundManager().stop(this.son);
        }
        this.encre.close();
        if (this.monde != null) {
            this.monde.destroyBuffers();
            this.monde = null;
        }
        this.ouvert = false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int x, int y, float delta) {
    }

    @Override
    public boolean mouseClicked(double x, double y, int bouton) {
        for (var e : children()) {
            if (e.mouseClicked(x, y, bouton)) {
                setFocused(e);
                return true;
            }
        }
        return false;
    }

    private float secondes() {
        return this.ticks == 0 ? 0 : (this.ticks - 1 + this.minecraft.getTimer().getGameTimeDeltaPartialTick(true)) / 20F;
    }

    @Override
    public void render(GuiGraphics g, int x, int y, float delta) {
        if (Sursaut.crie()) {
            // Le monstre finit de hurler avant que tout s'arrête.
            Sursaut.dessiner(g, this.minecraft.getTimer().getGameTimeDeltaPartialTick(true));
            return;
        }
        float t = secondes();
        g.flush();
        RenderSystem.disableDepthTest();
        this.decor.dessiner(this, g, t);
        for (var e : children()) {
            ((Renderable) e).render(g, x, y, delta);
        }
        g.flush();
        RenderSystem.enableDepthTest();
    }

    /** Ce que le joueur voyait, à déformer. */
    RenderTarget monde() {
        RenderTarget ecran = this.minecraft.getMainRenderTarget();
        if (this.monde == null) {
            this.monde = new TextureTarget(ecran.width, ecran.height, false, Minecraft.ON_OSX);
            this.monde.setFilterMode(GL11.GL_LINEAR);
        } else if (this.monde.width != ecran.width || this.monde.height != ecran.height) {
            this.monde.resize(ecran.width, ecran.height, Minecraft.ON_OSX);
            this.monde.setFilterMode(GL11.GL_LINEAR);
        }
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, ecran.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.monde.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, ecran.width, ecran.height, 0, 0, ecran.width, ecran.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        ecran.bindWrite(true);
        return this.monde;
    }

    /** Couvre l'écran avec un calcul. {@code nombres} : nom, valeur, nom, valeur… */
    static void couvrir(ShaderInstance s, Object... nombres) {
        RenderSystem.disableBlend();
        s.apply();
        for (int i = 0; i < nombres.length; i += 2) {
            GL20.glUniform1f(GL20.glGetUniformLocation(s.getId(), (String) nombres[i]), ((Number) nombres[i + 1]).floatValue());
        }
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        b.addVertex(-1, -1, 0);
        b.addVertex(1, -1, 0);
        b.addVertex(1, 1, 0);
        b.addVertex(-1, 1, 0);
        BufferUploader.draw(b.buildOrThrow());
        s.clear();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    int texture(ResourceLocation image) {
        return this.minecraft.getTextureManager().getTexture(image).getId();
    }

    /** Une image entière, étirée dans un rectangle. */
    static void image(GuiGraphics g, ResourceLocation image, float x, float y, float l, float h, float r, float v, float b, float a, boolean ajoutee) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(l / 256, h / 256, 1);
        RenderSystem.enableBlend();
        if (ajoutee) {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        } else {
            RenderSystem.defaultBlendFunc();
        }
        g.setColor(r, v, b, a);
        g.blit(image, 0, 0, 256, 256, 0, 0, 256, 256, 256, 256);
        g.setColor(1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
        pose.popPose();
    }

    static float doux(float debut, float fin, float t) {
        float k = Mth.clamp((t - debut) / (fin - debut), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** « Réapparaître » et « Menu principal », écrits dans le décor. */
    private final class Choix extends AbstractButton {
        private final int rang;
        private final Runnable effet;
        private float survol;

        private Choix(int rang, Component texte, Runnable effet) {
            super(0, 0, 10, 10, texte);
            this.rang = rang;
            this.effet = effet;
            this.active = false;
        }

        @Override
        public void onPress() {
            choisi = true;
            this.active = false;
            this.effet.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int sx, int sy, float delta) {
            float h = EcranMort.this.height;
            float t = secondes();
            Mort.Bouton b = decor.bouton(this.rang, EcranMort.this.width, h);
            String texte = getMessage().getString();
            float l = encre.largeur(b.police(), texte, b.corps());
            setX(Math.round(b.x() - l / 2 - h * 0.02F));
            setY(Math.round(b.y() - b.corps() * 0.95F));
            setWidth(Math.round(l + h * 0.04F));
            setHeight(Math.round(b.corps() * 1.4F));
            float visible = doux(decor.choix(), decor.choix() + 0.7F, t);
            this.active = !choisi && t > decor.choix();
            this.survol += ((isHoveredOrFocused() ? 1 : 0) - this.survol) * 0.3F;
            int c = net.minecraft.util.FastColor.ARGB32.lerp(this.survol, 0xFF000000 | b.couleur(), 0xFF000000 | b.vif());
            if (b.ombre() > 0) {
                encre.centrer(g, b.police(), texte, b.x() + h * 0.0022F, b.y() + h * 0.0022F, b.corps(), 0, visible * b.ombre());
            }
            encre.centrer(g, b.police(), texte, b.x(), b.y(), b.corps(), c, visible);
            if (this.survol > 0.02F) {
                float m = l / 2 * this.survol;
                g.fill(Math.round(b.x() - m), Math.round(b.y() + b.corps() * 0.22F), Math.round(b.x() + m), Math.round(b.y() + b.corps() * 0.22F) + 1,
                        (int) (visible * this.survol * 200) << 24 | c & 0xFFFFFF);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput sortie) {
            defaultButtonNarrationText(sortie);
        }
    }
}
