package com.genesishearts.mixin;

import com.genesishearts.backpack.BackpackItem;
import com.genesishearts.backpack.Backpacks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A backpack used as an ingredient (upgrading to the next pack) must be empty, so no items are ever lost. */
@Mixin(ShapedRecipe.class)
public class ShapedRecipeMixin {
	@Inject(method = "matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z", at = @At("RETURN"), cancellable = true)
	private void genesisHearts$emptyBackpacksOnly(CraftingInput input, Level level, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ()) {
			return;
		}
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.getItem() instanceof BackpackItem && !Backpacks.isEmpty(stack)) {
				cir.setReturnValue(false);
				return;
			}
		}
	}
}
