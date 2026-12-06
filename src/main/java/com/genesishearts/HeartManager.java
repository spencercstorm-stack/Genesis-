package com.genesishearts;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

public final class HeartManager {
	private static final Identifier MODIFIER_ID = GenesisHearts.id("vitality_hearts");
	/** Vanilla base max health is 20 (10 hearts). */
	private static final int VANILLA_HEARTS = 10;

	private HeartManager() {
	}

	public static boolean hasAdvancement(ServerPlayer player, Identifier id) {
		AdvancementHolder holder = player.level().getServer().getAdvancements().get(id);
		return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
	}

	/** Number of Vitality tiers unlocked in order (0-5). */
	public static int unlockedTiers(ServerPlayer player) {
		int tiers = 0;
		for (Vitality v : Vitality.values()) {
			if (!hasAdvancement(player, v.ageId())) {
				break;
			}
			tiers = v.tier;
		}
		return tiers;
	}

	public static int getCracked(Player player) {
		Integer cracked = player.getAttachedOrElse(GenesisHearts.CRACKED, 0);
		return cracked == null ? 0 : cracked;
	}

	public static int getUnfilled(Player player) {
		Integer unfilled = player.getAttachedOrElse(GenesisHearts.UNFILLED, 0);
		return unfilled == null ? 0 : unfilled;
	}

	/** Hearts the player can't heal into: cracked ones plus unlocked ones not filled yet. */
	public static int getMissing(Player player) {
		return getCracked(player) + getUnfilled(player);
	}

	/** A Heart Vessel adds its 5 hearts empty; Heart Crystals fill them. */
	public static void addUnfilled(ServerPlayer player, int hearts) {
		player.setAttached(GenesisHearts.UNFILLED, getUnfilled(player) + hearts);
	}

	public static int totalHearts(ServerPlayer player) {
		return Vitality.maxHeartsFor(unlockedTiers(player));
	}

	/** Re-applies max health from unlocked tiers and keeps the cracked count valid. */
	public static void refresh(ServerPlayer player) {
		grantMissingEarlierTiers(player);
		int total = totalHearts(player);
		int cracked = Math.clamp(getCracked(player), 0, total - Vitality.BASE_HEARTS);
		if (cracked != getCracked(player)) {
			player.setAttached(GenesisHearts.CRACKED, cracked);
		}
		int unfilled = Math.clamp(getUnfilled(player), 0, total - Vitality.BASE_HEARTS - cracked);
		if (unfilled != getUnfilled(player)) {
			player.setAttached(GenesisHearts.UNFILLED, unfilled);
		}

		AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
		if (maxHealth != null) {
			double amount = (total - VANILLA_HEARTS) * 2.0;
			AttributeModifier current = maxHealth.getModifier(MODIFIER_ID);
			if (current == null || current.amount() != amount) {
				maxHealth.removeModifier(MODIFIER_ID);
				maxHealth.addPermanentModifier(new AttributeModifier(MODIFIER_ID, amount, AttributeModifier.Operation.ADD_VALUE));
			}
		}

		float cap = healthCap(player);
		if (player.getHealth() > cap) {
			player.setHealth(cap);
		}
	}

	/**
	 * Burnished was added below Kindled after worlds already existed. A player who has a later tier but is missing an
	 * earlier one (in practice: Kindled without Burnished) is given the earlier ones, so their hearts don't drop.
	 */
	private static void grantMissingEarlierTiers(ServerPlayer player) {
		Vitality[] tiers = Vitality.values();
		int highest = 0;
		for (Vitality v : tiers) {
			if (hasAdvancement(player, v.ageId())) {
				highest = v.tier;
			}
		}
		for (int i = 0; i < highest - 1; i++) {
			if (!hasAdvancement(player, tiers[i].ageId())) {
				AdvancementHolder age = player.level().getServer().getAdvancements().get(tiers[i].ageId());
				if (age != null) {
					player.getAdvancements().award(age, "unlocked");
				}
			}
		}
	}

	/** Highest health the player can heal to: max health minus cracked and unfilled hearts. */
	public static float healthCap(LivingEntity entity) {
		if (!(entity instanceof Player player)) {
			return entity.getMaxHealth();
		}
		return Math.max(1.0F, entity.getMaxHealth() - 2.0F * getMissing(player));
	}

	/** Used by the setHealth mixin. */
	public static float clampHealth(Player player, float health) {
		if (getMissing(player) <= 0) {
			return health;
		}
		return Math.min(health, healthCap(player));
	}

	/** Called after a player respawns from death: crack the highest working Vitality heart. */
	public static void onDeathRespawn(ServerPlayer player) {
		int total = totalHearts(player);
		int cracked = getCracked(player);
		int working = total - cracked - getUnfilled(player);
		if (working > Vitality.BASE_HEARTS) {
			cracked++;
			player.setAttached(GenesisHearts.CRACKED, cracked);
			int tier = Vitality.tierOfHeart(working);
			player.sendSystemMessage(Component.translatable("message.genesis_hearts.heart_cracked",
					working - 1, total, Component.translatable("item.genesis_hearts.crystal_" + Vitality.byTier(tier).name))
				.withStyle(ChatFormatting.RED));
		} else if (total > Vitality.BASE_HEARTS) {
			player.sendSystemMessage(Component.translatable("message.genesis_hearts.all_cracked").withStyle(ChatFormatting.GRAY));
		}
		refresh(player);
		player.setHealth(healthCap(player));
	}

	/** The tier of the next heart a crystal would restore (the lowest missing one), or 0 if none are missing. */
	public static int nextRepairTier(ServerPlayer player) {
		int missing = getMissing(player);
		if (missing <= 0) {
			return 0;
		}
		return Vitality.tierOfHeart(totalHearts(player) - missing + 1);
	}

	/** One crystal: repairs a cracked heart first (they're lower in the bar), otherwise fills an empty one. */
	public static void repairOne(ServerPlayer player) {
		if (getCracked(player) > 0) {
			player.setAttached(GenesisHearts.CRACKED, getCracked(player) - 1);
		} else {
			player.setAttached(GenesisHearts.UNFILLED, Math.max(0, getUnfilled(player) - 1));
		}
		refresh(player);
		player.heal(2.0F);
		int total = totalHearts(player);
		player.sendSystemMessage(Component.translatable("message.genesis_hearts.heart_repaired", total - getMissing(player), total)
			.withStyle(ChatFormatting.GREEN));
	}

	public static Component status(ServerPlayer player) {
		int total = totalHearts(player);
		int cracked = getCracked(player);
		int unfilled = getUnfilled(player);
		return Component.translatable("message.genesis_hearts.status", total - cracked - unfilled, total, cracked, unfilled, unlockedTiers(player));
	}
}
