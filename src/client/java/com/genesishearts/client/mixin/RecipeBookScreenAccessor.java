package com.genesishearts.client.mixin;

import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets the backpack panel step aside while the recipe book is open (they share the space left of the inventory). */
@Mixin(AbstractRecipeBookScreen.class)
public interface RecipeBookScreenAccessor {
	@Accessor("recipeBookComponent")
	RecipeBookComponent<?> genesisHearts$recipeBook();

	/** Where this screen puts its recipe book button; the backpack button sits next to it. */
	@Invoker("getRecipeBookButtonPosition")
	ScreenPosition genesisHearts$recipeBookButtonPosition();
}
