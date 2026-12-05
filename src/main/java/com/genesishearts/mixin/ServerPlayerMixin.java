package com.genesishearts.mixin;

import com.genesishearts.backpack.BackpackMenuHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Server side: a menu that shows the player's inventory gets its backpack slots just before it's sent to the player. */
@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {
	@Inject(method = "initMenu", at = @At("HEAD"))
	private void genesisHearts$attachBackpack(AbstractContainerMenu menu, CallbackInfo ci) {
		((BackpackMenuHolder) menu).genesisHearts$attachPending();
	}
}
