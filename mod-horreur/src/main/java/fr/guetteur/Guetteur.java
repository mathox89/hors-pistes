package fr.guetteur;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.serialization.Codec;
import java.util.Locale;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.GameRules;

public class Guetteur implements ModInitializer {
    public static final String MOD_ID = "guetteur";

    public static final EntityType<GuetteurEntity> ENTITE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, id("guetteur"),
            EntityType.Builder.of(GuetteurEntity::new, MobCategory.MONSTER)
                    // Plus bas que le modèle (2,7 blocs) : il se courbe pour passer portes et tunnels.
                    .sized(0.7F, 1.95F).eyeHeight(1.8F).clientTrackingRange(10).noSave().build("guetteur"));

    public static final Item ECLAT = item("eclat_ombre", new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final Item TALISMAN = item("talisman", new TalismanItem(new Item.Properties().durability(300).rarity(Rarity.RARE)));
    public static final Item OEUF = item("guetteur_spawn_egg", new SpawnEggItem(ENTITE, 0x0A0A0C, 0xE8E4D8, new Item.Properties()));

    /** Niveau de peur du joueur, de 0 à 100. Sauvegardé, et remis à zéro à la mort. */
    public static final AttachmentType<Integer> PEUR = AttachmentRegistry.createPersistent(id("peur"), Codec.INT);

    /** Secondes de jeu passées en survie avec le mod : fait avancer les phases. Conservé à la mort. */
    public static final AttachmentType<Integer> TENSION = AttachmentRegistry.<Integer>builder()
            .persistent(Codec.INT).copyOnDeath().buildAndRegister(id("tension"));

    public static final GameRules.Key<GameRules.BooleanValue> JUMPSCARES = GameRuleRegistry.register(
            "guetteurJumpscares", GameRules.Category.MOBS, GameRuleFactory.createBooleanRule(true));

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(ENTITE, GuetteurEntity.attributs());

        PayloadTypeRegistry.playS2C().register(PeurPayload.TYPE, PeurPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(JumpscarePayload.TYPE, JumpscarePayload.CODEC);

        ServerTickEvents.END_WORLD_TICK.register(GestionPeur::tick);

        Evenements.initialiser();
        EntitySleepEvents.STOP_SLEEPING.register(GestionPeur::reveil);

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e -> e.accept(TALISMAN));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(e -> e.accept(ECLAT));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS).register(e -> e.accept(OEUF));

        LiteralArgumentBuilder<CommandSourceStack> evenement = Commands.literal("evenement");
        for (Evenements e : Evenements.values()) {
            evenement.then(Commands.literal(e.name().toLowerCase(Locale.ROOT)).executes(c -> {
                ServerPlayer joueur = c.getSource().getPlayerOrException();
                if (e.lancer(joueur.serverLevel(), joueur)) {
                    return 1;
                }
                c.getSource().sendFailure(Component.translatable("commands.guetteur.evenement.echec"));
                return 0;
            }));
        }

        CommandRegistrationCallback.EVENT.register((dispatcher, registries, env) -> dispatcher.register(
                Commands.literal("guetteur").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("peur").then(Commands.argument("niveau", IntegerArgumentType.integer(0, 100))
                                .executes(c -> {
                                    int niveau = IntegerArgumentType.getInteger(c, "niveau");
                                    GestionPeur.definir(c.getSource().getPlayerOrException(), niveau);
                                    c.getSource().sendSuccess(() -> Component.translatable("commands.guetteur.peur", niveau), false);
                                    return niveau;
                                })))
                        .then(evenement)
                        .then(Commands.literal("phase").then(Commands.argument("phase", IntegerArgumentType.integer(0, 3))
                                .executes(c -> {
                                    int phase = IntegerArgumentType.getInteger(c, "phase");
                                    GestionPeur.definirPhase(c.getSource().getPlayerOrException(), phase);
                                    c.getSource().sendSuccess(() -> Component.translatable("commands.guetteur.phase", phase), false);
                                    return 1;
                                })))
                        .then(Commands.literal("brume").then(Commands.argument("active", BoolArgumentType.bool())
                                .executes(c -> {
                                    GestionPeur.brumeForcee = BoolArgumentType.getBool(c, "active");
                                    c.getSource().sendSuccess(() -> Component.translatable("commands.guetteur.brume"), false);
                                    return 1;
                                })))
                        .then(Commands.literal("invoquer").executes(c -> {
                            if (GestionPeur.invoquer(c.getSource().getPlayerOrException())) {
                                c.getSource().sendSuccess(() -> Component.translatable("commands.guetteur.invoquer"), false);
                                return 1;
                            }
                            c.getSource().sendFailure(Component.translatable("commands.guetteur.echec"));
                            return 0;
                        }))));
    }

    public static ResourceLocation id(String chemin) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, chemin);
    }

    private static Item item(String nom, Item item) {
        return Registry.register(BuiltInRegistries.ITEM, id(nom), item);
    }
}
