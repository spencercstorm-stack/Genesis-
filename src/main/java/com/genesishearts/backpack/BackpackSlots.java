package com.genesishearts.backpack;

import com.genesishearts.GenesisHearts;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Slot classes for the backpack: the worn slot in the inventory, and the backpack's own item slots. */
public final class BackpackSlots {
	public static final Identifier EMPTY_SLOT_ICON = GenesisHearts.id("container/slot/backpack");

	/** Set by the client: true while the creative inventory is open, which has no room for the slot. */
	public static BooleanSupplier hideWornSlot = () -> false;

	/** Set by the client: true when a panel beside a recipe book can't show (creative, or the recipe book is open). */
	public static BooleanSupplier hideInventoryPanel = () -> false;

	private BackpackSlots() {
	}

	/** A one-slot container backed by the worn-backpack attachment. */
	public static final class WornContainer implements Container {
		private final Player player;

		public WornContainer(Player player) {
			this.player = player;
		}

		@Override
		public int getContainerSize() {
			return 1;
		}

		@Override
		public boolean isEmpty() {
			return Backpacks.worn(player).isEmpty();
		}

		@Override
		public ItemStack getItem(int slot) {
			return Backpacks.worn(player);
		}

		@Override
		public ItemStack removeItem(int slot, int count) {
			ItemStack worn = Backpacks.worn(player);
			if (worn.isEmpty() || count <= 0) {
				return ItemStack.EMPTY;
			}
			Backpacks.setWorn(player, ItemStack.EMPTY);
			return worn;
		}

		@Override
		public ItemStack removeItemNoUpdate(int slot) {
			return removeItem(slot, 1);
		}

		@Override
		public void setItem(int slot, ItemStack stack) {
			Backpacks.setWorn(player, stack);
		}

		@Override
		public int getMaxStackSize() {
			return 1;
		}

		@Override
		public void setChanged() {
		}

		@Override
		public boolean stillValid(Player player) {
			return true;
		}

		@Override
		public void clearContent() {
			Backpacks.setWorn(player, ItemStack.EMPTY);
		}
	}

	/** The backpack slot in the survival inventory. Locked tiers can't go in; a pack with items can't come out. */
	public static final class WornSlot extends Slot {
		private final Player player;

		public WornSlot(Player player, int x, int y) {
			super(new WornContainer(player), 0, x, y);
			this.player = player;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return stack.getItem() instanceof BackpackItem item && Backpacks.canWear(player, item.tier);
		}

		@Override
		public boolean mayPickup(Player player) {
			return Backpacks.isEmpty(getItem());
		}

		@Override
		public int getMaxStackSize() {
			return 1;
		}

		@Override
		public Identifier getNoItemIcon() {
			return EMPTY_SLOT_ICON;
		}

		@Override
		public boolean isActive() {
			return !(player.level().isClientSide() && hideWornSlot.getAsBoolean());
		}
	}

	/** One of the backpack's own item slots. Slots past the worn pack's size are switched off. */
	public static final class ItemSlot extends Slot {
		private final Player player;
		private final boolean besideRecipeBook;

		public ItemSlot(Container container, int slot, int x, int y, Player player, boolean besideRecipeBook) {
			super(container, slot, x, y);
			this.player = player;
			this.besideRecipeBook = besideRecipeBook;
		}

		private boolean inPack() {
			return getContainerSlot() < Backpacks.capacity(player);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return inPack() && Backpacks.allowedInside(stack);
		}

		@Override
		public boolean mayPickup(Player player) {
			return inPack();
		}

		@Override
		public boolean isActive() {
			if (besideRecipeBook && player.level().isClientSide() && hideInventoryPanel.getAsBoolean()) {
				return false;
			}
			return inPack();
		}
	}
}
