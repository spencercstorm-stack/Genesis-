package com.genesishearts.mixin;

import com.genesishearts.HeartManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Cracked hearts can't be healed into: cap health at max health minus cracked hearts. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@ModifyVariable(method = "setHealth", at = @At("HEAD"), argsOnly = true)
	private float genesisHearts$capHealth(float health) {
		if ((Object) this instanceof Player player) {
			return HeartManager.clampHealth(player, health);
		}
		return health;
	}
}
