package com.genesishearts.client.mixin;

import com.genesishearts.GenesisHearts;
import com.genesishearts.client.GuideScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds a Guide Book button just right of the recipe book button in the survival inventory. */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin extends AbstractRecipeBookScreen<InventoryMenu> {
	@Unique
	private static final WidgetSprites GUIDE_SPRITES = new WidgetSprites(
		GenesisHearts.id("guide_button"), GenesisHearts.id("guide_button_highlighted"));

	@Unique
	private ImageButton genesisHearts$guideButton;

	private InventoryScreenMixin(InventoryMenu menu, RecipeBookComponent<?> book, Inventory inventory, Component title) {
		super(menu, book, inventory, title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void genesisHearts$addGuideButton(CallbackInfo ci) {
		if (this.minecraft.player == null || this.minecraft.player.hasInfiniteMaterials()) {
			return; // creative switches to the creative inventory instead
		}
		this.genesisHearts$guideButton = this.addRenderableWidget(new ImageButton(
			this.leftPos + 126, this.height / 2 - 22, 20, 18, GUIDE_SPRITES,
			button -> {
				// Close the inventory properly (returns crafting-grid items), then open the guide.
				this.minecraft.player.closeContainer();
				this.minecraft.gui.setScreen(new GuideScreen(true));
			},
			Component.translatable("guide.genesis_hearts.title")));
		this.genesisHearts$guideButton.setTooltip(Tooltip.create(Component.translatable("guide.genesis_hearts.title")));
	}

	/** The recipe book shifts the inventory sideways when toggled; follow it. */
	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void genesisHearts$followRecipeBook(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (this.genesisHearts$guideButton != null) {
			this.genesisHearts$guideButton.setPosition(this.leftPos + 126, this.height / 2 - 22);
		}
	}
}
