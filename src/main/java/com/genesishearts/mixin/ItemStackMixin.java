package com.genesishearts.mixin;

import com.genesishearts.agelock.AgeLocks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gear from a locked age can't be right-clicked: no tilling, stripping or path-making, no spear charge, and no putting
 * armor on by using it.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void genesisHearts$lockedUse(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		ItemStack self = (ItemStack) (Object) this;
		if (AgeLocks.isLocked(player, self)) {
			AgeLocks.notifyLocked(player, self);
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}

	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void genesisHearts$lockedUseOn(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		ItemStack self = (ItemStack) (Object) this;
		Player player = context.getPlayer();
		if (player != null && AgeLocks.isLocked(player, self)) {
			AgeLocks.notifyLocked(player, self);
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}
}
