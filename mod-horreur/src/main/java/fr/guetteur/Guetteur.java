package fr.guetteur;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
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
import net.minecraft.core.BlockPos;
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

    public static final EntityType<PereNoelEntity> PERE_NOEL = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, id("pere_noel"),
            EntityType.Builder.of(PereNoelEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 1.95F).eyeHeight(1.8F).clientTrackingRange(10).noSave().build("pere_noel"));
    public static final EntityType<KrampusEntity> KRAMPUS = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, id("krampus"),
            EntityType.Builder.of(KrampusEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 1.95F).eyeHeight(1.75F).clientTrackingRange(10).noSave().build("krampus"));

    public static final Item ECLAT = item("eclat_ombre", new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final Item TALISMAN = item("talisman", new TalismanItem(new Item.Properties().durability(300).rarity(Rarity.RARE)));
    public static final Item OEUF = item("guetteur_spawn_egg", new SpawnEggItem(ENTITE, 0x0A0A0C, 0xE8E4D8, new Item.Properties()));

    public static final Item OEUF_PERE_NOEL = item("pere_noel_spawn_egg", new SpawnEggItem(PERE_NOEL, 0xA01418, 0xF2F2F2, new Item.Properties()));
    public static final Item OEUF_KRAMPUS = item("krampus_spawn_egg", new SpawnEggItem(KRAMPUS, 0x1C1614, 0xB01010, new Item.Properties()));

    public static final Item JOURNAL = item("journal", new JournalItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final Item PAGE = item("page_journal", new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final Item LANTERNE = item("lanterne", new LanterneItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    /** Niveau de peur du joueur, de 0 à 100. Sauvegardé, et remis à zéro à la mort. */
    public static final AttachmentType<Integer> PEUR = AttachmentRegistry.createPersistent(id("peur"), Codec.INT);

    /** Secondes de jeu passées en survie avec le mod : fait avancer les phases. Conservé à la mort. */
    public static final AttachmentType<Integer> TENSION = AttachmentRegistry.<Integer>builder()
            .persistent(Codec.INT).copyOnDeath().buildAndRegister(id("tension"));

    /** Chapitre de {@link Histoire} atteint par le joueur. */
    public static final AttachmentType<Integer> CHAPITRE = AttachmentRegistry.<Integer>builder()
            .persistent(Codec.INT).copyOnDeath().buildAndRegister(id("chapitre"));

    /** Tonneau du campement d'Élias, une fois dressé. */
    public static final AttachmentType<BlockPos> CAMP = AttachmentRegistry.<BlockPos>builder()
            .persistent(BlockPos.CODEC).copyOnDeath().buildAndRegister(id("camp"));

    public static final GameRules.Key<GameRules.BooleanValue> HISTOIRE = GameRuleRegistry.register(
            "guetteurHistoire", GameRules.Category.MOBS, GameRuleFactory.createBooleanRule(true));

    public static final GameRules.Key<GameRules.BooleanValue> JUMPSCARES = GameRuleRegistry.register(
            "guetteurJumpscares", GameRules.Category.MOBS, GameRuleFactory.createBooleanRule(true));

    public static final GameRules.Key<GameRules.BooleanValue> NOEL = GameRuleRegistry.register(
            "guetteurCreaturesDeNoel", GameRules.Category.MOBS, GameRuleFactory.createBooleanRule(true));

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(ENTITE, GuetteurEntity.attributs());
        FabricDefaultAttributeRegistry.register(PERE_NOEL, PereNoelEntity.attributs());
        FabricDefaultAttributeRegistry.register(KRAMPUS, KrampusEntity.attributs());

        PayloadTypeRegistry.playS2C().register(PeurPayload.TYPE, PeurPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(JumpscarePayload.TYPE, JumpscarePayload.CODEC);

        ServerTickEvents.END_WORLD_TICK.register(GestionPeur::tick);

        Sons.initialiser();
        Evenements.initialiser();
        Rituel.initialiser();
        EntitySleepEvents.STOP_SLEEPING.register(GestionPeur::reveil);

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e -> {
            e.accept(TALISMAN);
            e.accept(JOURNAL);
            e.accept(LANTERNE);
        });
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(e -> e.accept(ECLAT));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS).register(e -> {
            e.accept(OEUF);
            e.accept(OEUF_PERE_NOEL);
            e.accept(OEUF_KRAMPUS);
        });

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

        LiteralArgumentBuilder<CommandSourceStack> invoquer = Commands.literal("invoquer");
        for (Creature creature : Creature.values()) {
            invoquer.then(Commands.literal(creature.name().toLowerCase(Locale.ROOT)).executes(c -> invoquer(c.getSource(), creature)));
        }
        invoquer.executes(c -> invoquer(c.getSource(), Creature.GUETTEUR));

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
                        .then(Commands.literal("histoire").then(Commands.argument("chapitre", IntegerArgumentType.integer(0, 8))
                                .executes(c -> {
                                    int chapitre = IntegerArgumentType.getInteger(c, "chapitre");
                                    Histoire.atteindre(c.getSource().getPlayerOrException(), chapitre);
                                    c.getSource().sendSuccess(() -> Component.translatable("commands.guetteur.histoire", chapitre), false);
                                    return 1;
                                })))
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
                        .then(invoquer)));
    }

    private static int invoquer(CommandSourceStack source, Creature creature) throws CommandSyntaxException {
        if (GestionPeur.invoquer(source.getPlayerOrException(), creature)) {
            source.sendSuccess(() -> Component.translatable("commands.guetteur.invoquer"), false);
            return 1;
        }
        source.sendFailure(Component.translatable("commands.guetteur.echec"));
        return 0;
    }

    public static ResourceLocation id(String chemin) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, chemin);
    }

    private static Item item(String nom, Item item) {
        return Registry.register(BuiltInRegistries.ITEM, id(nom), item);
    }
}
