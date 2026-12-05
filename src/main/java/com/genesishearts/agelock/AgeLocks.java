package com.genesishearts.agelock;

import dev.mariany.genesisframework.GenesisFramework;
import dev.mariany.genesisframework.age.AgeEntry;
import dev.mariany.genesisframework.age.AgeLockNotifier;
import dev.mariany.genesisframework.age.ServerAgeManager;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

/**
 * Tools, weapons and armor that belong to an age the player hasn't reached can't be used, even if they were found or
 * given. Genesis only stops crafting them; this covers everything else:
 * <ul>
 *   <li>a locked tool mines like a bare hand (and can't harvest what needs that tool),</li>
 *   <li>a locked weapon can't attack, and locked items can't be right-clicked (tilling, stripping, spear charge, ...),</li>
 *   <li>locked armor can't be put on, and is taken off if it's already worn.</li>
 * </ul>
 * Which item belongs to which age comes from Genesis itself (each age's "items" list), so data packs that change those
 * lists are followed automatically. Creative players are never locked.
 */
public final class AgeLocks {
	/** Client side check, set by the client entrypoint (Genesis syncs the locked items to each player). */
	public static Predicate<ItemStack> clientUnlocked = stack -> true;

	private static final int NOTIFY_COOLDOWN_TICKS = 40;
	private static final Map<UUID, Long> LAST_NOTIFIED = new WeakHashMap<>();

	private AgeLocks() {
	}

	/** True if this is gear (a tool, weapon or piece of armor) from an age the player hasn't reached. */
	public static boolean isLocked(Player player, ItemStack stack) {
		if (stack.isEmpty() || player.isCreative() || player.isSpectator() || !isGear(stack)) {
			return false;
		}
		if (player instanceof ServerPlayer serverPlayer) {
			ServerAgeManager ages = GenesisFramework.getServerAgeManager();
			return ages != null && !ages.isUnlocked(serverPlayer, stack);
		}
		return !clientUnlocked.test(stack);
	}

	public static boolean isGear(ItemStack stack) {
		if (stack.has(DataComponents.TOOL) || stack.has(DataComponents.WEAPON)) {
			return true;
		}
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		return equippable != null && equippable.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
	}

	/**
	 * Shows Genesis's usual "Age Required For ..." message for this item. Rate limited, since some callers (mining) run
	 * every tick. Server only; does nothing on the client.
	 */
	public static void notifyLocked(Player player, ItemStack stack) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		long now = serverPlayer.level().getGameTime();
		Long last = LAST_NOTIFIED.get(serverPlayer.getUUID());
		if (last != null && now - last < NOTIFY_COOLDOWN_TICKS && now >= last) {
			return;
		}
		LAST_NOTIFIED.put(serverPlayer.getUUID(), now);
		ServerAgeManager ages = GenesisFramework.getServerAgeManager();
		if (ages == null) {
			return;
		}
		for (AgeEntry age : ages.getRequiredAges(stack)) {
			if (!age.isDone(serverPlayer)) {
				AgeLockNotifier.notifyAgeLockedClick(stack.getItem(), age, serverPlayer);
				return;
			}
		}
	}

	/** Once a second: take off any locked armor (it goes back into the inventory, or drops if that's full). */
	public static void refresh(ServerPlayer player) {
		if (player.isCreative() || player.isSpectator()) {
			return;
		}
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) {
				continue;
			}
			ItemStack worn = player.getItemBySlot(slot);
			if (!isLocked(player, worn)) {
				continue;
			}
			player.setItemSlot(slot, ItemStack.EMPTY);
			if (!player.getInventory().add(worn)) {
				ItemEntity drop = player.createItemStackToDrop(worn, false, true);
				if (drop != null) {
					player.level().addFreshEntity(drop);
				}
			}
			notifyLocked(player, worn);
		}
	}
}
