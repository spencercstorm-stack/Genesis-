package com.genesishearts.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cooked food stays on the campfire instead of popping off.
 *
 * Replaces vanilla's cook tick. A slot with a cooking time above 0 is cooking; when it finishes,
 * the item in the slot is swapped for the result and its cooking time is set to 0, which marks it
 * as done so it is never cooked (or dropped) again. Players take finished food out through the
 * campfire menu (sneak + use).
 */
@Mixin(CampfireBlockEntity.class)
public abstract class CampfireBlockEntityMixin {
	@Inject(method = "cookTick", at = @At("HEAD"), cancellable = true)
	private static void genesisHearts$keepCookedFood(
		ServerLevel level, BlockPos pos, BlockState state, CampfireBlockEntity entity,
		RecipeManager.CachedCheck<SingleRecipeInput, CampfireCookingRecipe> recipeCache, CallbackInfo ci
	) {
		ci.cancel();
		CampfireBlockEntityAccessor arrays = (CampfireBlockEntityAccessor) entity;
		int[] progress = arrays.genesisHearts$getCookingProgress();
		int[] time = arrays.genesisHearts$getCookingTime();
		boolean changed = false;

		for (int slot = 0; slot < entity.getItems().size(); slot++) {
			ItemStack stack = entity.getItems().get(slot);
			if (stack.isEmpty() || time[slot] <= 0) {
				continue; // empty, or already cooked
			}
			changed = true;
			progress[slot]++;
			if (progress[slot] >= time[slot]) {
				SingleRecipeInput input = new SingleRecipeInput(stack);
				ItemStack result = recipeCache.getRecipeFor(input, level).map(r -> r.value().assemble(input)).orElse(stack);
				if (result.isItemEnabled(level.enabledFeatures())) {
					entity.getItems().set(slot, result);
					progress[slot] = 0;
					time[slot] = 0;
					level.sendBlockUpdated(pos, state, state, 3);
					level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(state));
				}
			}
		}

		if (changed) {
			entity.setChanged();
		}
	}
}
