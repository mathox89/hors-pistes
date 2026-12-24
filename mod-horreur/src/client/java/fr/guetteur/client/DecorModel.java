package fr.guetteur.client;

import fr.guetteur.Guetteur;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.MeshBuilder;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Décoration sculptée par {@code outils/noel.py} : une liste de faces, dont certaines (les ampoules) brillent. */
record DecorModel(String nom) implements UnbakedModel {
    private static final Material AMPOULES = new Material(TextureAtlas.LOCATION_BLOCKS, Guetteur.id("block/ampoules"));

    private Material texture() {
        return new Material(TextureAtlas.LOCATION_BLOCKS, Guetteur.id("block/" + this.nom));
    }

    @Override
    public Collection<ResourceLocation> getDependencies() {
        return List.of();
    }

    @Override
    public void resolveParents(Function<ResourceLocation, UnbakedModel> modeles) {
    }

    @Override
    public BakedModel bake(ModelBaker four, Function<Material, TextureAtlasSprite> textures, ModelState rotation) {
        TextureAtlasSprite peinture = textures.apply(texture());
        TextureAtlasSprite ampoules = textures.apply(AMPOULES);
        Renderer rendu = RendererAccess.INSTANCE.getRenderer();
        // L'ombrage est déjà peint dans la couleur des sommets.
        RenderMaterial mat = rendu.materialFinder().blendMode(BlendMode.CUTOUT_MIPPED).disableDiffuse(true).ambientOcclusion(TriState.FALSE).find();
        RenderMaterial lumineux = rendu.materialFinder().blendMode(BlendMode.CUTOUT_MIPPED).disableDiffuse(true).ambientOcclusion(TriState.FALSE).emissive(true).find();
        Matrix4f tour = new Matrix4f().translation(0.5F, 0.5F, 0.5F).mul(rotation.getRotation().getMatrix()).translate(-0.5F, -0.5F, -0.5F);
        Vector3f min = new Vector3f(Float.MAX_VALUE);
        Vector3f max = new Vector3f(-Float.MAX_VALUE);
        MeshBuilder chantier = rendu.meshBuilder();
        QuadEmitter q = chantier.getEmitter();
        try (DataInputStream f = new DataInputStream(new BufferedInputStream(
                Minecraft.getInstance().getResourceManager().open(Guetteur.id("maillages/" + this.nom + ".bin"))))) {
            Vector3f p = new Vector3f();
            for (int n = f.readInt(); n > 0; n--) {
                boolean brille = f.readByte() == 1;
                TextureAtlasSprite image = brille ? ampoules : peinture;
                for (int s = 0; s < 4; s++) {
                    p.set(f.readFloat(), f.readFloat(), f.readFloat());
                    tour.transformPosition(p);
                    min.min(p);
                    max.max(p);
                    q.pos(s, p);
                    if (this.nom.startsWith("epee_noel")) {
                        // Ses reflets sont peints : on l'éclaire dans l'axe de la lame pour que le jeu ne ternisse pas l'acier.
                        q.normal(s, 0.7071F, 0.7071F, 0);
                    }
                    q.uv(s, image.getU(f.readFloat()), image.getV(f.readFloat()));
                    int gris = (int) (f.readFloat() * 255);
                    q.color(s, brille ? -1 : 0xFF000000 | gris << 16 | gris << 8 | gris);
                }
                q.material(brille ? lumineux : mat).cullFace(null).nominalFace(null).emit();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Décoration illisible : " + this.nom, e);
        }
        return new Cuit(chantier.build(), peinture, this.nom.startsWith("epee_noel") ? tenueEnMain() : transformations(min, max));
    }

    /** L'épée est couchée en diagonale comme celles du jeu : elle reprend les mêmes positions. */
    private static ItemTransforms tenueEnMain() {
        return new ItemTransforms(
                pose(0, 90, -55, 0, 4, 0.5F, 0.85F), pose(0, -90, 55, 0, 4, 0.5F, 0.85F),
                pose(0, 90, -25, 1.13F, 3.2F, 1.13F, 0.68F), pose(0, -90, 25, 1.13F, 3.2F, 1.13F, 0.68F),
                pose(0, 180, 0, 0, 13, 7, 1), pose(0, 0, 0, 0, 0, 0, 1.08F),
                pose(0, 0, 0, 0, 2, 0, 0.6F), pose(0, 180, 0, 0, 0, 0, 1));
    }

    private static ItemTransform pose(float rx, float ry, float rz, float x, float y, float z, float echelle) {
        return new ItemTransform(new Vector3f(rx, ry, rz), new Vector3f(x, y, z).div(16), new Vector3f(echelle));
    }

    /** Cadre l'objet dans l'inventaire et la main d'après son encombrement réel. */
    private static ItemTransforms transformations(Vector3f min, Vector3f max) {
        Vector3f milieu = new Vector3f(min).add(max).mul(0.5F).sub(0.5F, 0.5F, 0.5F);
        Vector3f t = new Vector3f(max).sub(min);
        float etendue = Math.max(t.y, Math.max(t.x, t.z));
        // Les objets muraux sont vus de face, les autres de trois quarts.
        boolean plat = t.z < 0.45F * t.x && min.z > 0.5F;
        return new ItemTransforms(
                place(milieu, 70, 30, 0.5F / etendue, 0, 0.12F), place(milieu, 70, 30, 0.5F / etendue, 0, 0.12F),
                place(milieu, 0, 200, 0.55F / etendue, 0, 0.1F), place(milieu, 0, 200, 0.55F / etendue, 0, 0.1F),
                place(milieu, 0, 180, 0.9F / etendue, 0, 0.8F), place(milieu, plat ? 0 : 18, plat ? 180 : 205, 0.94F / etendue, 0, 0),
                place(milieu, 0, 0, 0.5F / etendue, 0, 0.15F), place(milieu, 0, 180, 0.9F / etendue, 0, 0));
    }

    private static ItemTransform place(Vector3f milieu, float rx, float ry, float echelle, float dx, float dy) {
        Vector3f decalage = new Vector3f(milieu).mul(-echelle);
        decalage.rotateY((float) Math.toRadians(ry)).rotateX((float) Math.toRadians(rx));
        return new ItemTransform(new Vector3f(rx, ry, 0), decalage.add(dx, dy, 0), new Vector3f(echelle));
    }

    private record Cuit(Mesh maillage, TextureAtlasSprite particules, ItemTransforms poses) implements BakedModel {
        @Override
        public boolean isVanillaAdapter() {
            return false;
        }

        @Override
        public void emitBlockQuads(BlockAndTintGetter monde, BlockState etat, BlockPos pos, Supplier<RandomSource> hasard, RenderContext contexte) {
            this.maillage.outputTo(contexte.getEmitter());
        }

        @Override
        public void emitItemQuads(ItemStack pile, Supplier<RandomSource> hasard, RenderContext contexte) {
            this.maillage.outputTo(contexte.getEmitter());
        }

        @Override
        public List<BakedQuad> getQuads(BlockState etat, Direction face, RandomSource hasard) {
            return List.of();
        }

        @Override
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public boolean isGui3d() {
            return true;
        }

        @Override
        public boolean usesBlockLight() {
            return true;
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return this.particules;
        }

        @Override
        public ItemTransforms getTransforms() {
            return this.poses;
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }
    }
}
