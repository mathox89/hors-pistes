package fr.guetteur.client;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.guetteur.Guetteur;
import fr.guetteur.JumpscarePayload;
import fr.guetteur.PeurPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

public class GuetteurClient implements ClientModInitializer {
    private static final ResourceLocation VIGNETTE = Guetteur.id("textures/gui/vignette.png");
    /** Dans l'ordre des numéros de {@link JumpscarePayload}. */
    private static final ResourceLocation[] VISAGES = {
        Guetteur.id("textures/gui/jumpscare.png"),
        Guetteur.id("textures/gui/jumpscare_pere_noel.png"),
        Guetteur.id("textures/gui/jumpscare_krampus.png")
    };
    private static final int DUREE_JUMPSCARE = 22;

    private static int peur;
    private static float peurAffichee;
    private static boolean brume;
    private static float brumeAffichee;
    private static int jumpscare;
    private static int visage;

    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(GuetteurModel.COUCHE, GuetteurModel::creer);
        EntityModelLayerRegistry.registerModelLayer(PereNoelModel.COUCHE, PereNoelModel::creer);
        EntityModelLayerRegistry.registerModelLayer(KrampusModel.COUCHE, KrampusModel::creer);
        EntityRendererRegistry.register(Guetteur.ENTITE,
                c -> new RodeurRenderer<>(c, new GuetteurModel(c.bakeLayer(GuetteurModel.COUCHE)), 0.4F, "guetteur"));
        EntityRendererRegistry.register(Guetteur.PERE_NOEL,
                c -> new RodeurRenderer<>(c, new PereNoelModel(c.bakeLayer(PereNoelModel.COUCHE)), 0.8F, "pere_noel"));
        EntityRendererRegistry.register(Guetteur.KRAMPUS,
                c -> new RodeurRenderer<>(c, new KrampusModel(c.bakeLayer(KrampusModel.COUCHE)), 0.5F, "krampus"));

        ClientPlayNetworking.registerGlobalReceiver(PeurPayload.TYPE, (payload, contexte) -> {
            peur = payload.peur();
            brume = payload.brume();
        });
        ClientPlayNetworking.registerGlobalReceiver(JumpscarePayload.TYPE, (payload, contexte) -> {
            visage = Mth.clamp(payload.visage(), 0, VISAGES.length - 1);
            jumpscare = DUREE_JUMPSCARE;
            contexte.client().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.GHAST_SCREAM, 0.5F, 1F));
            contexte.client().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ENDERMAN_SCREAM, 0.6F, 1F));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((connexion, client) -> {
            peur = 0;
            peurAffichee = 0;
            brume = false;
            brumeAffichee = 0;
            jumpscare = 0;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.isPaused()) {
                return;
            }
            peurAffichee += (peur - peurAffichee) * 0.08F;
            // La brume met une dizaine de secondes à se lever.
            brumeAffichee = Mth.approach(brumeAffichee, brume ? 1 : 0, 0.005F);
            if (jumpscare > 0) {
                jumpscare--;
            }
        });
        HudRenderCallback.EVENT.register(GuetteurClient::dessiner);
    }

    /** Densité de la brume, de 0 (absente) à 1 (complète). */
    public static float brume() {
        return brumeAffichee;
    }

    private static void dessiner(GuiGraphics g, DeltaTracker delta) {
        int largeur = g.guiWidth();
        int hauteur = g.guiHeight();

        float opacite = Mth.clamp((peurAffichee - 15) / 85F, 0, 1);
        if (opacite > 0) {
            RenderSystem.enableBlend();
            g.setColor(1, 1, 1, opacite);
            g.blit(VIGNETTE, 0, 0, largeur, hauteur, 0, 0, 256, 256, 256, 256);
            g.setColor(1, 1, 1, 1);
        }

        if (jumpscare > 0) {
            float ecoule = DUREE_JUMPSCARE - jumpscare + delta.getGameTimeDeltaPartialTick(false);
            float fondu = Mth.clamp(jumpscare / 8F, 0, 1);
            // Surgit très vite, puis continue d'avancer lentement.
            float zoom = 0.6F + 0.7F * Math.min(1, ecoule / 3F) + ecoule * 0.015F;
            int taille = (int) (hauteur * zoom);
            int x = (largeur - taille) / 2 + (int) (Mth.sin(ecoule * 5F) * 4);
            int y = (hauteur - taille) / 2 + (int) (Mth.cos(ecoule * 6F) * 4);
            g.pose().pushPose();
            g.pose().translate(0, 0, 4000);
            g.fill(0, 0, largeur, hauteur, (int) (fondu * 255) << 24);
            RenderSystem.enableBlend();
            g.setColor(1, 1, 1, fondu);
            g.blit(VISAGES[visage], x, y, taille, taille, 0, 0, 256, 256, 256, 256);
            g.setColor(1, 1, 1, 1);
            g.pose().popPose();
        }
    }
}
