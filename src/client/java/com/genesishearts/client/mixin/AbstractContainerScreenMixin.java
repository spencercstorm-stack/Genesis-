package com.genesishearts.client.mixin;

import com.genesishearts.backpack.BackpackMenuHolder;
import com.genesishearts.client.BackpackClient;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Clicks on the backpack panels count as inside the window (otherwise they would drop the held item). */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin<T extends AbstractContainerMenu> {
	@Shadow
	@Final
	protected T menu;

	/**
	 * Client side: the menu's backpack slots are added when its screen is made, before the server's first slot update
	 * arrives, so both sides have the same slots.
	 */
	@Inject(method = "<init>(Lnet/minecraft/world/inventory/AbstractContainerMenu;Lnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/network/chat/Component;II)V",
		at = @At("TAIL"))
	private void genesisHearts$attachBackpack(T menu, Inventory inventory, Component title, int width, int height, CallbackInfo ci) {
		((BackpackMenuHolder) menu).genesisHearts$attachPending();
	}

	@Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true)
	private void genesisHearts$panelIsInside(double mx, double my, int xo, int yo, CallbackInfoReturnable<Boolean> cir) {
		if (BackpackClient.isOverPanel(menu, mx - xo, my - yo)) {
			cir.setReturnValue(false);
		}
	}
}
