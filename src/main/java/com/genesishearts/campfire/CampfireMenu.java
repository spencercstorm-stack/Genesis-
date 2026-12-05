package com.genesishearts.campfire;

import com.genesishearts.GenesisHearts;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.level.Level;

/** Four campfire slots (one item each) above the player's inventory. */
public class CampfireMenu extends AbstractContainerMenu {
	public static final int DATA_COUNT = 9;
	public static final int SLOT_Y = 30;
	public static final int[] SLOT_X = {35, 62, 89, 116};

	private final Container campfire;
	private final ContainerData data;

	/** Client side: contents arrive from the server. */
	public CampfireMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(4) {
			@Override
			public int getMaxStackSize() {
				return 1;
			}
		}, new SimpleContainerData(DATA_COUNT));
	}

	public CampfireMenu(int containerId, Inventory inventory, Container campfire, ContainerData data) {
		super(GenesisHearts.CAMPFIRE_MENU, containerId);
		checkContainerSize(campfire, 4);
		this.campfire = campfire;
		this.data = data;
		Level level = inventory.player.level();
		for (int i = 0; i < 4; i++) {
			this.addSlot(new Slot(campfire, i, SLOT_X[i], SLOT_Y) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return level.recipeAccess().propertySet(RecipePropertySet.CAMPFIRE_INPUT).test(stack);
				}

				@Override
				public int getMaxStackSize() {
					return 1;
				}
			});
		}
		this.addStandardInventorySlots(inventory, 8, 84);
		this.addDataSlots(data);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		if (index < 4) {
			// campfire -> inventory
			ItemStack copy = stack.copy();
			if (!this.moveItemStackTo(stack, 4, this.slots.size(), true)) {
				return ItemStack.EMPTY;
			}
			slot.setChanged();
			if (stack.isEmpty()) {
				slot.setByPlayer(ItemStack.EMPTY, copy);
			}
			return ItemStack.EMPTY;
		}
		// inventory -> first empty campfire slot, ONE item per shift-click
		for (int i = 0; i < 4; i++) {
			Slot target = this.slots.get(i);
			if (!target.hasItem() && target.mayPlace(stack)) {
				target.setByPlayer(stack.split(1));
				slot.setChanged();
				break;
			}
		}
		return ItemStack.EMPTY; // stop vanilla repeating the move
	}

	@Override
	public boolean stillValid(Player player) {
		return this.campfire.stillValid(player);
	}

	/** 0..1 cooking progress for a slot, or -1 when it isn't cooking. */
	public float progress(int slot) {
		int total = this.data.get(4 + slot);
		return total <= 0 ? -1 : Math.min(1.0F, this.data.get(slot) / (float) total);
	}

	/** True when a slot holds an item that has finished (or can't be) cooked. */
	public boolean isDone(int slot) {
		return this.slots.get(slot).hasItem() && this.data.get(4 + slot) <= 0;
	}

	public boolean isLit() {
		return this.data.get(8) != 0;
	}
}
