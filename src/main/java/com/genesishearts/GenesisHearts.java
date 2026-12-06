package com.genesishearts;

import com.genesishearts.backpack.BackpackItem;
import com.genesishearts.backpack.BackpackNetwork;
import com.genesishearts.backpack.BackpackTier;
import com.genesishearts.backpack.Backpacks;
import com.genesishearts.backpack.StorageAges;
import com.genesishearts.campfire.CampfireContainer;
import com.genesishearts.campfire.CampfireMenu;
import com.genesishearts.item.CrystalItem;
import com.genesishearts.item.VesselItem;
import com.mojang.serialization.Codec;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.level.storage.loot.predicates.InvertedLootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.predicates.LootPredicates;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GenesisHearts implements ModInitializer {
	public static final String MOD_ID = "genesis_hearts";
	public static final Logger LOGGER = LoggerFactory.getLogger("Genesis Hearts+");

	/** Number of cracked hearts. Saved with the player, kept through death, synced to that player's client. */
	public static final AttachmentType<Integer> CRACKED = AttachmentRegistry.create(id("cracked_hearts"), builder -> builder
		.initializer(() -> 0)
		.persistent(Codec.INT)
		.copyOnDeath()
		.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/**
	 * Number of unlocked hearts not filled yet. A Heart Vessel unlocks 5 empty hearts; each Heart Crystal fills one.
	 * They sit above the cracked hearts in the health bar: [working][cracked][unfilled].
	 */
	public static final AttachmentType<Integer> UNFILLED = AttachmentRegistry.create(id("unfilled_hearts"), builder -> builder
		.initializer(() -> 0)
		.persistent(Codec.INT)
		.copyOnDeath()
		.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/**
	 * Game time a Heart Crystal ritual started, while one runs (see CrystalItem). Not saved: logging out or dying
	 * cancels it. Synced to that player's client, which animates the crystal from it.
	 */
	public static final AttachmentType<Long> CRYSTAL_RITUAL = AttachmentRegistry.create(id("crystal_ritual"), builder -> builder
		.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));

	// Special drops
	public static final Item COPPER_SPARK = register("copper_spark", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item VITAL_SHARD = register("vital_shard", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item HEART_GEM = register("heart_gem", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item BLAZING_HEART = register("blazing_heart", Item::new, new Item.Properties().rarity(Rarity.RARE).fireResistant());
	public static final Item WARDEN_SOUL = register("warden_soul", Item::new, new Item.Properties().rarity(Rarity.EPIC));

	// Heart Vessels (unlock a Vitality age)
	public static final Item VESSEL_BURNISHED = vessel(Vitality.BURNISHED, Rarity.UNCOMMON);
	public static final Item VESSEL_KINDLED = vessel(Vitality.KINDLED, Rarity.UNCOMMON);
	public static final Item VESSEL_GEMMED = vessel(Vitality.GEMMED, Rarity.RARE);
	public static final Item VESSEL_BLAZING = vessel(Vitality.BLAZING, Rarity.RARE);
	public static final Item VESSEL_ECHOING = vessel(Vitality.ECHOING, Rarity.EPIC);

	// Heart Crystal sounds: amethyst chimes while it is used, a shimmer when the heart fills
	public static final SoundEvent CRYSTAL_CHIME = sound("item.heart_crystal.chime");
	public static final SoundEvent CRYSTAL_FILL = sound("item.heart_crystal.fill");

	// Heart Crystals (repair one cracked heart of their tier)
	public static final Item CRYSTAL_BURNISHED = crystal(Vitality.BURNISHED, Rarity.UNCOMMON);
	public static final Item CRYSTAL_KINDLED = crystal(Vitality.KINDLED, Rarity.UNCOMMON);
	public static final Item CRYSTAL_GEMMED = crystal(Vitality.GEMMED, Rarity.RARE);
	public static final Item CRYSTAL_BLAZING = crystal(Vitality.BLAZING, Rarity.RARE);
	public static final Item CRYSTAL_ECHOING = crystal(Vitality.ECHOING, Rarity.EPIC);

	/** Sneak + use on a campfire opens this: its four slots, one item each. */
	public static final MenuType<CampfireMenu> CAMPFIRE_MENU = Registry.register(BuiltInRegistries.MENU, id("campfire"),
		new MenuType<>(CampfireMenu::new, FeatureFlags.VANILLA_SET));

	/** The reworked enchanting table (Codex and Arcane Points). */
	public static final MenuType<com.genesishearts.enchanting.EnchanterMenu> ENCHANTER_MENU = Registry.register(BuiltInRegistries.MENU, id("enchanter"),
		new MenuType<>(com.genesishearts.enchanting.EnchanterMenu::new, FeatureFlags.VANILLA_SET));

	// Backpacks, one per Storage age
	public static final Map<BackpackTier, Item> BACKPACKS = new EnumMap<>(BackpackTier.class);

	static {
		for (BackpackTier tier : BackpackTier.values()) {
			Item.Properties properties = new Item.Properties().stacksTo(1).rarity(tier == BackpackTier.VOIDPACK ? Rarity.EPIC
				: tier == BackpackTier.EXPLORER ? Rarity.RARE : tier == BackpackTier.POUCH ? Rarity.COMMON : Rarity.UNCOMMON);
			if (tier == BackpackTier.VOIDPACK) {
				properties.fireResistant();
			}
			BACKPACKS.put(tier, register("backpack_" + tier.name, p -> new BackpackItem(tier, p), properties));
		}
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	private static Item vessel(Vitality v, Rarity rarity) {
		return register("vessel_" + v.name, p -> new VesselItem(v, p),
			// drunk like a potion: drinking sound and pose, no eating crumbs
			// not food (food burps when you finish): a plain consumable can always be used, even on a full hunger bar
			new Item.Properties().stacksTo(16).rarity(rarity).component(DataComponents.CONSUMABLE, Consumables.defaultDrink().consumeSeconds(2.0F).build()));
	}

	private static Item crystal(Vitality v, Rarity rarity) {
		// not eaten or held: one click starts CrystalItem's ritual
		return register("crystal_" + v.name, p -> new CrystalItem(v, p), new Item.Properties().stacksTo(16).rarity(rarity));
	}

	private static SoundEvent sound(String name) {
		Identifier id = id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	public void onInitialize() {
		ServerPlayerEvents.JOIN.register(HeartManager::refresh);
		// Every recipe is in the recipe book from the start: no discovering them. Only adds ones the player doesn't
		// know yet, so after the first join (or a datapack adding recipes) there's nothing to send.
		ServerPlayerEvents.JOIN.register(player -> player.getRecipeBook()
			.addRecipes(player.level().getServer().getRecipeManager().getLearnableRecipes(), player));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (alive) {
				HeartManager.refresh(newPlayer); // e.g. returning from the End
			} else {
				HeartManager.onDeathRespawn(newPlayer);
			}
		});

		// Re-check once a second so age grants (including /age commands) apply right away.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				CrystalItem.tickRitual(player);
			}
			if (server.getTickCount() % 20 == 0) {
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					HeartManager.refresh(player);
					com.genesishearts.agelock.ToolAges.refresh(player);
					StorageAges.refresh(player);
					com.genesishearts.agelock.AgeLocks.refresh(player);
				}
			}
		});

		registerLoot();
		registerCampfireMenu();
		registerEnchanter();
		Backpacks.init();
		BackpackNetwork.register();
		com.genesishearts.agelock.ToolAges.init();

		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
			Commands.literal("hearts").executes(ctx -> {
				ServerPlayer player = ctx.getSource().getPlayerOrException();
				ctx.getSource().sendSuccess(() -> HeartManager.status(player), false);
				return 1;
			})));

		LOGGER.info("Genesis Hearts+ loaded");
	}

	/** Sneak + use on a campfire (any hand contents) opens the campfire menu. Normal use still places food. */
	private static void registerCampfireMenu() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!player.isSecondaryUseActive() || player.isSpectator()
				|| !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof CampfireBlock)
				|| !(level.getBlockEntity(hit.getBlockPos()) instanceof CampfireBlockEntity campfire)) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide()) {
				CampfireContainer container = new CampfireContainer(campfire);
				player.openMenu(new SimpleMenuProvider(
					(id, inventory, p) -> new CampfireMenu(id, inventory, container, container.data),
					Component.translatable("container.genesis_hearts.campfire")));
			}
			return InteractionResult.SUCCESS;
		});
	}

	/** Using an enchanting table opens the Codex screen instead of vanilla's random enchanting. */
	private static void registerEnchanter() {
		com.genesishearts.enchanting.Codex.init();
		com.genesishearts.enchanting.EnchanterNetwork.register();
		com.genesishearts.enchanting.EnchantLoot.init();
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (player.isSpectator() || !level.getBlockState(hit.getBlockPos()).is(net.minecraft.world.level.block.Blocks.ENCHANTING_TABLE)
				|| player.isSecondaryUseActive() && !player.getItemInHand(hand).isEmpty()) {
				return InteractionResult.PASS; // sneaking with an item: place blocks against it as usual
			}
			if (!level.isClientSide()) {
				net.minecraft.core.BlockPos pos = hit.getBlockPos();
				player.openMenu(new SimpleMenuProvider(
					(id, inventory, p) -> new com.genesishearts.enchanting.EnchanterMenu(id, inventory,
						net.minecraft.world.inventory.ContainerLevelAccess.create(level, pos)),
					Component.translatable("container.genesis_hearts.enchanter")));
			}
			return InteractionResult.SUCCESS;
		});
	}

	private static void registerLoot() {
		LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
			String table = key.identifier().toString();
			switch (table) {
				case "minecraft:blocks/copper_ore", "minecraft:blocks/deepslate_copper_ore" ->
					tableBuilder.withPool(orePool(COPPER_SPARK, 0.04F, registries));
				case "minecraft:blocks/iron_ore", "minecraft:blocks/deepslate_iron_ore" ->
					tableBuilder.withPool(orePool(VITAL_SHARD, 0.04F, registries));
				case "minecraft:blocks/diamond_ore", "minecraft:blocks/deepslate_diamond_ore" ->
					tableBuilder.withPool(orePool(HEART_GEM, 0.08F, registries));
				case "minecraft:entities/blaze" ->
					tableBuilder.withPool(LootPool.lootPool()
						.add(LootItem.lootTableItem(BLAZING_HEART))
						.when(LootItemKilledByPlayerCondition.killedByPlayer())
						.when(LootItemRandomChanceCondition.randomChance(0.05F)));
				case "minecraft:entities/warden" ->
					tableBuilder.withPool(LootPool.lootPool()
						.add(LootItem.lootTableItem(WARDEN_SOUL)
							.apply(SetItemCountFunction.setCount(ContextIntProviders.between(5, 8))))
						.when(LootItemKilledByPlayerCondition.killedByPlayer()));
				default -> {
				}
			}
		});
	}

	/** A chance drop that doesn't roll when mined with Silk Touch (so ores can't be re-placed and farmed). */
	private static LootPool.Builder orePool(Item item, float chance, net.minecraft.core.HolderLookup.Provider registries) {
		Holder<LootItemCondition> silkTouch = registries.lookupOrThrow(Registries.PREDICATE).getOrThrow(LootPredicates.TOOL_CAN_SILK_TOUCH);
		return LootPool.lootPool()
			.add(LootItem.lootTableItem(item))
			.when(InvertedLootItemCondition.invert(silkTouch))
			.when(LootItemRandomChanceCondition.randomChance(chance));
	}
}
