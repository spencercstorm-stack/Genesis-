package com.genesishearts.enchanting;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

/**
 * Where enchanted books come from now that they're how you learn enchantments:
 * <ul>
 * <li>every book found anywhere has no level (level I) — books only unlock an enchantment;</li>
 * <li>treasure enchantments only come from their own places (Mending from Ancient Cities, ...);</li>
 * <li>structure chests have an extra chance of a book;</li>
 * <li>the first time a structure chest is opened, its opener gets Arcane Points (each chest pays once);</li>
 * <li>villagers no longer sell enchanted books (librarians) or lapis (clerics).</li>
 * </ul>
 */
public final class EnchantLoot {
	/** Treasure enchantment -> loot tables (path prefixes) it may come from. Curses and others: anywhere. */
	private static final Map<String, List<String>> TREASURE_FROM = Map.of(
		"mending", List.of("chests/ancient_city"),
		"swift_sneak", List.of("chests/ancient_city"),
		"soul_speed", List.of("chests/bastion", "gameplay/piglin_bartering"),
		"frost_walker", List.of("chests/underwater_ruin", "chests/shipwreck"),
		"wind_burst", List.of("chests/trial_chambers"));

	/** Chests that get an extra 35% chance of an enchanted book. */
	private static final Set<String> MORE_BOOKS = Set.of(
		"chests/simple_dungeon", "chests/abandoned_mineshaft", "chests/stronghold_library", "chests/stronghold_corridor",
		"chests/desert_pyramid", "chests/jungle_temple", "chests/woodland_mansion", "chests/ancient_city",
		"chests/shipwreck_treasure", "chests/buried_treasure", "chests/bastion_treasure", "chests/end_city_treasure",
		"chests/pillager_outpost", "chests/underwater_ruin_big", "chests/igloo_chest");

	private static final List<String> BIG = List.of("chests/stronghold_library", "chests/ancient_city", "chests/woodland_mansion",
		"chests/end_city_treasure", "chests/bastion_treasure");
	private static final List<String> MEDIUM = List.of("chests/stronghold", "chests/desert_pyramid", "chests/jungle_temple",
		"chests/shipwreck_treasure", "chests/buried_treasure", "chests/pillager_outpost", "chests/underwater_ruin_big",
		"chests/bastion", "chests/nether_bridge", "chests/trial_chambers");

	private EnchantLoot() {
	}

	public static void init() {
		LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
			if (source.isBuiltin() && MORE_BOOKS.contains(key.identifier().getPath()) && key.identifier().getNamespace().equals("minecraft")) {
				tableBuilder.withPool(LootPool.lootPool()
					.when(LootItemRandomChanceCondition.randomChance(0.35F))
					.add(LootItem.lootTableItem(Items.BOOK)
						.apply(EnchantRandomlyFunction.randomApplicableEnchantment(registries.lookupOrThrow(Registries.ENCHANTMENT)))));
			}
		});
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			String path = table.unwrapKey().map(k -> k.identifier().getPath()).orElse("");
			HolderSet.Named<Enchantment> plain = context.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
				.getOrThrow(EnchantmentTags.NON_TREASURE);
			for (int i = 0; i < drops.size(); i++) {
				ItemStack stack = drops.get(i);
				if (stack.is(Items.ENCHANTED_BOOK)) {
					drops.set(i, normaliseBook(stack, path, plain, context.getRandom()));
				}
			}
		});
	}

	/** Level I only, and treasure enchantments swapped for a normal one outside their own places. */
	private static ItemStack normaliseBook(ItemStack book, String tablePath, HolderSet.Named<Enchantment> plain, RandomSource random) {
		ItemEnchantments stored = book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
		ItemEnchantments.Mutable out = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		for (Holder<Enchantment> enchantment : stored.keySet()) {
			Holder<Enchantment> chosen = enchantment;
			if (!allowedHere(enchantment, tablePath) && plain.size() > 0) {
				chosen = plain.get(random.nextInt(plain.size()));
			}
			out.set(chosen, 1);
		}
		ItemStack copy = book.copy();
		copy.set(DataComponents.STORED_ENCHANTMENTS, out.toImmutable());
		return copy;
	}

	private static boolean allowedHere(Holder<Enchantment> enchantment, String tablePath) {
		if (!Codex.isTreasure(enchantment) || Codex.isCurse(enchantment)) {
			return true;
		}
		String name = enchantment.unwrapKey().map(k -> k.identifier().getPath()).orElse("");
		List<String> from = TREASURE_FROM.get(name);
		return from == null || from.stream().anyMatch(tablePath::startsWith);
	}

	/** Called when a player is the first to open a structure chest (vanilla's "generate loot" trigger). */
	public static void onLootGenerated(ServerPlayer player, ResourceKey<LootTable> table) {
		String path = table.identifier().getPath();
		if (!path.startsWith("chests/") || path.contains("spawn_bonus_chest")) {
			return;
		}
		int points = BIG.stream().anyMatch(path::startsWith) ? 20 : MEDIUM.stream().anyMatch(path::startsWith) ? 10 : 5;
		Codex.addPoints(player, points);
		player.sendSystemMessage(Component.translatable("enchanter.genesis_hearts.explored", points), true);
	}

	/** Librarians stop selling enchanted books and clerics stop selling lapis; those trades become other things. */
	public static void fixOffers(MerchantOffers offers, RandomSource random) {
		for (int i = 0; i < offers.size(); i++) {
			MerchantOffer offer = offers.get(i);
			ItemStack result = offer.getResult();
			if (result.is(Items.ENCHANTED_BOOK)) {
				ItemLike[] options = {Items.BOOKSHELF, Items.LANTERN, Items.NAME_TAG, Items.CLOCK, Items.COMPASS};
				int[] prices = {6, 1, 15, 5, 5};
				int pick = random.nextInt(options.length);
				offers.set(i, new MerchantOffer(new ItemCost(Items.EMERALD, prices[pick]), new ItemStack(options[pick]),
					offer.getMaxUses(), offer.getXp(), offer.getPriceMultiplier()));
			} else if (result.is(Items.LAPIS_LAZULI)) {
				offers.set(i, new MerchantOffer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.GLOWSTONE_DUST, 4),
					offer.getMaxUses(), offer.getXp(), offer.getPriceMultiplier()));
			}
		}
	}
}
