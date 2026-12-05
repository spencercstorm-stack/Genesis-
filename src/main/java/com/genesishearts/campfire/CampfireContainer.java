package com.genesishearts.campfire;

import com.genesishearts.mixin.CampfireBlockEntityAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;

/** Server-side view of a campfire's four slots, used by {@link CampfireMenu}. One item per slot. */
public class CampfireContainer implements Container {
	private final CampfireBlockEntity campfire;
	private final int[] progress;
	private final int[] time;

	/** Synced to the client: 0-3 progress, 4-7 total time (0 = done or idle), 8 = lit. */
	public final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			if (index < 4) {
				return progress[index];
			}
			if (index < 8) {
				return time[index - 4];
			}
			return campfire.getBlockState().getValue(CampfireBlock.LIT) ? 1 : 0;
		}

		@Override
		public void set(int index, int value) {
			// read-only from the menu's point of view
		}

		@Override
		public int getCount() {
			return CampfireMenu.DATA_COUNT;
		}
	};

	public CampfireContainer(CampfireBlockEntity campfire) {
		this.campfire = campfire;
		CampfireBlockEntityAccessor arrays = (CampfireBlockEntityAccessor) campfire;
		this.progress = arrays.genesisHearts$getCookingProgress();
		this.time = arrays.genesisHearts$getCookingTime();
	}

	@Override
	public int getContainerSize() {
		return 4;
	}

	@Override
	public boolean isEmpty() {
		return this.campfire.getItems().stream().allMatch(ItemStack::isEmpty);
	}

	@Override
	public ItemStack getItem(int slot) {
		return this.campfire.getItems().get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		ItemStack taken = ContainerHelper.removeItem(this.campfire.getItems(), slot, count);
		if (!taken.isEmpty()) {
			resetSlot(slot);
			setChanged();
		}
		return taken;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		ItemStack taken = ContainerHelper.takeItem(this.campfire.getItems(), slot);
		resetSlot(slot);
		return taken;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		this.campfire.getItems().set(slot, stack);
		resetSlot(slot);
		if (!stack.isEmpty() && this.campfire.getLevel() instanceof ServerLevel level) {
			// Start cooking it, exactly as if it had been placed on the campfire by hand.
			level.recipeAccess().getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(stack), level)
				.ifPresent(recipe -> this.time[slot] = recipe.value().cookingTime());
		}
		setChanged();
	}

	private void resetSlot(int slot) {
		this.progress[slot] = 0;
		this.time[slot] = 0;
	}

	@Override
	public int getMaxStackSize() {
		return 1;
	}

	@Override
	public void setChanged() {
		this.campfire.setChanged();
		if (this.campfire.getLevel() != null) {
			this.campfire.getLevel().sendBlockUpdated(this.campfire.getBlockPos(), this.campfire.getBlockState(), this.campfire.getBlockState(), 3);
		}
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this.campfire, player);
	}

	@Override
	public void clearContent() {
		for (int i = 0; i < 4; i++) {
			removeItemNoUpdate(i);
		}
	}
}
