package com.genesishearts.client;

import com.genesishearts.campfire.CampfireMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** Furnace-style view of a campfire: four slots, each with its own cooking bar. */
public class CampfireScreen extends AbstractContainerScreen<CampfireMenu> {
	private static final Identifier FLAME = Identifier.withDefaultNamespace("container/furnace/lit_progress");
	private static final int BAR_Y = CampfireMenu.SLOT_Y + 20;

	public CampfireScreen(CampfireMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 166);
		this.inventoryLabelY = this.imageHeight - 94;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		int l = this.leftPos, t = this.topPos, r = l + this.imageWidth, b = t + this.imageHeight;

		// Vanilla container panel: black outline, light top-left bevel, dark bottom-right bevel
		graphics.fill(l + 1, t, r - 1, b, 0xFF000000);
		graphics.fill(l, t + 1, r, b - 1, 0xFF000000);
		graphics.fill(l + 1, t + 1, r - 1, b - 1, 0xFFC6C6C6);
		graphics.fill(l + 1, t + 1, r - 2, t + 3, 0xFFFFFFFF);
		graphics.fill(l + 1, t + 1, l + 3, b - 2, 0xFFFFFFFF);
		graphics.fill(l + 3, b - 3, r - 1, b - 1, 0xFF555555);
		graphics.fill(r - 3, t + 3, r - 1, b - 1, 0xFF555555);

		// Campfire slots and their cooking bars
		for (int i = 0; i < 4; i++) {
			int x = l + CampfireMenu.SLOT_X[i];
			int y = t + CampfireMenu.SLOT_Y;
			slot(graphics, x, y);

			int barY = t + BAR_Y;
			graphics.fill(x, barY, x + 16, barY + 4, 0xFF373737);
			float progress = this.menu.progress(i);
			if (this.menu.isDone(i)) {
				graphics.fill(x + 1, barY + 1, x + 15, barY + 3, 0xFF4CAF50); // finished: green
			} else if (progress >= 0) {
				int w = Math.round(14 * progress);
				graphics.fill(x + 1, barY + 1, x + 1 + w, barY + 3, this.menu.isLit() ? 0xFFFF9F2E : 0xFF8B8B8B);
			}
		}

		// Flame shows whether the campfire is lit
		if (this.menu.isLit()) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, FLAME, l + 81, t + BAR_Y + 7, 14, 14);
		}

		// Player inventory slots
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				slot(graphics, l + 8 + col * 18, t + 84 + row * 18);
			}
		}
		for (int col = 0; col < 9; col++) {
			slot(graphics, l + 8 + col * 18, t + 142);
		}
	}

	/** A sunken 18x18 slot around a 16x16 item position. */
	private static void slot(GuiGraphicsExtractor graphics, int x, int y) {
		graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
		graphics.fill(x, y, x + 17, y + 17, 0xFFFFFFFF);
		graphics.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		super.extractTooltip(graphics, mouseX, mouseY);
		for (int i = 0; i < 4; i++) {
			int x = CampfireMenu.SLOT_X[i];
			if (this.isHovering(x, BAR_Y - 1, 16, 6, mouseX, mouseY)) {
				Component text;
				if (this.menu.isDone(i)) {
					text = Component.translatable("container.genesis_hearts.campfire.done");
				} else if (this.menu.progress(i) >= 0) {
					text = Component.translatable(this.menu.isLit() ? "container.genesis_hearts.campfire.cooking" : "container.genesis_hearts.campfire.unlit",
						Math.round(this.menu.progress(i) * 100));
				} else {
					text = Component.translatable("container.genesis_hearts.campfire.empty");
				}
				graphics.setTooltipForNextFrame(this.font, text, mouseX, mouseY);
			}
		}
	}
}
