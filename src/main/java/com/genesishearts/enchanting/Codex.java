package com.genesishearts.enchanting;

import com.genesishearts.GenesisHearts;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;

/**
 * The enchanting rework's player data: the Codex (every enchantment you've learned, and up to which level) and your
 * Arcane Points. Books unlock an enchantment at level I; points buy the higher levels. Enchanting itself is free.
 */
public final class Codex {
	/** Enchantment id -> highest level learned. Saved, kept through death, synced to the player's own client. */
	public static final AttachmentType<Map<String, Integer>> LEARNED = AttachmentRegistry.create(GenesisHearts.id("codex"), builder -> builder
		.initializer(Map::of)
		.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT))
		.copyOnDeath()
		.syncWith(ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), AttachmentSyncPredicate.targetOnly()));

	public static final AttachmentType<Integer> POINTS = AttachmentRegistry.create(GenesisHearts.id("arcane_points"), builder -> builder
		.initializer(() -> 0)
		.persistent(Codec.INT)
		.copyOnDeath()
		.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/** How many times you've researched with a plain book; each research costs more. */
	public static final AttachmentType<Integer> RESEARCHED = AttachmentRegistry.create(GenesisHearts.id("research_count"), builder -> builder
		.initializer(() -> 0)
		.persistent(Codec.INT)
		.copyOnDeath()
		.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/** Whether the free first enchantment (the Novice gift) has been picked. */
	public static final AttachmentType<Boolean> GIFT_TAKEN = AttachmentRegistry.create(GenesisHearts.id("novice_gift"), builder -> builder
		.initializer(() -> false)
		.persistent(Codec.BOOL)
		.copyOnDeath()
		.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	/** A book whose enchantment you already know turns into this many points. */
	public static final int DUPLICATE_BOOK_POINTS = 35;

	/** Library tiers: bookshelves needed for levels I..V. */
	public static final int[] SHELF_TIERS = {0, 15, 30, 50, 70};
	/** Shelves count within this many blocks of the table (horizontally), from 1 below to 4 above. */
	public static final int LIBRARY_RADIUS = 7, LIBRARY_BELOW = 1, LIBRARY_ABOVE = 4;

	/** The enchantments research can give. Everything else only comes from books found while exploring. */
	public static final List<String> BASICS = List.of("minecraft:efficiency", "minecraft:unbreaking", "minecraft:sharpness",
		"minecraft:smite", "minecraft:bane_of_arthropods", "minecraft:protection", "minecraft:fire_protection",
		"minecraft:blast_protection", "minecraft:projectile_protection", "minecraft:feather_falling", "minecraft:knockback",
		"minecraft:power", "minecraft:punch", "minecraft:lure", "minecraft:luck_of_the_sea");
	/** The Novice gift choices. */
	public static final List<String> GIFTS = List.of("minecraft:efficiency", "minecraft:unbreaking", "minecraft:protection",
		"minecraft:sharpness", "minecraft:power");
	public static final int RESEARCH_BASE = 25, RESEARCH_STEP = 15, RESEARCH_MAX = 100;
	/** Cost of the last four levels; an enchantment's final level always costs the last (biggest) price. */
	private static final int[] PRICES = {15, 35, 70, 120};

	private Codex() {
	}

	public static void init() {
		// loads the attachment types
	}

	public static String id(Holder<Enchantment> enchantment) {
		return enchantment.unwrapKey().map(k -> k.identifier().toString()).orElse("");
	}

	public static Optional<Holder.Reference<Enchantment>> byId(Level level, String id) {
		Identifier identifier = Identifier.tryParse(id);
		if (identifier == null) {
			return Optional.empty();
		}
		return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(ResourceKey.create(Registries.ENCHANTMENT, identifier));
	}

	public static Map<String, Integer> learned(Player player) {
		return player.getAttachedOrElse(LEARNED, Map.of());
	}

	public static int learned(Player player, Holder<Enchantment> enchantment) {
		return learned(player).getOrDefault(id(enchantment), 0);
	}

	public static void setLearned(Player player, Holder<Enchantment> enchantment, int level) {
		Map<String, Integer> map = new HashMap<>(learned(player));
		map.put(id(enchantment), level);
		player.setAttached(LEARNED, Map.copyOf(map));
	}

	public static int points(Player player) {
		return player.getAttachedOrElse(POINTS, 0);
	}

	public static void addPoints(Player player, int amount) {
		player.setAttached(POINTS, Math.max(0, points(player) + amount));
	}

	public static int researched(Player player) {
		return player.getAttachedOrElse(RESEARCHED, 0);
	}

	/** Points for the next research: 25, 40, 55, 70, 85, then 100 from then on. */
	public static int researchCost(Player player) {
		return Math.min(RESEARCH_MAX, RESEARCH_BASE + RESEARCH_STEP * researched(player));
	}

	public static boolean giftTaken(Player player) {
		return player.getAttachedOrElse(GIFT_TAKEN, false);
	}

	/** Highest level the library allows (1..5). */
	public static int maxLevelFor(int shelves) {
		int level = 1;
		for (int i = 0; i < SHELF_TIERS.length; i++) {
			if (shelves >= SHELF_TIERS[i]) {
				level = i + 1;
			}
		}
		return level;
	}

	/** Shelves needed for the next library level, or -1 at the top. */
	public static int nextTier(int shelves) {
		for (int need : SHELF_TIERS) {
			if (shelves < need) {
				return need;
			}
		}
		return -1;
	}

	/** Points to learn {@code level} (2 or more) of an enchantment whose top level is {@code maxLevel}. */
	public static int cost(int maxLevel, int level) {
		int index = PRICES.length - 1 - (maxLevel - level);
		return PRICES[Math.max(0, Math.min(PRICES.length - 1, index))];
	}

	/** Points for one item put in the turn-in slot, or 0 if it can't be turned in. */
	public static int turnInValue(ItemStack stack) {
		if (stack.is(Items.LAPIS_LAZULI)) {
			return 1;
		}
		if (stack.is(Items.AMETHYST_SHARD)) {
			return 2;
		}
		return 0;
	}

	public static boolean isTreasure(Holder<Enchantment> enchantment) {
		return enchantment.is(EnchantmentTags.TREASURE);
	}

	public static boolean isCurse(Holder<Enchantment> enchantment) {
		return enchantment.is(EnchantmentTags.CURSE);
	}

	/** Which heading an enchantment is listed under, from the item tag it supports. */
	public static String section(Holder<Enchantment> enchantment) {
		HolderSet<Item> items = enchantment.value().getSupportedItems();
		String tag = items.unwrapKey().map(k -> k.location().getPath()).orElse("");
		if (tag.contains("durability") || tag.contains("vanishing") || tag.contains("equippable")) {
			return "general";
		}
		if (tag.contains("mining")) {
			return "tool";
		}
		if (tag.contains("armor")) {
			return "armor";
		}
		if (tag.contains("crossbow")) {
			return "crossbow";
		}
		if (tag.contains("bow")) {
			return "bow";
		}
		if (tag.contains("trident")) {
			return "trident";
		}
		if (tag.contains("fishing")) {
			return "fishing";
		}
		if (tag.contains("mace")) {
			return "mace";
		}
		if (tag.contains("weapon") || tag.contains("sword") || tag.contains("fire_aspect") || tag.contains("melee")) {
			return "weapon";
		}
		return "other";
	}
}
