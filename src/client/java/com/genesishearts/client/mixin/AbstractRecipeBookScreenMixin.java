package com.genesishearts.client.mixin;

import com.genesishearts.client.BackpackClient;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.world.inventory.RecipeBookMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The survival inventory's own click check (it accounts for the recipe book): panel clicks are inside too. */
@Mixin(AbstractRecipeBookScreen.class)
public abstract class AbstractRecipeBookScreenMixin<T extends RecipeBookMenu> {
	@Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true)
	private void genesisHearts$panelIsInside(double mx, double my, int xo, int yo, CallbackInfoReturnable<Boolean> cir) {
		if (BackpackClient.isOverPanel(((AbstractContainerScreen<?>) (Object) this).getMenu(), mx - xo, my - yo)) {
			cir.setReturnValue(false);
		}
	}
}
