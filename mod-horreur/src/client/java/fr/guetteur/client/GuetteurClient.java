package fr.guetteur.client;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.guetteur.CinematiquePayload;
import fr.guetteur.Decorations;
import fr.guetteur.Meteo;
import fr.guetteur.Niveau;
import fr.guetteur.Guetteur;
import fr.guetteur.JumpscarePayload;
import fr.guetteur.LampeItem;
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
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import org.lwjgl.glfw.GLFW;

public class GuetteurClient implements ClientModInitializer {
    private static final ResourceLocation VIGNETTE = Guetteur.id("textures/gui/vignette.png");
    /** Dans l'ordre des numéros de {@link JumpscarePayload}. */
    static KeyMapping touche;
    static final KeyMapping GUIDE = new KeyMapping("key.guetteur.guide", GLFW.GLFW_KEY_G, "key.categories.guetteur");

    private static final KeyMapping BROUILLARD = new KeyMapping("key.guetteur.brouillard", GLFW.GLFW_KEY_B, "key.categories.guetteur");

    private static int peur;
    private static float peurAffichee;
    private static int brume;
    private static float brumeAffichee;
    /** Difficulté actuelle quand le serveur demande de la choisir, sinon -1. */
    private static int niveauEnAttente = -1;
    private static boolean brumeConnue;
    private static float pleinAir = 1;
    /** Cinématique à jouer dès que possible ; -1 si aucune. */
    private static int cinematiqueEnAttente = -1;

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(Guetteur.ENTITE, c -> new RodeurRenderer<>(c, GuetteurModel::new, 0.4F, "guetteur"));
        EntityRendererRegistry.register(Guetteur.PERE_NOEL, PereNoelRenderer::new);
        EntityRendererRegistry.register(Guetteur.KRAMPUS, c -> new RodeurRenderer<>(c, KrampusModel::new, 0.5F, "krampus"));
        EntityRendererRegistry.register(Guetteur.LUTIN_HORREUR, c -> new RodeurRenderer<>(c, m -> new PossedeModel<>(m, 0.3F, 0.85F), 0.35F, "lutin_horreur"));
        EntityRendererRegistry.register(Guetteur.MERE_NOEL_HORREUR, c -> new RodeurRenderer<>(c, m -> new PossedeModel<>(m, 0.18F, 0.7F), 0.5F, "mere_noel_horreur"));
        EntityRendererRegistry.register(Guetteur.NOYEE, c -> new RodeurRenderer<>(c, NoyeeModel::new, 0.4F, "noyee"));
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

        ItemProperties.register(Guetteur.LAMPE, Guetteur.id("allumee"), (pile, monde, porteur, graine) -> LampeItem.allumee(pile) ? 1 : 0);
        ClientPlayNetworking.registerGlobalReceiver(CinematiquePayload.TYPE, (payload, contexte) -> {
            if (payload.film() == CinematiquePayload.FIN_GEANT) {
                contexte.client().setScreen(new EpilogueScreen(contexte.client().level));
            } else {
                cinematiqueEnAttente = payload.film();
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Niveau.Choix.TYPE, (payload, contexte) -> niveauEnAttente = payload.niveau());

        UseBlockCallback.EVENT.register((joueur, monde, main, impact) -> monde.isClientSide && !joueur.isCreative() && !joueur.isSpectator()
                && main == InteractionHand.MAIN_HAND && Carte.reserve(monde, impact.getBlockPos()) ? InteractionResult.SUCCESS : InteractionResult.PASS);
        touche = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.guetteur.carte", GLFW.GLFW_KEY_M, "key.categories.guetteur"));
        KeyBindingHelper.registerKeyBinding(GUIDE);
        KeyBindingHelper.registerKeyBinding(BROUILLARD);
        Brouillard.initialiser();
        EcranMort.initialiser();
        fr.guetteur.GuideItem.ouvrir = () -> net.minecraft.client.Minecraft.getInstance().setScreen(new GuideScreen(null));
        ClientPlayNetworking.registerGlobalReceiver(ObjectifPayload.TYPE, (payload, contexte) -> Carte.recevoir(payload));
        ClientPlayNetworking.registerGlobalReceiver(Meteo.Bulletin.TYPE, (payload, contexte) -> Temps.recevoir(payload));
        ClientPlayNetworking.registerGlobalReceiver(PeurPayload.TYPE, (payload, contexte) -> {
            peur = payload.peur();
            brume = payload.brume();
            if (!brumeConnue) {
                // En arrivant dans la partie, elle est déjà là.
                brumeConnue = true;
                brumeAffichee = brume / 2F;
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(fr.guetteur.PaniquePayload.TYPE, (payload, contexte) -> Panique.recevoir(payload));
        ClientPlayNetworking.registerGlobalReceiver(JumpscarePayload.TYPE, (payload, contexte) -> {
            Sursaut.lancer(contexte.client(), payload.visage(), payload.bref());
        });
        ClientEntityEvents.ENTITY_LOAD.register((entite, monde) -> {
            if (entite instanceof RodeurEntity r) {
                Sursaut.preparer(Minecraft.getInstance(), r.visage());
            }
            if (entite instanceof PereNoelEntity monstre) {
                Minecraft.getInstance().getSoundManager().queueTickingSound(new ThemePereNoel(monstre));
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((connexion, client) -> {
            peur = 0;
            peurAffichee = 0;
            brume = 0;
            brumeAffichee = 0;
            Sursaut.oublier(client);
            client.execute(Panique::arreter);
            brumeConnue = false;
            Temps.oublier();
            cinematiqueEnAttente = -1;
            niveauEnAttente = -1;
            client.execute(Carte::vider);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Attend la fin du chargement du terrain.
            if (cinematiqueEnAttente >= 0 && client.level != null && client.screen == null) {
                client.setScreen(new CinematiqueScreen(null, cinematiqueEnAttente));
                cinematiqueEnAttente = -1;
            }
            if (niveauEnAttente >= 0 && client.level != null && client.screen == null) {
                client.setScreen(new NiveauScreen(niveauEnAttente));
                niveauEnAttente = -1;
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
            while (BROUILLARD.consumeClick()) {
                Brouillard.basculer(client);
            }
            Lampe.tick(client);
            Temps.tick(client);
            Brouillard.tick(client);
            Carte.tick(client);
            peurAffichee += (peur - peurAffichee) * 0.08F;
            // La brume met une dizaine de secondes à se lever.
            brumeAffichee = Mth.approach(brumeAffichee, brume / 2F, 0.005F);
            if (client.level != null && client.player != null) {
                // Sous terre, elle se dissipe.
                boolean dehors = client.level.getBrightness(LightLayer.SKY, BlockPos.containing(client.player.getEyePosition())) > 0;
                pleinAir = Mth.approach(pleinAir, dehors ? 1 : 0, 0.02F);
            }
            Panique.tick(client);
            Sursaut.tick();
        });
        HudRenderCallback.EVENT.register(GuetteurClient::dessiner);
    }

    /** Densité de la brume : 0 absente, 0,5 le brouillard de tous les jours, 1 la purée de pois. */
    public static float brume() {
        return Minecraft.getInstance().screen instanceof EpilogueScreen ? 0 : brumeAffichee * pleinAir;
    }

    /** Ce que la lampe torche du joueur perce de brouillard, de 0 à 1. */
    public static float lampe() {
        return Lampe.force();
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

        Lampe.dessiner(g, delta.getGameTimeDeltaPartialTick(false));
        Panique.dessiner(g, delta.getGameTimeDeltaPartialTick(false));
        Carte.dessiner(g, delta.getGameTimeDeltaPartialTick(false));
        Jauge.dessiner(g, Math.abs(peur - peurAffichee) < 0.6F ? peur : peurAffichee, delta.getGameTimeDeltaPartialTick(false));

        Sursaut.dessiner(g, delta.getGameTimeDeltaPartialTick(false));
    }

    private static <T extends LivingEntity, M extends EntityModel<T>> void habiller(EntityType<?> type, LivingEntityRenderer<T, M> rendu,
            LivingEntityFeatureRendererRegistrationCallback.RegistrationHelper ajout) {
        AccessoiresLayer<T, M> accessoires = AccessoiresLayer.pour(type, rendu);
        if (accessoires != null) {
            ajout.register(accessoires);
        }
    }
}
