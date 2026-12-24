package fr.montagnenoel;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;

public class MontagneNoel implements ModInitializer {
    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("montagne"), GenerateurMontagne.CODEC);

        // À la création du monde, on apparaît devant l'église, face au grand sapin.
        ServerLifecycleEvents.SERVER_STARTED.register(serveur -> {
            ServerLevel monde = serveur.overworld();
            if (monde.getGameTime() == 0 && monde.getChunkSource().getGenerator() instanceof GenerateurMontagne) {
                monde.setDefaultSpawnPos(new BlockPos(0, Relief.SOL_VILLAGE + 1, -23), 0);
                monde.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(1, serveur);
            }
        });
    }

    public static ResourceLocation id(String chemin) {
        return ResourceLocation.fromNamespaceAndPath("montagne_noel", chemin);
    }
}
