package com.genesishearts.backpack;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Server-side view of whatever backpack the player is wearing right now, always {@link BackpackTier#MAX_SLOTS} big so
 * every menu has the same slot layout. Slots past the pack's size stay empty. Every change is written back to the
 * backpack item, and the view reloads if the pack is swapped or changed by another menu.
 */
public class BackpackContents implements Container {
	private final Player player;
	private final NonNullList<ItemStack> items = NonNullList.withSize(BackpackTier.MAX_SLOTS, ItemStack.EMPTY);
	private ItemStack loadedFrom = ItemStack.EMPTY;
	private ItemContainerContents loadedContents;

	public BackpackContents(Player player) {
		this.player = player;
	}

	/** Reloads when the worn pack, or its contents, changed since we last read or wrote them. */
	private void sync() {
		ItemStack worn = Backpacks.worn(player);
		ItemContainerContents contents = worn.get(DataComponents.CONTAINER);
		if (worn == loadedFrom && contents == loadedContents) {
			return;
		}
		loadedFrom = worn;
		loadedContents = contents;
		items.clear();
		if (contents != null) {
			NonNullList<ItemStack> stored = NonNullList.withSize(Math.max(contents.size(), BackpackTier.MAX_SLOTS), ItemStack.EMPTY);
			contents.copyInto(stored);
			for (int i = 0; i < BackpackTier.MAX_SLOTS; i++) {
				items.set(i, stored.get(i));
			}
		}
	}

	private int capacity() {
		return Backpacks.capacity(player);
	}

	@Override
	public int getContainerSize() {
		return BackpackTier.MAX_SLOTS;
	}

	@Override
	public boolean isEmpty() {
		sync();
		return items.stream().allMatch(ItemStack::isEmpty);
	}

	@Override
	public ItemStack getItem(int slot) {
		sync();
		return slot < capacity() ? items.get(slot) : ItemStack.EMPTY;
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		sync();
		ItemStack result = slot < capacity() ? ContainerHelper.removeItem(items, slot, count) : ItemStack.EMPTY;
		if (!result.isEmpty()) {
			setChanged();
		}
		return result;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		sync();
		ItemStack result = slot < capacity() ? ContainerHelper.takeItem(items, slot) : ItemStack.EMPTY;
		setChanged();
		return result;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		sync();
		if (slot < capacity()) {
			items.set(slot, stack);
			setChanged();
		}
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return slot < capacity() && Backpacks.allowedInside(stack);
	}

	/** Writes the items back into the worn backpack. */
	@Override
	public void setChanged() {
		ItemStack worn = Backpacks.worn(player);
		if (worn.isEmpty() || worn != loadedFrom) {
			return;
		}
		ItemContainerContents contents = ItemContainerContents.fromItems(items.subList(0, capacity()));
		worn.set(DataComponents.CONTAINER, contents);
		loadedContents = worn.get(DataComponents.CONTAINER);
	}

	@Override
	public boolean stillValid(Player player) {
		return player == this.player;
	}

	@Override
	public void clearContent() {
		sync();
		items.clear();
		setChanged();
	}
}
