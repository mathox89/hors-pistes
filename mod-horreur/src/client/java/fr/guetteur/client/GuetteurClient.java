package fr.guetteur.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.guetteur.CinematiquePayload;
import fr.guetteur.Decorations;
import fr.guetteur.Guetteur;
import fr.guetteur.JumpscarePayload;
import fr.guetteur.ObjectifPayload;
import fr.guetteur.PereNoelEntity;
import fr.guetteur.PeurPayload;
import fr.guetteur.RodeurEntity;
import fr.guetteur.Sons;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

public class GuetteurClient implements ClientModInitializer {
    private static final ResourceLocation VIGNETTE = Guetteur.id("textures/gui/vignette.png");
    /** Dans l'ordre des numéros de {@link JumpscarePayload}. */
    private static final RodeurRenderer<?>[] RENDUS = new RodeurRenderer<?>[5];
    private static final Vector3f LUEUR_BASSE = new Vector3f(0.25F, 0.75F, 0.6F).normalize();
    private static final Vector3f LUEUR_COTE = new Vector3f(-0.9F, -0.1F, 0.25F).normalize();
    private static final int DUREE_JUMPSCARE = 22;

    static final KeyMapping GUIDE = new KeyMapping("key.guetteur.guide", GLFW.GLFW_KEY_G, "key.categories.guetteur");

    private static int peur;
    private static float peurAffichee;
    private static boolean brume;
    private static float brumeAffichee;
    private static int jumpscare;
    private static int visage;
    /** Cinématique à jouer dès que possible ; -1 si aucune. */
    private static int cinematiqueEnAttente = -1;

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(Guetteur.ENTITE, c -> retenir(0, new RodeurRenderer<>(c, GuetteurModel::new, 0.4F, "guetteur")));
        EntityRendererRegistry.register(Guetteur.PERE_NOEL, c -> retenir(1, new RodeurRenderer<>(c, PereNoelModel::new, 0.8F, "pere_noel")));
        EntityRendererRegistry.register(Guetteur.KRAMPUS, c -> retenir(2, new RodeurRenderer<>(c, KrampusModel::new, 0.5F, "krampus")));
        EntityRendererRegistry.register(Guetteur.LUTIN_HORREUR, c -> retenir(3, new RodeurRenderer<>(c, m -> new PossedeModel<>(m, 0.3F, 0.85F), 0.35F, "lutin_horreur")));
        EntityRendererRegistry.register(Guetteur.MERE_NOEL_HORREUR, c -> retenir(4, new RodeurRenderer<>(c, m -> new PossedeModel<>(m, 0.18F, 0.7F), 0.5F, "mere_noel_horreur")));
        EntityRendererRegistry.register(Guetteur.LUTIN, c -> new RodeurRenderer<>(c, m -> new HabitantModel<>(m, true), 0.35F, "lutin"));
        EntityRendererRegistry.register(Guetteur.MERE_NOEL, c -> new RodeurRenderer<>(c, m -> new HabitantModel<>(m, false), 0.5F, "mere_noel"));
        EntityRendererRegistry.register(Guetteur.RENNE, RenneRenderer::new);

        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, rendu, ajout, contexte) -> {
            AccessoiresLayer.charger(contexte.getResourceManager());
            habiller(type, rendu, ajout);
        });
        ModelLoadingPlugin.register(plugin -> plugin.resolveModel().register(c -> {
            String chemin = c.id().getPath();
            String nom = chemin.substring(chemin.lastIndexOf('/') + 1);
            return c.id().getNamespace().equals(Guetteur.MOD_ID) && (Decorations.BLOCS.containsKey(nom) || nom.startsWith("epee_noel")) ? new DecorModel(nom) : null;
        }));

        ClientPlayNetworking.registerGlobalReceiver(CinematiquePayload.TYPE, (payload, contexte) -> cinematiqueEnAttente = payload.film());

        UseBlockCallback.EVENT.register((joueur, monde, main, impact) -> monde.isClientSide && !joueur.isCreative() && !joueur.isSpectator()
                && main == InteractionHand.MAIN_HAND && Carte.reserve(monde, impact.getBlockPos()) ? InteractionResult.SUCCESS : InteractionResult.PASS);
        KeyMapping touche = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.guetteur.carte", GLFW.GLFW_KEY_M, "key.categories.guetteur"));
        KeyBindingHelper.registerKeyBinding(GUIDE);
        ClientPlayNetworking.registerGlobalReceiver(ObjectifPayload.TYPE, (payload, contexte) -> Carte.recevoir(payload));
        ClientPlayNetworking.registerGlobalReceiver(PeurPayload.TYPE, (payload, contexte) -> {
            peur = payload.peur();
            brume = payload.brume();
        });
        ClientPlayNetworking.registerGlobalReceiver(JumpscarePayload.TYPE, (payload, contexte) -> {
            visage = Mth.clamp(payload.visage(), 0, RENDUS.length - 1);
            jumpscare = DUREE_JUMPSCARE;
            contexte.client().getSoundManager().play(visage == 1 ? SimpleSoundInstance.forUI(Sons.HURLEMENT_NOEL, 1.1F, 1F)
                    : SimpleSoundInstance.forUI(SoundEvents.GHAST_SCREAM, 0.5F, 1F));
            contexte.client().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ENDERMAN_SCREAM, 0.6F, 1F));
        });
        ClientEntityEvents.ENTITY_LOAD.register((entite, monde) -> {
            if (entite instanceof PereNoelEntity monstre) {
                Minecraft.getInstance().getSoundManager().queueTickingSound(new ThemePereNoel(monstre));
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((connexion, client) -> {
            peur = 0;
            peurAffichee = 0;
            brume = false;
            brumeAffichee = 0;
            jumpscare = 0;
            cinematiqueEnAttente = -1;
            client.execute(Carte::vider);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Attend la fin du chargement du terrain.
            if (cinematiqueEnAttente >= 0 && client.level != null && client.screen == null) {
                client.setScreen(new CinematiqueScreen(null, cinematiqueEnAttente));
                cinematiqueEnAttente = -1;
            }
            Ambiance.tickClient(client);
            if (client.isPaused()) {
                return;
            }
            while (touche.consumeClick()) {
                Carte.basculer();
            }
            while (GUIDE.consumeClick()) {
                if (client.screen == null && client.level != null) {
                    client.setScreen(new GuideScreen(Carte.recetteUtile()));
                }
            }
            Carte.tick(client);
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

        Carte.dessiner(g, delta.getGameTimeDeltaPartialTick(false));

        if (jumpscare > 0) {
            jumpscare(g, DUREE_JUMPSCARE - jumpscare + delta.getGameTimeDeltaPartialTick(false));
        }
    }

    private static <T extends LivingEntity, M extends EntityModel<T>> void habiller(EntityType<?> type, LivingEntityRenderer<T, M> rendu,
            LivingEntityFeatureRendererRegistrationCallback.RegistrationHelper ajout) {
        AccessoiresLayer<T, M> accessoires = AccessoiresLayer.pour(type, rendu);
        if (accessoires != null) {
            ajout.register(accessoires);
        }
    }

    private static <T extends RodeurEntity> RodeurRenderer<T> retenir(int numero, RodeurRenderer<T> rendu) {
        RENDUS[numero] = rendu;
        return rendu;
    }

    /** La vraie tête de la créature se jette sur l'écran, éclairée par en dessous. */
    private static void jumpscare(GuiGraphics g, float ecoule) {
        int largeur = g.guiWidth();
        int hauteur = g.guiHeight();
        float reste = DUREE_JUMPSCARE - ecoule;
        float eclat = Mth.clamp((reste - 3) / 5F, 0, 1);
        float elan = Math.min(1, ecoule / 3F);
        float taille = hauteur * (0.45F + 0.75F * elan + ecoule * 0.015F);
        float tremblement = hauteur * 0.012F;
        float ouverture = Mth.clamp(ecoule / 4F, 0, 1);
        float penche = Mth.sin(ecoule * 2.6F) * 0.07F;
        int gris = (int) (eclat * 255);
        int couleur = 0xFF000000 | gris << 16 | gris << 8 | gris;
        RodeurRenderer<?> rendu = RENDUS[visage];

        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(0, 0, 4000);
        g.fill(0, 0, largeur, hauteur, (int) (Mth.clamp(reste / 3F, 0, 1) * 255) << 24);
        g.flush();
        pose.translate(largeur / 2F + Mth.sin(ecoule * 5F) * tremblement, hauteur / 2F + Mth.cos(ecoule * 6F) * tremblement, 2000);
        pose.scale(taille, taille, taille);
        pose.mulPose(Axis.YP.rotation(Mth.PI));
        RenderSystem.setShaderLights(LUEUR_BASSE, LUEUR_COTE);
        rendu.getModel().dessinerTete(pose, g.bufferSource().getBuffer(rendu.peau()), ouverture, penche, couleur);
        rendu.getModel().dessinerYeuxTete(pose, g.bufferSource().getBuffer(rendu.yeux()), ouverture, penche, couleur);
        g.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
    }
}
