package fr.montagnenoel;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.blending.Blender;

public class GenerateurMontagne extends ChunkGenerator {
    public static final MapCodec<GenerateurMontagne> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)).apply(i, i.stable(GenerateurMontagne::new)));

    private static final ResourceLocation RENNE = ResourceLocation.fromNamespaceAndPath("guetteur", "renne");
    private static final int MIN_Y = -64;
    private static final int PROFONDEUR = 384;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState PIERRE = Blocks.STONE.defaultBlockState();
    private static final BlockState ARDOISE = Blocks.DEEPSLATE.defaultBlockState();
    private static final BlockState ANDESITE = Blocks.ANDESITE.defaultBlockState();
    private static final BlockState TUF = Blocks.TUFF.defaultBlockState();
    private static final BlockState NEIGE = Blocks.SNOW_BLOCK.defaultBlockState();
    private static final BlockState TERRE = Blocks.DIRT.defaultBlockState();

    public GenerateurMontagne(BiomeSource biomes) {
        super(biomes);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState etat, StructureManager structures, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(() -> remplir(chunk), Util.backgroundExecutor());
    }

    private static ChunkAccess remplir(ChunkAccess chunk) {
        Heightmap fond = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        ChunkPos cp = chunk.getPos();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int x = cp.getMinBlockX() + lx;
                int z = cp.getMinBlockZ() + lz;
                double h = Relief.hauteur(x + 0.5, z + 0.5);
                BlockState[] colonne = colonne(x, z, h, Relief.pente(x + 0.5, z + 0.5));
                for (int i = 0; i < colonne.length; i++) {
                    if (colonne[i] != AIR) {
                        int y = MIN_Y + i;
                        chunk.setBlockState(pos.set(x, y, z), colonne[i], false);
                        fond.update(lx, y, lz, colonne[i]);
                        surface.update(lx, y, lz, colonne[i]);
                    }
                }
            }
        }
        return chunk;
    }

    /** Colonne complète, neige comprise. Dernier indice = plus haut bloc non vide. */
    private static BlockState[] colonne(int x, int z, double h, double pente) {
        int sol = (int) Math.floor(h) - 1;
        int eau = Relief.niveauEau(x + 0.5, z + 0.5);
        int sommet = Math.max(sol + 1, eau);
        BlockState[] c = new BlockState[sommet - MIN_Y + 1];
        double grain = Bruit.alea(x, 7, z);
        boolean lac = sol < eau - 1;
        boolean route = Relief.distanceChemin(x + 0.5, z + 0.5) < 2.6 && !lac;
        boolean village = Relief.rayon(x, z) < Relief.RAYON_PLATEAU + 4;

        // La roche affleure là où la pente ne retient plus la neige, un peu moins près des sommets, où elle gèle sur place.
        double seuilRoche = 1.6 + Bruit.rampe(180, 260, h) * 0.2 + Bruit.fractal(83, x / 11.0, z / 11.0, 3) * 0.7;
        boolean roche = !route && pente > seuilRoche;
        double limiteForet = 182 + Bruit.fractal(97, x / 40.0, z / 40.0, 3) * 30;
        boolean alpage = h > limiteForet && !village;

        for (int i = 0; i < c.length; i++) {
            int y = MIN_Y + i;
            int sous = sol - y;
            if (sous < 0) {
                c[i] = AIR;
                if (lac && y <= eau - 1) {
                    c[i] = (y == eau - 1 ? Blocks.ICE : Blocks.WATER).defaultBlockState();
                }
            } else if (y <= MIN_Y + Math.floorMod(Bruit.hash(x, y, z), 4)) {
                c[i] = Blocks.BEDROCK.defaultBlockState();
            } else if (sous > (lac ? 12 : 7) && !(village && sous < 30) && grotte(x, y, z)) {
                c[i] = y < -54 ? Blocks.LAVA.defaultBlockState() : Blocks.CAVE_AIR.defaultBlockState();
            } else if (lac && sous < 3) {
                c[i] = (grain < 0.5 ? Blocks.GRAVEL : Blocks.CLAY).defaultBlockState();
            } else if (route && sous < 2) {
                c[i] = sous > 0 ? TERRE : (grain < 0.45 ? Blocks.GRAVEL : grain < 0.75 ? Blocks.COARSE_DIRT : Blocks.PACKED_MUD).defaultBlockState();
            } else if (!roche && alpage && sous < 3) {
                c[i] = NEIGE;
            } else if (!roche && !alpage && sous == 0) {
                double tapis = Bruit.fractal(101, x / 15.0, z / 15.0, 2);
                c[i] = (tapis > 0.16 ? Blocks.PODZOL : Blocks.GRASS_BLOCK).defaultBlockState().setValue(SnowyDirtBlock.SNOWY, true);
            } else if (!roche && !alpage && sous < 4) {
                c[i] = TERRE;
            } else {
                c[i] = roche(x, y, z);
            }
        }

        if (lac) {
            // Plaques de neige soufflées sur la glace.
            if (Bruit.fractal(113, x / 13.0, z / 13.0, 3) > 0.02) {
                c[eau - MIN_Y] = neige(1);
            }
        } else {
            int couches = 1 + (int) ((h - Math.floor(h)) * 7.99);
            if (route) {
                couches = grain < 0.4 ? 1 : 0;
            } else if (roche) {
                couches = pente < seuilRoche + 0.9 && grain < 0.65 ? 1 + (int) (grain * 4) : 0;
            }
            if (couches > 0) {
                c[sol + 1 - MIN_Y] = neige(couches);
            }
        }
        GrotteGlace.sculpter(x, z, c, MIN_Y);
        Sommet.sculpter(x, z, c, MIN_Y);
        return c;
    }

    static BlockState neige(int couches) {
        return Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, Math.max(1, Math.min(8, couches)));
    }

    /** Strates légèrement inclinées, pour que les falaises ne soient pas d'un gris uniforme. */
    static BlockState roche(int x, int y, int z) {
        if (y < Math.floorMod(Bruit.hash(x, y, z), 8) - 4) {
            return ARDOISE;
        }
        double strate = Bruit.b2(127, (y + x * 0.22 + z * 0.13) / 7.0, (x - z) / 90.0) + (Bruit.alea(x, y, z) - 0.5) * 0.35;
        return strate > 0.32 ? ANDESITE : strate < -0.42 ? TUF : PIERRE;
    }

    private static boolean grotte(int x, int y, int z) {
        double a = Bruit.b3(131, x / 46.0, y / 30.0, z / 46.0);
        if (Math.abs(a) > 0.075) {
            return false;
        }
        return Math.abs(Bruit.b3(137, x / 46.0, y / 30.0, z / 46.0)) < 0.085;
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel monde, ChunkAccess chunk, StructureManager structures) {
        super.applyBiomeDecoration(monde, chunk, structures);
        Foret.planter(monde, chunk);
        Village.poser(monde, chunk);
        GrotteGlace.decorer(monde, chunk.getPos());
        Sommet.ecrire(monde, chunk.getPos());
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor monde, RandomState etat) {
        int sol = (int) Math.floor(Relief.hauteur(x + 0.5, z + 0.5));
        return type == Heightmap.Types.OCEAN_FLOOR_WG || type == Heightmap.Types.OCEAN_FLOOR ? sol : Math.max(sol, Relief.niveauEau(x + 0.5, z + 0.5));
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor monde, RandomState etat) {
        return new NoiseColumn(MIN_Y, colonne(x, z, Relief.hauteur(x + 0.5, z + 0.5), Relief.pente(x + 0.5, z + 0.5)));
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        ChunkPos centre = region.getCenter();
        WorldgenRandom hasard = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
        hasard.setDecorationSeed(region.getSeed(), centre.getMinBlockX(), centre.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(region, region.getBiome(centre.getWorldPosition().atY(100)), centre, hasard);
        BuiltInRegistries.ENTITY_TYPE.getOptional(RENNE).ifPresent(type -> harde(region, centre, hasard, type));
    }

    /** Posée sur la neige elle-même : l'apparition ordinaire échoue dès que la couche dépasse un huitième de bloc. */
    private static void harde(WorldGenRegion region, ChunkPos centre, WorldgenRandom hasard, EntityType<?> type) {
        if (hasard.nextInt(45) != 0) {
            return;
        }
        int voulus = 3 + hasard.nextInt(4);
        for (int essai = 0; essai < 24 && voulus > 0; essai++) {
            BlockPos pos = new BlockPos(centre.getMinBlockX() + hasard.nextInt(16), 0, centre.getMinBlockZ() + hasard.nextInt(16));
            double x = pos.getX() + 0.5;
            double z = pos.getZ() + 0.5;
            double y = Relief.hauteur(x, z);
            if (y < Relief.niveauEau(x, z) + 1 || Relief.pente(x, z) > 1 || !region.noCollision(type.getSpawnAABB(x, y + 0.6, z))) {
                continue;
            }
            Entity e = type.create(region.getLevel());
            if (e != null) {
                e.moveTo(x, y + 0.6, z, hasard.nextFloat() * 360, 0);
                region.addFreshEntityWithPassengers(e);
                voulus--;
            }
        }
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long graine, RandomState etat, BiomeManager biomes, StructureManager structures,
            ChunkAccess chunk, GenerationStep.Carving etape) {
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState etat, ChunkAccess chunk) {
    }

    @Override
    public int getGenDepth() {
        return PROFONDEUR;
    }

    @Override
    public int getSeaLevel() {
        return Relief.NIVEAU_LACS;
    }

    @Override
    public int getMinY() {
        return MIN_Y;
    }

    @Override
    public void addDebugScreenInfo(List<String> lignes, RandomState etat, BlockPos pos) {
    }
}
