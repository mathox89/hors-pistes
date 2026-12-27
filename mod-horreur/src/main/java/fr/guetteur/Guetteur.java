package fr.guetteur;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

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

    public static final EntityType<NoyeeEntity> NOYEE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, id("noyee"),
            EntityType.Builder.of(NoyeeEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 1.95F).eyeHeight(1.7F).clientTrackingRange(10).noSave().build("noyee"));

    public static final EntityType<LutinEntity> LUTIN = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, id("lutin"),
            EntityType.Builder.of(LutinEntity::new, MobCategory.MISC)
                    .sized(0.55F, 1.35F).eyeHeight(1.1F).clientTrackingRange(10).build());
    public static final EntityType<LutinHorreurEntity> LUTIN_HORREUR = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, id("lutin_horreur"),
            EntityType.Builder.of(LutinHorreurEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.4F).eyeHeight(1.15F).clientTrackingRange(10).build());
    public static final EntityType<MereNoelEntity> MERE_NOEL = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, id("mere_noel"),
            EntityType.Builder.of(MereNoelEntity::new, MobCategory.MISC)
                    .sized(0.7F, 1.85F).eyeHeight(1.6F).clientTrackingRange(10).build());
    public static final EntityType<MereNoelHorreurEntity> MERE_NOEL_HORREUR = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, id("mere_noel_horreur"),
            EntityType.Builder.of(MereNoelHorreurEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 1.9F).eyeHeight(1.65F).clientTrackingRange(10).build());
    public static final EntityType<RenneEntity> RENNE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE, id("renne"),
            FabricEntityType.Builder.createMob(RenneEntity::new, MobCategory.CREATURE, m -> m.defaultAttributes(RenneEntity::attributs)
                            .spawnRestriction(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, RenneEntity::peutApparaitre))
                    .sized(1.1F, 1.6F).eyeHeight(1.75F).clientTrackingRange(10).build());

    public static final Item ECLAT = item("eclat_ombre", new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final Item TALISMAN = item("talisman", new TalismanItem(new Item.Properties().durability(300).rarity(Rarity.RARE)));
    public static final Item OEUF = item("guetteur_spawn_egg", new SpawnEggItem(ENTITE, 0x0A0A0C, 0xE8E4D8, new Item.Properties()));

    public static final Item OEUF_PERE_NOEL = item("pere_noel_spawn_egg", new SpawnEggItem(PERE_NOEL, 0xA01418, 0xF2F2F2, new Item.Properties()));
    public static final Item OEUF_KRAMPUS = item("krampus_spawn_egg", new SpawnEggItem(KRAMPUS, 0x1C1614, 0xB01010, new Item.Properties()));
    public static final List<Item> OEUFS = List.of(
            item("noyee_spawn_egg", new SpawnEggItem(NOYEE, 0x7C929E, 0x0D0F13, new Item.Properties())),
            item("renne_spawn_egg", new SpawnEggItem(RENNE, 0x70523C, 0xBAA892, new Item.Properties())),
            item("lutin_spawn_egg", new SpawnEggItem(LUTIN, 0x1A5C2C, 0xE2AC92, new Item.Properties())),
            item("lutin_horreur_spawn_egg", new SpawnEggItem(LUTIN_HORREUR, 0x1E3A22, 0x8E8E84, new Item.Properties())),
            item("mere_noel_spawn_egg", new SpawnEggItem(MERE_NOEL, 0xA4181E, 0xE2DCD0, new Item.Properties())),
            item("mere_noel_horreur_spawn_egg", new SpawnEggItem(MERE_NOEL_HORREUR, 0x601012, 0x8E8E84, new Item.Properties())));

    public static final Item JOURNAL = item("journal", new JournalItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final Item PAGE = item("page_journal", new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final Item CLE = item("cle", new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    /** De la plus faible à la plus forte. La rouge est la première à avoir existé, d'où son nom. */
    public static final Item EPEE_VERTE = item("epee_noel_verte", new EpeeNoelItem(Tiers.IRON, Rarity.UNCOMMON, 7, 10));
    public static final Item EPEE = item("epee_noel", new EpeeNoelItem(Tiers.DIAMOND, Rarity.RARE, 8, 14));
    public static final Item EPEE_BLEUE = item("epee_noel_bleue", new EpeeNoelItem(Tiers.DIAMOND, Rarity.EPIC, 9, 17));
    public static final Item EPEE_OR = item("epee_noel_or", new EpeeNoelItem(Tiers.NETHERITE, Rarity.EPIC, 11, 20));
    public static final Item LANTERNE = item("lanterne", new LanterneItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final Item CHOCOLAT = item("chocolat_chaud", new ChocolatItem(new Item.Properties().stacksTo(16)
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(4).saturationModifier(0.6F).alwaysEdible()
                    .usingConvertsTo(net.minecraft.world.item.Items.BOWL).build())));
    public static final Item GUIDE = item("livre_veilleur", new GuideItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final AttachmentType<Boolean> GUIDE_RECU = AttachmentRegistry.<Boolean>builder()
            .persistent(Codec.BOOL).copyOnDeath().buildAndRegister(id("guide_recu"));
    /** Vrai tant que la lampe torche est allumée. */
    public static final DataComponentType<Boolean> ALLUMEE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("allumee"),
            DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
    public static final Item LAMPE = item("lampe_torche", new LampeItem(new Item.Properties().stacksTo(1)));
    public static final Item COEUR_GLACE = item("coeur_glace", new CoeurGlaceItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final AttachmentType<Boolean> LAMPE_RECUE = AttachmentRegistry.<Boolean>builder()
            .persistent(Codec.BOOL).copyOnDeath().buildAndRegister(id("lampe_recue"));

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

    /** Endroit du chapitre en cours et nombre d'étapes faites : voir {@link Quetes}. */
    public static final AttachmentType<BlockPos> LIEU = AttachmentRegistry.<BlockPos>builder()
            .persistent(BlockPos.CODEC).copyOnDeath().buildAndRegister(id("lieu"));
    public static final AttachmentType<Integer> PROGRES = AttachmentRegistry.<Integer>builder()
            .persistent(Codec.INT).copyOnDeath().buildAndRegister(id("progres"));
    /** Vrai quand le facteur a été ramené au village : la route ne se refait pas. */
    public static final AttachmentType<Boolean> ROUTE_FINIE = AttachmentRegistry.<Boolean>builder()
            .persistent(Codec.BOOL).copyOnDeath().buildAndRegister(id("route_finie"));
    /** Vrai quand le géant a été vaincu : il ne marche plus dans la forêt. */
    public static final AttachmentType<Boolean> SOMMET_FINI = AttachmentRegistry.<Boolean>builder()
            .persistent(Codec.BOOL).copyOnDeath().buildAndRegister(id("sommet_fini"));
    /** Fin choisie avec Élias : vrai s'il a été pardonné. */
    public static final AttachmentType<Boolean> PARDON = AttachmentRegistry.<Boolean>builder()
            .persistent(Codec.BOOL).copyOnDeath().buildAndRegister(id("pardon"));

    /** Vrai dès que le joueur a vu la cinématique dans ce monde. */
    public static final AttachmentType<Boolean> CINEMATIQUE = AttachmentRegistry.<Boolean>builder()
            .persistent(Codec.BOOL).copyOnDeath().buildAndRegister(id("cinematique"));

    /** Sur le monde : la difficulté a été choisie ; le géant est mort et le village revit. */
    public static final AttachmentType<Boolean> NIVEAU_CHOISI = AttachmentRegistry.createPersistent(id("niveau_choisi"), Codec.BOOL);
    public static final AttachmentType<Boolean> VILLAGE_LIBRE = AttachmentRegistry.createPersistent(id("village_libre"), Codec.BOOL);

    /** Numéro de {@link Niveau} : 0 facile, 1 normal, 2 cauchemar. */
    public static final GameRules.Key<GameRules.IntegerValue> NIVEAU = GameRuleRegistry.register(
            "guetteurNiveau", GameRules.Category.MOBS, GameRuleFactory.createIntRule(1, 0, 2));

    public static final GameRules.Key<GameRules.BooleanValue> HISTOIRE = GameRuleRegistry.register(
            "guetteurHistoire", GameRules.Category.MOBS, GameRuleFactory.createBooleanRule(true));

    /** Combien de fois plus vite passe la journée ; la nuit garde sa durée. 1 = durée normale. */
    public static final GameRules.Key<GameRules.IntegerValue> VITESSE_JOUR = GameRuleRegistry.register(
            "guetteurVitesseJour", GameRules.Category.UPDATES, GameRuleFactory.createIntRule(3, 1, 20));

    /** Garder ses objets et son expérience en mourant : active keepInventory à l'ouverture du monde. */
    public static final GameRules.Key<GameRules.BooleanValue> GARDER_INVENTAIRE = GameRuleRegistry.register(
            "guetteurGarderInventaire", GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(true));
    public static final GameRules.Key<GameRules.BooleanValue> JUMPSCARES = GameRuleRegistry.register(
            "guetteurJumpscares", GameRules.Category.MOBS, GameRuleFactory.createBooleanRule(true));

    /** Brouillard permanent, qui s'épaissit certaines nuits. */
    public static final GameRules.Key<GameRules.BooleanValue> BROUILLARD = GameRuleRegistry.register(
            "guetteurBrouillard", GameRules.Category.UPDATES, GameRuleFactory.createBooleanRule(true));

    public static final GameRules.Key<GameRules.BooleanValue> NOEL = GameRuleRegistry.register(
            "guetteurCreaturesDeNoel", GameRules.Category.MOBS, GameRuleFactory.createBooleanRule(true));

    /** Soleil, nuages, neige, pluie, orage, tempête ou brouillard selon les jours : voir {@link Meteo}. */
    public static final GameRules.Key<GameRules.BooleanValue> METEO = GameRuleRegistry.register(
            "guetteurMeteo", GameRules.Category.UPDATES, GameRuleFactory.createBooleanRule(true));

    static final int DEBUT_NUIT = 13000;

    private static void raccourcirJour(ServerLevel monde) {
        int vitesse = monde.getGameRules().getInt(VITESSE_JOUR);
        long reste = DEBUT_NUIT - monde.getDayTime() % 24000;
        if (vitesse <= 1 || reste <= 0 || monde.dimension() != Level.OVERWORLD || !monde.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)
                || !monde.tickRateManager().runsNormally() || monde.players().isEmpty()) {
            return;
        }
        monde.setDayTime(monde.getDayTime() + Math.min(vitesse - 1, reste));
        // Envoyée à chaque tick : sinon le soleil avancerait par à-coups.
        monde.getServer().getPlayerList().broadcastAll(
                new ClientboundSetTimePacket(monde.getGameTime(), monde.getDayTime(), true), monde.dimension());
    }

    /** Minutes réelles avant la nuit, arrondies au-dessus. */
    static long minutesAvantNuit(ServerLevel monde) {
        long avant = Math.floorMod(DEBUT_NUIT - monde.getDayTime(), 24000L);
        long jour = Math.min(avant, DEBUT_NUIT);
        return 1 + (jour / Math.max(1, monde.getGameRules().getInt(VITESSE_JOUR)) + avant - jour) / 1200;
    }

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(ENTITE, GuetteurEntity.attributs());
        FabricDefaultAttributeRegistry.register(PERE_NOEL, PereNoelEntity.attributs());
        FabricDefaultAttributeRegistry.register(KRAMPUS, KrampusEntity.attributs());
        FabricDefaultAttributeRegistry.register(NOYEE, NoyeeEntity.attributs());
        FabricDefaultAttributeRegistry.register(LUTIN, HabitantEntity.attributs(0.25));
        FabricDefaultAttributeRegistry.register(MERE_NOEL, HabitantEntity.attributs(0.2));
        FabricDefaultAttributeRegistry.register(LUTIN_HORREUR, LutinHorreurEntity.attributs());
        FabricDefaultAttributeRegistry.register(MERE_NOEL_HORREUR, MereNoelHorreurEntity.attributs());

        // Des hardes de rennes partout où il neige, y compris dans les biomes d'autres mods.
        BiomeModifications.addSpawn(c -> c.getBiome().getBaseTemperature() < 0.15F, MobCategory.CREATURE, RENNE, 14, 3, 6);

        PayloadTypeRegistry.playS2C().register(PeurPayload.TYPE, PeurPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(Meteo.Bulletin.TYPE, Meteo.Bulletin.CODEC);
        PayloadTypeRegistry.playS2C().register(PaniquePayload.TYPE, PaniquePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(JumpscarePayload.TYPE, JumpscarePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CinematiquePayload.TYPE, CinematiquePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ObjectifPayload.TYPE, ObjectifPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(Niveau.Choix.TYPE, Niveau.Choix.CODEC);
        PayloadTypeRegistry.playC2S().register(Niveau.Choix.TYPE, Niveau.Choix.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Niveau.Choix.TYPE, (payload, contexte) -> {
            if (Niveau.peutChoisir(contexte.player())) {
                annoncerNiveau(contexte.player(), Niveau.numero(payload.niveau()));
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((connexion, serveur) -> {
            Histoire.oublier(connexion.player);
            Panique.oublier(connexion.player);
        });
        ServerPlayConnectionEvents.JOIN.register((connexion, envoi, serveur) -> {
            ServerPlayer joueur = connexion.player;
            Histoire.oublier(joueur);
            // Toutes nos fabrications apparaissent aussi dans le livre de recettes du jeu.
            joueur.awardRecipes(serveur.getRecipeManager().getRecipes().stream().filter(r -> r.id().getNamespace().equals(MOD_ID)).toList());
            if (!joueur.getAttachedOrElse(CINEMATIQUE, false) && joueur.serverLevel().getGameRules().getBoolean(HISTOIRE)) {
                jouerCinematique(joueur, CinematiquePayload.DEBUT);
            }
            if (!serveur.overworld().getAttachedOrElse(NIVEAU_CHOISI, false) && Niveau.peutChoisir(joueur)) {
                demanderNiveau(joueur);
            }
        });

        ServerTickEvents.END_WORLD_TICK.register(GestionPeur::tick);
        ServerTickEvents.END_WORLD_TICK.register(Guetteur::raccourcirJour);
        ServerTickEvents.END_WORLD_TICK.register(Meteo::tick);
        Meteo.initialiser();

        Sons.initialiser();
        Decorations.initialiser();
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("epee"), RecetteEpee.TYPE);
        Evenements.initialiser();
        ServerLifecycleEvents.SERVER_STARTED.register(serveur -> {
            Grotte.vider();
            Epilogue.oublier();
            if (serveur.getGameRules().getBoolean(GARDER_INVENTAIRE)) {
                serveur.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(true, serveur);
            }
        });
        Rituel.initialiser();
        Quetes.initialiser();
        Finale.initialiser();
        Assaut.initialiser();
        Geant.initialiser();
        Renouveau.initialiser();
        EntitySleepEvents.STOP_SLEEPING.register(GestionPeur::reveil);
        EntitySleepEvents.ALLOW_SLEEPING.register((dormeur, lit) ->
                dormeur instanceof ServerPlayer joueur && Histoire.troublerSommeil(joueur) ? Player.BedSleepingProblem.OTHER_PROBLEM : null);

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e -> {
            e.accept(TALISMAN);
            e.accept(GUIDE);
            e.accept(CHOCOLAT);
            e.accept(JOURNAL);
            e.accept(LANTERNE);
            e.accept(LAMPE);
            e.accept(COEUR_GLACE);
        });
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT).register(e -> {
            e.accept(EPEE_VERTE);
            e.accept(EPEE);
            e.accept(EPEE_BLEUE);
            e.accept(EPEE_OR);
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
        LiteralArgumentBuilder<CommandSourceStack> meteo = Commands.literal("meteo").then(Commands.literal("auto").executes(c -> {
            Meteo.auroreForcee = null;
            return changerTemps(c.getSource(), null);
        })).then(Commands.literal("aurore").executes(c -> {
            Meteo.auroreForcee = true;
            return changerTemps(c.getSource(), Meteo.SOLEIL);
        }));
        for (Meteo m : Meteo.values()) {
            meteo.then(Commands.literal(m.name().toLowerCase(Locale.ROOT)).executes(c -> {
                Meteo.auroreForcee = null;
                return changerTemps(c.getSource(), m);
            }));
        }
        invoquer.executes(c -> invoquer(c.getSource(), Creature.GUETTEUR));

        // En solo, marche même quand les commandes sont désactivées dans le monde.
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, env) -> dispatcher.register(
                Commands.literal("epee").requires(s -> s.hasPermission(2) || s.getServer() != null && s.getServer().isSingleplayer())
                        .executes(c -> donnerEpee(c.getSource(), EPEE))
                        .then(Commands.literal("verte").executes(c -> donnerEpee(c.getSource(), EPEE_VERTE)))
                        .then(Commands.literal("rouge").executes(c -> donnerEpee(c.getSource(), EPEE)))
                        .then(Commands.literal("bleue").executes(c -> donnerEpee(c.getSource(), EPEE_BLEUE)))
                        .then(Commands.literal("or").executes(c -> donnerEpee(c.getSource(), EPEE_OR)))));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, env) -> dispatcher.register(
                Commands.literal("ombre").requires(s -> s.hasPermission(2) || s.getServer() != null && s.getServer().isSingleplayer())
                        .executes(c -> Finale.provoquer(c.getSource().getPlayerOrException()) ? 1 : 0)));
        var difficulte = Commands.literal("niveau").requires(s -> s.hasPermission(2) || s.getServer() != null && s.getServer().isSingleplayer())
                .executes(c -> demanderNiveau(c.getSource().getPlayerOrException()));
        for (Niveau n : Niveau.values()) {
            difficulte.then(Commands.literal(n.name().toLowerCase(java.util.Locale.ROOT)).executes(c -> annoncerNiveau(c.getSource().getPlayerOrException(), n)));
        }
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, env) -> dispatcher.register(difficulte));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, env) -> dispatcher.register(
                Commands.literal("guetteur").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("peur").then(Commands.argument("niveau", IntegerArgumentType.integer(0, 100))
                                .executes(c -> {
                                    int niveau = IntegerArgumentType.getInteger(c, "niveau");
                                    Panique.sansRepit(c.getSource().getPlayerOrException());
                                    GestionPeur.definir(c.getSource().getPlayerOrException(), niveau);
                                    c.getSource().sendSuccess(() -> Component.translatable("commands.guetteur.peur", niveau), false);
                                    return niveau;
                                })))
                        .then(evenement)
                        .then(Commands.literal("cinematique").executes(c -> {
                            jouerCinematique(c.getSource().getPlayerOrException(), CinematiquePayload.DEBUT);
                            return 1;
                        }).then(Commands.literal("fin").executes(c -> {
                            jouerFin(c.getSource().getPlayerOrException());
                            return 1;
                        })).then(Commands.literal("geant").executes(c -> Epilogue.rejouer(c.getSource().getPlayerOrException()) ? 1 : 0)))
                        .then(Commands.literal("village").executes(c -> {
                            Renouveau.eveiller(c.getSource().getServer().overworld());
                            return 1;
                        }))
                        .then(Commands.literal("histoire").then(Commands.argument("chapitre", IntegerArgumentType.integer(0, Histoire.VRAI_NOEL))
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
                        .then(Commands.literal("bruit").then(Commands.argument("numero", IntegerArgumentType.integer(0, Sons.MONTAGNE.length - 1))
                                .executes(c -> {
                                    Montagne.jouer(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "numero"));
                                    return 1;
                                })))
                        .then(Commands.literal("jumpscare").then(Commands.argument("numero", IntegerArgumentType.integer(0, Sons.SURSAUTS.length - 1))
                                .executes(c -> {
                                    ServerPlayNetworking.send(c.getSource().getPlayerOrException(), new JumpscarePayload(IntegerArgumentType.getInteger(c, "numero"), false));
                                    return 1;
                                }).then(Commands.literal("bref").executes(c -> {
                                    ServerPlayNetworking.send(c.getSource().getPlayerOrException(), new JumpscarePayload(IntegerArgumentType.getInteger(c, "numero"), true));
                                    return 1;
                                }))))
                        .then(Commands.literal("brume").then(Commands.argument("active", BoolArgumentType.bool())
                                .executes(c -> {
                                    GestionPeur.brumeForcee = BoolArgumentType.getBool(c, "active");
                                    c.getSource().sendSuccess(() -> Component.translatable("commands.guetteur.brume"), false);
                                    return 1;
                                })))
                        .then(meteo)
                        .then(invoquer)));
    }

    private static int changerTemps(CommandSourceStack source, Meteo temps) {
        Meteo.forcee = temps;
        source.sendSuccess(() -> Component.translatable("commands.guetteur.meteo"), false);
        return 1;
    }

    private static int donnerEpee(CommandSourceStack source, Item epee) throws CommandSyntaxException {
        Histoire.donner(source.getPlayerOrException(), new ItemStack(epee));
        source.sendSuccess(() -> Component.translatable("commands.guetteur.epee", epee.getDescription()), false);
        return 1;
    }

    static void jouerFin(ServerPlayer joueur) {
        jouerCinematique(joueur, joueur.getAttachedOrElse(PARDON, true) ? CinematiquePayload.FIN_PARDON : CinematiquePayload.FIN_OMBRE);
    }

    private static int demanderNiveau(ServerPlayer joueur) {
        if (ServerPlayNetworking.canSend(joueur, Niveau.Choix.TYPE)) {
            ServerPlayNetworking.send(joueur, new Niveau.Choix(Niveau.de(joueur.level()).ordinal()));
        }
        return 1;
    }

    private static int annoncerNiveau(ServerPlayer joueur, Niveau niveau) {
        Niveau.choisir(joueur, niveau);
        joueur.sendSystemMessage(Component.translatable("niveau.guetteur.choisi", Component.translatable(niveau.cle())).withStyle(ChatFormatting.GOLD));
        return 1;
    }

    static void jouerCinematique(ServerPlayer joueur, int film) {
        if (!ServerPlayNetworking.canSend(joueur, CinematiquePayload.TYPE)) {
            return;
        }
        joueur.setAttached(CINEMATIQUE, true);
        if (!joueur.server.isSingleplayer()) {
            // En solo le jeu est en pause ; sur un serveur, le joueur ne doit pas mourir devant l'écran.
            joueur.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 70, 4, false, false));
        }
        ServerPlayNetworking.send(joueur, new CinematiquePayload(film));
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
