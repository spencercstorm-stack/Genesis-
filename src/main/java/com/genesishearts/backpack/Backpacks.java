package com.genesishearts.backpack;

import com.genesishearts.GenesisHearts;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/** The worn backpack and the player's unlocked Storage ages. Both live on the player and sync to its client. */
public final class Backpacks {
	/** The backpack in the backpack slot. Its items are in its CONTAINER component. */
	public static final AttachmentType<ItemStack> WORN = AttachmentRegistry.create(GenesisHearts.id("worn_backpack"), builder -> builder
		.initializer(() -> ItemStack.EMPTY)
		.persistent(ItemStack.OPTIONAL_CODEC)
		.copyOnDeath()
		.syncWith(ItemStack.OPTIONAL_STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** How many Storage ages are unlocked, in order (0-5). Lets the client know what may be worn. */
	public static final AttachmentType<Integer> UNLOCKED = AttachmentRegistry.create(GenesisHearts.id("storage_tier"), builder -> builder
		.initializer(() -> 0)
		.persistent(Codec.INT)
		.copyOnDeath()
		.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	private Backpacks() {
	}

	public static void init() {
		// Loads the class so the attachments are registered during mod init.
	}

	public static ItemStack worn(Player player) {
		ItemStack stack = player.getAttachedOrElse(WORN, ItemStack.EMPTY);
		return stack == null ? ItemStack.EMPTY : stack;
	}

	public static void setWorn(Player player, ItemStack stack) {
		player.setAttached(WORN, stack.isEmpty() ? ItemStack.EMPTY : stack);
	}

	/** Tier of the worn backpack, or null when none is worn. */
	public static BackpackTier wornTier(Player player) {
		return worn(player).getItem() instanceof BackpackItem item ? item.tier : null;
	}

	/** Slots in the worn backpack (0 if none). */
	public static int capacity(Player player) {
		BackpackTier tier = wornTier(player);
		return tier == null ? 0 : tier.slots;
	}

	public static int unlocked(Player player) {
		Integer value = player.getAttachedOrElse(UNLOCKED, 0);
		return value == null ? 0 : value;
	}

	public static boolean canWear(Player player, BackpackTier tier) {
		return unlocked(player) >= tier.tier;
	}

	public static boolean isEmpty(ItemStack backpack) {
		ItemContainerContents contents = backpack.get(DataComponents.CONTAINER);
		return contents == null || contents.nonEmptyItemCopyStream().findAny().isEmpty();
	}

	/** Items that may go inside a backpack: no backpacks or shulker boxes. */
	public static boolean allowedInside(ItemStack stack) {
		return !(stack.getItem() instanceof BackpackItem) && stack.getItem().canFitInsideContainerItems();
	}
}
