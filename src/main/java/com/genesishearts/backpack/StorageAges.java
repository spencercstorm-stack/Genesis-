package com.genesishearts.backpack;

import com.genesishearts.GenesisHearts;
import com.genesishearts.HeartManager;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Storage ages unlock on their own, in order:
 * Pouch (hold leather), Satchel (Copper Tools age), Backpack (Iron Tools age), Explorer (Diamond Tools age),
 * Voidpack (hold a netherite ingot).
 */
public final class StorageAges {
	private StorageAges() {
	}

	private static Predicate<ServerPlayer> holding(Item item) {
		return player -> player.getInventory().contains(stack -> stack.is(item));
	}

	private static Predicate<ServerPlayer> genesisAge(String path) {
		Identifier id = Identifier.fromNamespaceAndPath("genesis", path);
		return player -> HeartManager.hasAdvancement(player, id);
	}

	private static Predicate<ServerPlayer> requirement(BackpackTier tier) {
		return switch (tier) {
			case POUCH -> holding(Items.LEATHER);
			case SATCHEL -> genesisAge("age/tools/copper");
			case BACKPACK -> genesisAge("age/tools/iron");
			case EXPLORER -> genesisAge("age/tools/diamond");
			case VOIDPACK -> holding(Items.NETHERITE_INGOT);
		};
	}

	/** Grants any Storage ages the player now qualifies for, and syncs the unlocked count. Runs once a second. */
	public static void refresh(ServerPlayer player) {
		int unlocked = 0;
		for (BackpackTier tier : BackpackTier.values()) {
			if (HeartManager.hasAdvancement(player, tier.ageId())) {
				unlocked = tier.tier;
				continue;
			}
			if (requirement(tier).test(player) && award(player, tier)) {
				unlocked = tier.tier;
				continue;
			}
			break;
		}
		if (Backpacks.unlocked(player) != unlocked) {
			player.setAttached(Backpacks.UNLOCKED, unlocked);
		}
	}

	private static boolean award(ServerPlayer player, BackpackTier tier) {
		AdvancementHolder age = player.level().getServer().getAdvancements().get(tier.ageId());
		if (age == null) {
			return false;
		}
		player.getAdvancements().award(age, "unlocked");
		if (!player.getAdvancements().getOrStartProgress(age).isDone()) {
			return false;
		}
		player.sendSystemMessage(Component.translatable("message.genesis_hearts.storage_unlocked",
				Component.translatable("age.genesis_hearts.storage." + tier.name), tier.slots,
				Component.translatable("item." + GenesisHearts.MOD_ID + ".backpack_" + tier.name))
			.withStyle(ChatFormatting.GOLD));
		return true;
	}
}
