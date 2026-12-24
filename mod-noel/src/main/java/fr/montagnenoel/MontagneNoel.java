package fr.montagnenoel;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;

public class MontagneNoel implements ModInitializer {
    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("montagne"), GenerateurMontagne.CODEC);

        ServerLifecycleEvents.SERVER_STARTED.register(serveur -> {
            ServerLevel monde = serveur.overworld();
            if (!(monde.getChunkSource().getGenerator() instanceof GenerateurMontagne)) {
                return;
            }
            // À la création du monde, on apparaît sur le lac gelé, face au sentier qui monte.
            if (monde.getGameTime() == 0) {
                double[] p = Relief.versSentier(-4);
                float angle = (float) Math.toDegrees(Math.atan2(p[0] - Relief.SENTIER_BAS[0], Relief.SENTIER_BAS[1] - p[1]));
                monde.setDefaultSpawnPos(BlockPos.containing(p[0], Relief.NIVEAU_LAC_ARRIVEE, p[1]), angle);
                monde.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(1, serveur);
            }
            GrotteGlace.creuser(monde);
            // Il neige sans fin, sans que la neige ne recouvre peu à peu les chemins.
            monde.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, serveur);
            monde.getGameRules().getRule(GameRules.RULE_SNOW_ACCUMULATION_HEIGHT).set(0, serveur);
            monde.setWeatherParameters(0, 20 * 60 * 60, true, false);
        });
        // Une fois le village trouvé, c'est là qu'on revient.
        ServerTickEvents.END_WORLD_TICK.register(monde -> {
            if (monde.getGameTime() % 20 != 0 || monde.dimension() != Level.OVERWORLD || !(monde.getChunkSource().getGenerator() instanceof GenerateurMontagne)
                    || Relief.rayon(monde.getSharedSpawnPos().getX(), monde.getSharedSpawnPos().getZ()) < Relief.RAYON_PLATEAU) {
                return;
            }
            for (ServerPlayer joueur : monde.players()) {
                if (Relief.rayon(joueur.getX(), joueur.getZ()) < Relief.RAYON_PLATEAU && !joueur.isSpectator()) {
                    monde.setDefaultSpawnPos(new BlockPos(0, Relief.SOL_VILLAGE + 1, -23), 0);
                    return;
                }
            }
        });
    }

    public static ResourceLocation id(String chemin) {
        return ResourceLocation.fromNamespaceAndPath("montagne_noel", chemin);
    }
}
