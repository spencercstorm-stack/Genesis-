package com.genesishearts.mixin;

import com.genesishearts.agelock.AgeLocks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Armor from a locked age won't go into an armor slot (clicking, dragging or shift-clicking it in). */
@Mixin(ArmorSlot.class)
public abstract class ArmorSlotMixin {
	@Shadow
	@Final
	private LivingEntity owner;

	@Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
	private void genesisHearts$lockedArmor(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (owner instanceof Player player && AgeLocks.isLocked(player, stack)) {
			AgeLocks.notifyLocked(player, stack);
			cir.setReturnValue(false);
		}
	}
}
