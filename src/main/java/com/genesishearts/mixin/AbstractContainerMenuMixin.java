package com.genesishearts.mixin;

import com.genesishearts.backpack.BackpackContents;
import com.genesishearts.backpack.BackpackItem;
import com.genesishearts.backpack.BackpackMenuHolder;
import com.genesishearts.backpack.BackpackPanel;
import com.genesishearts.backpack.BackpackSlots;
import com.genesishearts.backpack.BackpackTier;
import com.genesishearts.backpack.Backpacks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractMountInventoryMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Backpack slots in the survival inventory and storage menus, and shift-click rules for them:
 * <ul>
 * <li>storage menus, shift-click in a backpack slot: into the container, then the player inventory;</li>
 * <li>storage menus, any other shift-click: vanilla rules, with the backpack slots hidden so nothing lands in them;</li>
 * <li>survival inventory: vanilla rules (backpack slots move items into the inventory, or equip armour);</li>
 * <li>shift-click a backpack in the survival inventory: puts it on, if the backpack slot is free.</li>
 * </ul>
 */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuMixin implements BackpackMenuHolder {
	@Shadow
	@Final
	public NonNullList<Slot> slots;

	@Unique
	private int genesisHearts$start = -1;
	@Unique
	private int genesisHearts$windowWidth = BackpackPanel.WINDOW_WIDTH;
	@Unique
	private int genesisHearts$windowHeight = 166;
	/** Set when the menu adds the player's inventory; the backpack slots are added once the menu is finished. */
	@Unique
	private Inventory genesisHearts$pendingInventory;
	@Unique
	private int genesisHearts$pendingFrom;
	@Unique
	private int genesisHearts$inventoryFrom;
	@Unique
	private boolean genesisHearts$hasContainer;
	@Unique
	private boolean genesisHearts$besideRecipeBook;
	@Unique
	private Player genesisHearts$player;

	@Shadow
	protected abstract Slot addSlot(Slot slot);

	@Shadow
	protected abstract boolean moveItemStackTo(ItemStack stack, int startSlot, int endSlot, boolean backwards);

	@Override
	public int genesisHearts$backpackStart() {
		return genesisHearts$start;
	}

	@Override
	public int genesisHearts$backpackCapacity() {
		return genesisHearts$player == null ? 0 : Backpacks.capacity(genesisHearts$player);
	}

	@Override
	public int genesisHearts$windowWidth() {
		return genesisHearts$windowWidth;
	}

	@Override
	public int genesisHearts$windowHeight() {
		return genesisHearts$windowHeight;
	}

	@Override
	public void genesisHearts$setWindowSize(int width, int height) {
		genesisHearts$windowWidth = width;
		genesisHearts$windowHeight = height;
	}

	@Inject(method = "addStandardInventorySlots", at = @At("TAIL"))
	private void genesisHearts$rememberInventory(Container container, int left, int top, CallbackInfo ci) {
		if (container instanceof Inventory inventory && genesisHearts$start < 0) {
			genesisHearts$pendingInventory = inventory;
			genesisHearts$pendingFrom = slots.size() - 36;
		}
	}

	@Override
	public void genesisHearts$attachPending() {
		if (genesisHearts$pendingInventory == null || genesisHearts$start >= 0) {
			return;
		}
		Object self = this;
		boolean storage = self instanceof ChestMenu || self instanceof ShulkerBoxMenu || self instanceof HopperMenu
			|| self instanceof DispenserMenu || self instanceof AbstractMountInventoryMenu;
		genesisHearts$attachBackpack(genesisHearts$pendingInventory, genesisHearts$pendingFrom, storage, self instanceof RecipeBookMenu);
	}

	@Override
	public boolean genesisHearts$hasContainer() {
		return genesisHearts$hasContainer;
	}

	@Override
	public boolean genesisHearts$besideRecipeBook() {
		return genesisHearts$besideRecipeBook;
	}

	@Override
	public void genesisHearts$attachBackpack(Inventory inventory, int inventoryFrom, boolean hasContainer, boolean besideRecipeBook) {
		Player player = inventory.player;
		// The server reads and writes the real backpack; the client just mirrors what the server sends.
		Container container = player.level().isClientSide() ? new SimpleContainer(BackpackTier.MAX_SLOTS) : new BackpackContents(player);
		genesisHearts$pendingInventory = null;
		genesisHearts$start = slots.size();
		genesisHearts$inventoryFrom = inventoryFrom;
		genesisHearts$hasContainer = hasContainer;
		genesisHearts$besideRecipeBook = besideRecipeBook;
		genesisHearts$player = player;
		for (int i = 0; i < BackpackTier.MAX_SLOTS; i++) {
			addSlot(new BackpackSlots.ItemSlot(container, i, 0, 0, player, besideRecipeBook));
		}
		genesisHearts$layoutBackpack();
	}

	@Override
	public void genesisHearts$layoutBackpack() {
		if (genesisHearts$start < 0) {
			return;
		}
		int capacity = genesisHearts$backpackCapacity();
		for (int i = 0; i < BackpackTier.MAX_SLOTS; i++) {
			int[] pos = BackpackPanel.slotPosition(i, capacity, genesisHearts$windowWidth, genesisHearts$windowHeight);
			SlotAccessor slot = (SlotAccessor) slots.get(genesisHearts$start + i);
			slot.genesisHearts$setX(pos[0]);
			slot.genesisHearts$setY(pos[1]);
		}
	}

	/** The 36 player inventory slots; in storage menus the container's own slots are everything before them. */
	@Unique
	private int genesisHearts$inventoryFrom() {
		return genesisHearts$inventoryFrom;
	}

	@Unique
	private int genesisHearts$inventoryTo() {
		return genesisHearts$inventoryFrom + 36;
	}

	@Override
	public void genesisHearts$unpack(boolean intoContainer) {
		if (genesisHearts$start < 0 || (intoContainer && !genesisHearts$hasContainer)) {
			return;
		}
		int from = intoContainer ? 0 : genesisHearts$inventoryFrom();
		int to = intoContainer ? genesisHearts$inventoryFrom() : genesisHearts$inventoryTo();
		int capacity = genesisHearts$backpackCapacity();
		for (int i = 0; i < capacity; i++) {
			Slot slot = slots.get(genesisHearts$start + i);
			ItemStack stack = slot.getItem();
			if (stack.isEmpty()) {
				continue;
			}
			moveItemStackTo(stack, from, to, false);
			if (stack.isEmpty()) {
				slot.setByPlayer(ItemStack.EMPTY);
			} else {
				slot.setChanged();
			}
		}
	}

	@WrapOperation(method = "doClick", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;quickMoveStack(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack genesisHearts$quickMove(AbstractContainerMenu menu, Player player, int index, Operation<ItemStack> original) {
		if (menu instanceof InventoryMenu) {
			return genesisHearts$wearOnShiftClick(index) ? ItemStack.EMPTY : original.call(menu, player, index);
		}
		int start = genesisHearts$start;
		if (start < 0 || index < 0) {
			return original.call(menu, player, index);
		}
		if (index >= start) {
			// Out of the backpack: container first (if there is one), then the player's inventory.
			Slot slot = slots.get(index);
			ItemStack stack = slot.getItem();
			if (stack.isEmpty()) {
				return ItemStack.EMPTY;
			}
			if (!genesisHearts$hasContainer || !moveItemStackTo(stack, 0, genesisHearts$inventoryFrom(), false)) {
				moveItemStackTo(stack, genesisHearts$inventoryFrom(), genesisHearts$inventoryTo(), false);
			}
			if (stack.isEmpty()) {
				slot.setByPlayer(ItemStack.EMPTY);
			} else {
				slot.setChanged();
			}
			return ItemStack.EMPTY;
		}
		// Vanilla rules, with the backpack slots hidden for the moment.
		List<Slot> hidden = new ArrayList<>(slots.subList(start, slots.size()));
		for (int i = slots.size() - 1; i >= start; i--) {
			slots.remove(i);
		}
		try {
			return original.call(menu, player, index);
		} finally {
			slots.addAll(hidden);
		}
	}

	/** Shift-clicking a backpack in the survival inventory puts it on when the backpack slot is free. */
	@Unique
	private boolean genesisHearts$wearOnShiftClick(int index) {
		if (index < 9 || index >= 46 || slots.size() <= 46 || !(slots.get(46) instanceof BackpackSlots.WornSlot worn)) {
			return false;
		}
		ItemStack stack = slots.get(index).getItem();
		if (!(stack.getItem() instanceof BackpackItem) || worn.hasItem() || !worn.mayPlace(stack)) {
			return false;
		}
		worn.setByPlayer(stack.split(1));
		slots.get(index).setChanged();
		return true;
	}
}
