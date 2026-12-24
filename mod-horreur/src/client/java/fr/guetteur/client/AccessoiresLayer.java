package fr.guetteur.client;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.guetteur.Guetteur;
import fr.guetteur.mixin.client.AgeableListModelAccessor;
import fr.guetteur.mixin.client.ModelPartAccessor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;

/** Bonnet, bois de renne ou écharpe portés par les animaux et monstres du jeu. */
public class AccessoiresLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    /** Os menant de la racine du modèle à la tête, et le cube du crâne. */
    private record Tete(List<ModelPart> chemin, ModelPart.Cube crane) {
    }

    private static final Set<EntityType<?>> EXCLUS = Set.of(EntityType.PLAYER, EntityType.ARMOR_STAND, EntityType.SHULKER, EntityType.PHANTOM,
            EntityType.BAT, EntityType.GIANT);
    private static final Set<EntityType<?>> BOIS = Set.of(EntityType.COW, EntityType.PIG, EntityType.SHEEP, EntityType.HORSE,
            EntityType.DONKEY, EntityType.MULE, EntityType.CAMEL);
    /** Déjà coiffés : l'écharpe leur suffit. */
    private static final Set<EntityType<?>> COIFFES = Set.of(EntityType.WITCH, EntityType.GOAT, EntityType.MOOSHROOM);

    private static Accessoire bonnet;
    private static Accessoire bois;
    private static Accessoire echarpe;

    private record Accessoire(Maillage maillage, RenderType type) {
        static Accessoire charger(ResourceManager r, String nom) {
            return new Accessoire(Maillage.charger(r, nom), RodeurRenderer.peau(Guetteur.id("textures/entity/" + nom + ".png")));
        }
    }

    private final Tete tete;
    private final Accessoire coiffe;
    private final boolean cou;

    private AccessoiresLayer(RenderLayerParent<T, M> parent, Tete tete, Accessoire coiffe, boolean cou) {
        super(parent);
        this.tete = tete;
        this.coiffe = coiffe;
        this.cou = cou;
    }

    static void charger(ResourceManager r) {
        bonnet = Accessoire.charger(r, "bonnet");
        bois = Accessoire.charger(r, "bois");
        echarpe = Accessoire.charger(r, "echarpe");
    }

    /** Renvoie null si cet être n'a pas de tête reconnaissable ou ne doit rien porter. */
    static <T extends LivingEntity, M extends EntityModel<T>> AccessoiresLayer<T, M> pour(EntityType<?> type, LivingEntityRenderer<T, M> rendu) {
        MobCategory c = type.getCategory();
        if (EXCLUS.contains(type) || c == MobCategory.WATER_CREATURE || c == MobCategory.WATER_AMBIENT || c == MobCategory.UNDERGROUND_WATER_CREATURE
                || c == MobCategory.AXOLOTLS || BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(Guetteur.MOD_ID)) {
            return null;
        }
        M modele = rendu.getModel();
        Tete tete = chercher(modele);
        if (tete == null) {
            return null;
        }
        Accessoire coiffe = COIFFES.contains(type) ? null : BOIS.contains(type) ? bois : bonnet;
        boolean cou = modele instanceof HumanoidModel<?> || modele instanceof VillagerModel<?> || modele instanceof IllagerModel<?>
                || type == EntityType.CREEPER || type == EntityType.SNOW_GOLEM || type == EntityType.WITCH;
        return coiffe == null && !cou ? null : new AccessoiresLayer<>(rendu, tete, coiffe, cou);
    }

    private static Tete chercher(EntityModel<?> modele) {
        List<ModelPart> chemin = new ArrayList<>();
        ModelPart racine;
        if (modele instanceof HierarchicalModel<?> h) {
            racine = h.root();
        } else if (modele instanceof HeadedModel h) {
            racine = h.getHead();
        } else if (modele instanceof AgeableListModel<?> a) {
            Iterator<ModelPart> tetes = ((AgeableListModelAccessor) a).guetteur$tetes().iterator();
            if (!tetes.hasNext()) {
                return null;
            }
            racine = tetes.next();
        } else {
            return null;
        }
        boolean trouve = descendre(racine, chemin);
        if (!trouve && modele instanceof HierarchicalModel<?>) {
            return null;
        }
        if (!trouve) {
            chemin.add(racine);
        }
        // Le crâne est parfois dans un enfant, comme chez le loup.
        ModelPart bout = chemin.getLast();
        ModelPart.Cube crane = plusGros(bout);
        if (crane == null) {
            for (ModelPart enfant : ((ModelPartAccessor) (Object) bout).guetteur$enfants().values()) {
                crane = plusGros(enfant);
                if (crane != null) {
                    chemin.add(enfant);
                    break;
                }
            }
        }
        return crane == null ? null : new Tete(List.copyOf(chemin), crane);
    }

    private static boolean descendre(ModelPart os, List<ModelPart> chemin) {
        chemin.add(os);
        var enfants = ((ModelPartAccessor) (Object) os).guetteur$enfants();
        for (String nom : new String[] {"head", "real_head"}) {
            if (enfants.containsKey(nom)) {
                chemin.add(enfants.get(nom));
                return true;
            }
        }
        for (ModelPart enfant : enfants.values()) {
            if (descendre(enfant, chemin)) {
                return true;
            }
        }
        chemin.removeLast();
        return false;
    }

    private static ModelPart.Cube plusGros(ModelPart os) {
        return ((ModelPartAccessor) (Object) os).guetteur$cubes().stream()
                .max(Comparator.comparingDouble(c -> (c.maxX - c.minX) * (c.maxY - c.minY) * (c.maxZ - c.minZ))).orElse(null);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource tampons, int lumiere, T e, float marche, float vitesse, float delta, float age, float lacet, float tangage) {
        if (e.isInvisible()) {
            return;
        }
        pose.pushPose();
        if (e.isBaby()) {
            if (!(getParentModel() instanceof HumanoidModel<?>)) {
                // Les petits des autres modèles ont une tête décalée : ils restent nus.
                if (getParentModel() instanceof AgeableListModel<?>) {
                    pose.popPose();
                    return;
                }
            } else {
                pose.scale(0.75F, 0.75F, 0.75F);
                pose.translate(0, 1, 0);
            }
        }
        int liste = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(e.position()) > 256 ? Maillage.LOIN : Maillage.COMPLET;
        int teinte = LivingEntityRenderer.getOverlayCoords(e, 0);
        ModelPart.Cube c = this.tete.crane;
        float echelle = (c.maxX - c.minX) / 8;
        List<ModelPart> chemin = this.tete.chemin;
        for (int i = 0; i < chemin.size() - 1; i++) {
            chemin.get(i).translateAndRotate(pose);
        }
        ModelPart os = chemin.getLast();
        // Un sur deux environ porte l'écharpe, toujours le même.
        if (this.cou && (this.coiffe == null || (e.getUUID().getLeastSignificantBits() & 1) == 0)) {
            pose.pushPose();
            // Elle suit le cou, pas les mouvements de tête.
            pose.translate(os.x / 16, (os.y + c.maxY) / 16, os.z / 16);
            pose.scale(echelle, echelle, echelle);
            dessiner(echarpe, pose, tampons, liste, lumiere, teinte);
            pose.popPose();
        }
        if (this.coiffe != null && e.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
            os.translateAndRotate(pose);
            pose.translate((c.minX + c.maxX) / 32, c.minY / 16, (c.minZ + c.maxZ) / 32);
            pose.scale(echelle, echelle, echelle);
            dessiner(this.coiffe, pose, tampons, liste, lumiere, teinte);
        }
        pose.popPose();
    }

    private static void dessiner(Accessoire a, PoseStack pose, MultiBufferSource tampons, int liste, int lumiere, int teinte) {
        a.maillage.dessiner(pose, tampons.getBuffer(a.type), liste, lumiere, teinte, -1);
    }
}
