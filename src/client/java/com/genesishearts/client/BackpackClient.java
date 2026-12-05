package com.genesishearts.client;

import com.genesishearts.GenesisHearts;
import com.genesishearts.backpack.BackpackMenuHolder;
import com.genesishearts.backpack.BackpackNetwork;
import com.genesishearts.backpack.BackpackPanel;
import com.genesishearts.backpack.BackpackSlots;
import com.genesishearts.backpack.Backpacks;
import com.genesishearts.client.mixin.ContainerScreenAccessor;
import com.genesishearts.client.mixin.RecipeBookScreenAccessor;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Client half of backpacks: the panel beside the survival inventory and every storage screen, and its unpack buttons.
 * The panel follows whatever pack is worn right now, so it appears as soon as you put one on.
 */
public final class BackpackClient {
	private static final WidgetSprites TO_CHEST = new WidgetSprites(
		GenesisHearts.id("backpack/unpack_to_chest"), GenesisHearts.id("backpack/unpack_to_chest_highlighted"));
	private static final WidgetSprites TO_INVENTORY = new WidgetSprites(
		GenesisHearts.id("backpack/unpack_to_inventory"), GenesisHearts.id("backpack/unpack_to_inventory_highlighted"));
	private static final WidgetSprites SHOW_SPRITES = new WidgetSprites(
		GenesisHearts.id("backpack/show"), GenesisHearts.id("backpack/show_highlighted"));
	private static final int BUTTON = 14;

	private BackpackClient() {
	}

	public static void init() {
		BackpackSlots.hideWornSlot = () -> Minecraft.getInstance().gui.screen() instanceof CreativeModeInventoryScreen;
		BackpackSlots.hideInventoryPanel = () -> {
			Screen screen = Minecraft.getInstance().gui.screen();
			return screen instanceof CreativeModeInventoryScreen
				|| (screen instanceof AbstractRecipeBookScreen<?> book && ((RecipeBookScreenAccessor) book).genesisHearts$recipeBook().isVisible());
		};

		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof CreativeModeInventoryScreen || !(screen instanceof AbstractContainerScreen<?> containerScreen)
				|| !(containerScreen.getMenu() instanceof BackpackMenuHolder holder) || holder.genesisHearts$backpackStart() < 0) {
				return;
			}
			ContainerScreenAccessor window = (ContainerScreenAccessor) screen;
			holder.genesisHearts$setWindowSize(window.genesisHearts$imageWidth(), window.genesisHearts$imageHeight());
			// Storage screens get both buttons; everything else can only unpack into the inventory.
			List<ImageButton> buttons = new ArrayList<>();
			if (holder.genesisHearts$hasContainer()) {
				buttons.add(button(TO_CHEST, true, "container.genesis_hearts.backpack.unpack_to_chest"));
			}
			buttons.add(button(TO_INVENTORY, false, "container.genesis_hearts.backpack.unpack_to_inventory"));
			buttons.forEach(Screens.getWidgets(screen)::add);
			// Screens with a recipe book get a backpack button beside the book button: the book shows recipes, this shows
			// the backpack (they open in the same spot).
			ShowBackpackButton show = null;
			if (screen instanceof AbstractRecipeBookScreen<?> bookScreen && holder.genesisHearts$besideRecipeBook()) {
				show = new ShowBackpackButton(bookScreen, holder);
				Screens.getWidgets(screen).add(show);
			}
			ShowBackpackButton showButton = show;
			ScreenEvents.afterBackground(screen).register((s, graphics, mouseX, mouseY, delta) -> {
				if (screen instanceof InventoryScreen) {
					drawWornSlotFrame(containerScreen, graphics);
				}
				if (showButton != null) {
					showButton.place();
				}
				drawPanels(containerScreen, holder, buttons, graphics);
			});
		});
	}

	private static boolean recipeBookOpen(AbstractRecipeBookScreen<?> screen) {
		return ((RecipeBookScreenAccessor) screen).genesisHearts$recipeBook().isVisible();
	}

	/**
	 * Same size as the vanilla recipe book button and placed right beside it (it moves with the window when the book
	 * opens). In the survival inventory it goes to the book's right, into the empty space under the crafting grid; in
	 * every other screen just above it. Only shown while a backpack is worn.
	 */
	private static final class ShowBackpackButton extends AbstractButton {
		static final int WIDTH = 20;
		static final int HEIGHT = 18;
		private final AbstractRecipeBookScreen<?> screen;
		private final BackpackMenuHolder holder;

		ShowBackpackButton(AbstractRecipeBookScreen<?> screen, BackpackMenuHolder holder) {
			super(0, 0, WIDTH, HEIGHT, Component.translatable("container.genesis_hearts.backpack.show"));
			this.screen = screen;
			this.holder = holder;
			this.visible = false;
			setTooltip(Tooltip.create(getMessage()));
			place();
		}

		void place() {
			visible = holder.genesisHearts$backpackCapacity() > 0;
			ScreenPosition book = ((RecipeBookScreenAccessor) screen).genesisHearts$recipeBookButtonPosition();
			if (screen instanceof InventoryScreen) {
				setPosition(book.x() + WIDTH + 2, book.y());
			} else {
				setPosition(book.x(), book.y() - HEIGHT - 2);
			}
		}

		@Override
		public void onPress(InputWithModifiers input) {
			if (!recipeBookOpen(screen)) {
				return;
			}
			// Same as the vanilla recipe button: close the book, then lay the screen out again (moves the window back).
			((RecipeBookScreenAccessor) screen).genesisHearts$recipeBook().toggleVisibility();
			screen.resize(screen.width, screen.height);
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
			int x = getX();
			int y = getY();
			// Same rounded frame as the vanilla recipe book button (blue when hovered), with the worn pack inside.
			g.blitSprite(RenderPipelines.GUI_TEXTURED, SHOW_SPRITES.get(true, isHoveredOrFocused()), x, y, WIDTH, HEIGHT);
			ItemStack worn = Minecraft.getInstance().player == null ? ItemStack.EMPTY : Backpacks.worn(Minecraft.getInstance().player);
			g.item(worn, x + 2, y + 1);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			defaultButtonNarrationText(output);
		}
	}

	private static ImageButton button(WidgetSprites sprites, boolean intoContainer, String key) {
		ImageButton button = new ImageButton(0, 0, BUTTON, BUTTON, sprites,
			b -> ClientPlayNetworking.send(new BackpackNetwork.Unpack(intoContainer)), Component.translatable(key));
		button.setTooltip(Tooltip.create(Component.translatable(key)));
		button.visible = false;
		return button;
	}

	/** True when the panel is on screen: a pack is worn, and in the inventory, the recipe book is closed. */
	private static boolean panelVisible(BackpackMenuHolder holder) {
		if (holder.genesisHearts$backpackStart() < 0 || holder.genesisHearts$backpackCapacity() <= 0) {
			return false;
		}
		return !(holder.genesisHearts$besideRecipeBook() && BackpackSlots.hideInventoryPanel.getAsBoolean());
	}

	/** For the click-outside checks: is this point (relative to the window) on a backpack panel? */
	public static boolean isOverPanel(AbstractContainerMenu menu, double x, double y) {
		if (!(menu instanceof BackpackMenuHolder holder) || !panelVisible(holder)) {
			return false;
		}
		for (BackpackPanel.Rect r : BackpackPanel.panels(holder.genesisHearts$backpackCapacity(), holder.genesisHearts$windowWidth(), holder.genesisHearts$windowHeight())) {
			if (r.contains(x, y)) {
				return true;
			}
		}
		return false;
	}

	private static void drawPanels(AbstractContainerScreen<?> screen, BackpackMenuHolder holder, List<ImageButton> buttons, GuiGraphicsExtractor graphics) {
		boolean visible = panelVisible(holder);
		buttons.forEach(b -> b.visible = visible);
		if (!visible) {
			return;
		}
		holder.genesisHearts$layoutBackpack();
		ContainerScreenAccessor window = (ContainerScreenAccessor) screen;
		int xo = window.genesisHearts$leftPos();
		int yo = window.genesisHearts$topPos();
		ItemStack worn = Minecraft.getInstance().player == null ? ItemStack.EMPTY : Backpacks.worn(Minecraft.getInstance().player);
		List<BackpackPanel.Rect> panels = BackpackPanel.panels(holder.genesisHearts$backpackCapacity(), holder.genesisHearts$windowWidth(), holder.genesisHearts$windowHeight());
		for (BackpackPanel.Rect r : panels) {
			drawPanel(graphics, xo + r.x(), yo + r.y(), r.width(), r.height());
			graphics.item(worn, xo + r.x() + 8, yo + r.y() + 4);
		}
		// Buttons sit at the right end of the left panel's title bar, lined up with the slot grid's right edge.
		BackpackPanel.Rect left = panels.getFirst();
		int x = xo + left.x() + left.width() - 7 - buttons.size() * (BUTTON + 1) + 1;
		for (ImageButton button : buttons) {
			button.setPosition(x, yo + left.y() + 5);
			x += BUTTON + 1;
		}
		List<Slot> slots = screen.getMenu().slots;
		for (int i = holder.genesisHearts$backpackStart(); i < slots.size(); i++) {
			Slot slot = slots.get(i);
			if (slot.isActive()) {
				drawSlot(graphics, xo + slot.x - 1, yo + slot.y - 1);
			}
		}
	}

	/** The inventory texture has no frame where the backpack slot is, so draw one. */
	private static void drawWornSlotFrame(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics) {
		ContainerScreenAccessor window = (ContainerScreenAccessor) screen;
		drawSlot(graphics, window.genesisHearts$leftPos() + 76, window.genesisHearts$topPos() + 43);
	}

	/** Vanilla-style raised grey panel. */
	private static void drawPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x + 1, y, x + w - 1, y + h, 0xFF000000);
		g.fill(x, y + 1, x + w, y + h - 1, 0xFF000000);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFC6C6C6);
		g.fill(x + 1, y + 1, x + w - 2, y + 3, 0xFFFFFFFF);
		g.fill(x + 1, y + 1, x + 3, y + h - 2, 0xFFFFFFFF);
		g.fill(x + 3, y + h - 3, x + w - 1, y + h - 1, 0xFF555555);
		g.fill(x + w - 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
	}

	/** Vanilla-style sunken 18x18 slot. */
	private static void drawSlot(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x, y, x + 18, y + 18, 0xFF373737);
		g.fill(x + 1, y + 1, x + 18, y + 18, 0xFFFFFFFF);
		g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
	}
}
