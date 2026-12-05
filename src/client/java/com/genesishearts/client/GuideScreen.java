package com.genesishearts.client;

import com.genesishearts.GenesisHearts;
import com.genesishearts.HeartManager;
import com.genesishearts.Vitality;
import com.genesishearts.client.guide.GuideCondition;
import com.genesishearts.client.guide.GuideLoader;
import com.genesishearts.client.guide.GuideSettings;
import com.genesishearts.client.guide.GuideTab;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The Genesis Hearts+ guide: a panel with clickable tabs down the left and scrollable content on the right.
 * Tabs come from JSON files (see {@link GuideLoader}); this class only lays them out and draws them.
 */
public class GuideScreen extends Screen {
	private static final Identifier LOCK_SPRITE = GenesisHearts.id("guide/locked");
	/** Inter, bundled in assets/genesis_hearts/font; used when the Clean font option is on. */
	private static final FontDescription READABLE_FONT = new FontDescription.Resource(GenesisHearts.id("readable"));
	private static final FontDescription READABLE_BOLD_FONT = new FontDescription.Resource(GenesisHearts.id("readable_bold"));

	private static final int MAX_WIDTH = 380;
	private static final int MAX_HEIGHT = 240;
	private static final int PAD = 6;
	private static final int HEADER = 20;
	private static final int TAB_WIDTH = 120;
	private static final int TAB_HEIGHT = 22;
	private static final int SLOT = 18;

	private static final int COLOR_TEXT = 0xFF3F3F3F;
	private static final int COLOR_HEADING = 0xFF7A1A1A;
	private static final int COLOR_LOCKED = 0xFF7A7A7A;
	private static final int COLOR_CHECK = 0xFF2E7D32;

	/** Remember the last tab between openings. */
	private static @Nullable Identifier lastTab;

	private final boolean returnToInventory;
	private List<GuideTab> tabs = List.of();
	private int selected;
	private int tabScroll;
	private int contentScroll;
	private int contentHeight;

	private int left, top, panelWidth, panelHeight;
	private int contentX, contentY, contentWidth, contentHeightVisible;

	/** Laid-out content for the selected tab, positioned relative to the top of the content area. */
	private final List<Placed> placed = new ArrayList<>();

	private sealed interface Placed permits Line, Slot, Arrow {}

	private record Line(FormattedCharSequence text, int x, int y, int color) implements Placed {}

	private record Slot(ItemStack stack, int x, int y, boolean result) implements Placed {}

	private record Arrow(int x, int y) implements Placed {}

	public GuideScreen(boolean returnToInventory) {
		super(Component.translatable("guide.genesis_hearts.title"));
		this.returnToInventory = returnToInventory;
	}

	@Override
	protected void init() {
		this.tabs = GuideLoader.load();
		this.panelWidth = Math.min(this.width - 16, MAX_WIDTH);
		this.panelHeight = Math.min(this.height - 16, MAX_HEIGHT);
		this.left = (this.width - this.panelWidth) / 2;
		this.top = (this.height - this.panelHeight) / 2;
		this.contentX = this.left + PAD + TAB_WIDTH + 8;
		this.contentY = this.top + HEADER + 4;
		this.contentWidth = this.left + this.panelWidth - PAD - 10 - this.contentX;
		this.contentHeightVisible = this.top + this.panelHeight - PAD - 4 - this.contentY;

		this.selected = 0;
		for (int i = 0; i < this.tabs.size(); i++) {
			if (this.tabs.get(i).id().equals(lastTab)) {
				this.selected = i;
			}
		}
		Component fontTip = Component.translatable("guide.genesis_hearts.font.tooltip");
		this.addRenderableWidget(Button.builder(fontButtonLabel(), button -> {
				GuideSettings.setCleanFont(!GuideSettings.cleanFont());
				button.setMessage(fontButtonLabel());
				int scroll = this.contentScroll;
				layout();
				this.contentScroll = Math.min(scroll, maxContentScroll());
			})
			.bounds(this.left + this.panelWidth - PAD - 96, this.top + 4, 96, 14)
			.tooltip(Tooltip.create(fontTip))
			.build());
		layout();
	}

	private Component fontButtonLabel() {
		return Component.translatable(GuideSettings.cleanFont() ? "guide.genesis_hearts.font.clean" : "guide.genesis_hearts.font.minecraft");
	}

	/** Applies the reader's chosen font to a piece of guide text. */
	private Component styled(Component text) {
		if (!GuideSettings.cleanFont()) {
			return text;
		}
		// Resolve the text (including § codes from the lang file) into runs of identical style, and give
		// each run an explicit clean font. Bold runs get the real Inter Bold font instead of Minecraft's
		// fake bold, which draws every letter twice and looks doubled on a smooth font. Doing this before
		// word-wrapping means line breaks are measured with the real fonts.
		MutableComponent out = Component.empty();
		StringBuilder run = new StringBuilder();
		Style[] runStyle = {null};
		text.getVisualOrderText().accept((index, style, codePoint) -> {
			Style mapped = cleanStyle(style);
			if (runStyle[0] != null && !mapped.equals(runStyle[0])) {
				out.append(Component.literal(run.toString()).setStyle(runStyle[0]));
				run.setLength(0);
			}
			runStyle[0] = mapped;
			run.appendCodePoint(codePoint);
			return true;
		});
		if (runStyle[0] != null) {
			out.append(Component.literal(run.toString()).setStyle(runStyle[0]));
		}
		return out;
	}

	private static Style cleanStyle(Style style) {
		boolean bold = style.isBold() || READABLE_BOLD_FONT.equals(style.getFont());
		return style.withFont(bold ? READABLE_BOLD_FONT : READABLE_FONT).withBold(false);
	}

	/**
	 * Word-wrapping keeps the font only on the first line of a paragraph, so re-apply it to every
	 * character of each finished line.
	 */
	private FormattedCharSequence forceFont(FormattedCharSequence line) {
		if (!GuideSettings.cleanFont()) {
			return line;
		}
		return sink -> line.accept((index, style, codePoint) -> sink.accept(index, cleanStyle(style), codePoint));
	}

	// ---- layout ---------------------------------------------------------------------------------

	private boolean isLocked(GuideTab tab) {
		LocalPlayer player = this.minecraft.player;
		return tab.lockedUnless() != null && (player == null || !tab.lockedUnless().test(player));
	}

	private boolean isComplete(GuideTab tab) {
		LocalPlayer player = this.minecraft.player;
		return tab.completeWhen() != null && player != null && tab.completeWhen().test(player);
	}

	private void layout() {
		this.placed.clear();
		this.contentScroll = 0;
		if (this.tabs.isEmpty()) {
			this.contentHeight = addText(Component.translatable("guide.genesis_hearts.empty"), 0, COLOR_TEXT);
			return;
		}
		GuideTab tab = this.tabs.get(this.selected);
		List<GuideTab.Element> content = isLocked(tab)
			? List.of(new GuideTab.Heading(tab.title()), new GuideTab.Text(tab.lockedText()))
			: tab.content();

		int y = 0;
		int rowX = 0, rowY = 0, rowHeight = 0;
		boolean inRecipeRow = false;
		for (GuideTab.Element element : content) {
			if (!(element instanceof GuideTab.Recipe) && inRecipeRow) {
				y = rowY + rowHeight + 6;
				inRecipeRow = false;
			}
			switch (element) {
				case GuideTab.Heading heading -> {
					if (y > 0) {
						y += 4;
					}
					y = addText(heading.text().copy().withStyle(ChatFormatting.BOLD), y, COLOR_HEADING) + 3;
				}
				case GuideTab.Text text -> y = addText(text.text(), y, COLOR_TEXT) + 5;
				case GuideTab.Status ignored -> y = addText(statusText(), y, COLOR_TEXT) + 5;
				case GuideTab.ToolProgress ignored -> y = addText(toolProgressText(), y, COLOR_TEXT) + 5;
				case GuideTab.Recipe recipe -> {
					int width = Math.max(recipe.columns() * SLOT + 22 + SLOT, this.font.width(styled(recipe.label())));
					int height = 11 + recipe.rows() * SLOT;
					if (!inRecipeRow || rowX + width > this.contentWidth) {
						if (inRecipeRow) {
							y = rowY + rowHeight + 6;
						}
						rowX = 0;
						rowY = y;
						rowHeight = 0;
						inRecipeRow = true;
					}
					placeRecipe(recipe, rowX, rowY);
					rowX += width + 14;
					rowHeight = Math.max(rowHeight, height);
				}
			}
		}
		if (inRecipeRow) {
			y = rowY + rowHeight + 6;
		}
		this.contentHeight = y;
	}

	/** Word-wraps text into lines starting at y; returns the y below the last line. */
	private int addText(Component text, int y, int color) {
		for (FormattedCharSequence line : this.font.split(styled(text), this.contentWidth)) {
			this.placed.add(new Line(forceFont(line), 0, y, color));
			y += 10;
		}
		return y;
	}

	private void placeRecipe(GuideTab.Recipe recipe, int x, int y) {
		this.placed.add(new Line(styled(recipe.label()).getVisualOrderText(), x, y, COLOR_TEXT));
		int gridY = y + 11;
		for (int i = 0; i < recipe.cells().size(); i++) {
			this.placed.add(new Slot(recipe.cells().get(i), x + (i % recipe.columns()) * SLOT, gridY + (i / recipe.columns()) * SLOT, false));
		}
		int middle = gridY + (recipe.rows() * SLOT - SLOT) / 2;
		int arrowX = x + recipe.columns() * SLOT + 4;
		this.placed.add(new Arrow(arrowX, middle + 5));
		this.placed.add(new Slot(recipe.result(), arrowX + 18, middle, true));
	}

	/** One line per Tools age: a tick once unlocked, otherwise the three counts. */
	private Component toolProgressText() {
		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return Component.empty();
		}
		net.minecraft.network.chat.MutableComponent text = Component.empty();
		String[] previous = {"wooden", "stone", "copper", "iron", "diamond"};
		for (com.genesishearts.agelock.ToolAge age : com.genesishearts.agelock.ToolAge.values()) {
			if (age.ordinal() > 0) {
				text.append("\n\n");
			}
			Component name = Component.translatable(age.translationKey());
			if (com.genesishearts.agelock.ToolAges.isDone(player, age)) {
				text.append(Component.translatable("guide.genesis_hearts.tool_progress.done", name));
				continue;
			}
			text.append(Component.translatable("guide.genesis_hearts.tool_progress.age", name,
				Component.translatable("guide.genesis_hearts.tool_progress." + previous[age.ordinal()]),
				com.genesishearts.agelock.ToolAges.get(player, age, com.genesishearts.agelock.ToolAges.BLOCKS), age.blocks,
				com.genesishearts.agelock.ToolAges.get(player, age, com.genesishearts.agelock.ToolAges.KILLS), age.kills,
				Component.translatable(age.resource().getDescriptionId()),
				com.genesishearts.agelock.ToolAges.get(player, age, com.genesishearts.agelock.ToolAges.RESOURCES), age.resources));
		}
		return text;
	}

	private Component statusText() {
		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return Component.empty();
		}
		int total = Math.round(player.getMaxHealth() / 2.0F);
		int cracked = HeartManager.getCracked(player);
		int unlocked = GuideCondition.unlockedTiers(player);
		Component next;
		if (unlocked >= Vitality.values().length) {
			next = Component.translatable("guide.genesis_hearts.status.done");
		} else {
			Vitality v = Vitality.byTier(unlocked + 1);
			next = Component.translatable("guide.genesis_hearts.status.next", v.displayName(), v.prerequisiteName, v.displayName());
		}
		return Component.translatable("guide.genesis_hearts.status", total - cracked, total, cracked, unlocked, next);
	}

	// ---- input ----------------------------------------------------------------------------------

	private int visibleTabs() {
		return (this.panelHeight - HEADER - PAD) / TAB_HEIGHT;
	}

	private int maxContentScroll() {
		return Math.max(0, this.contentHeight - this.contentHeightVisible);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) { // 1 in 26.3 (SDL), not 0
			int tabX = this.left + PAD;
			int tabY = this.top + HEADER;
			if (event.x() >= tabX && event.x() < tabX + TAB_WIDTH && event.y() >= tabY) {
				int index = (int) ((event.y() - tabY) / TAB_HEIGHT) + this.tabScroll;
				if ((event.y() - tabY) / TAB_HEIGHT < visibleTabs() && index < this.tabs.size()) {
					if (index != this.selected) {
						this.selected = index;
						lastTab = this.tabs.get(index).id();
						layout();
					}
					this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (x < this.left + PAD + TAB_WIDTH) {
			this.tabScroll = Mth.clamp(this.tabScroll - (int) Math.signum(scrollY), 0, Math.max(0, this.tabs.size() - visibleTabs()));
		} else {
			this.contentScroll = Mth.clamp(this.contentScroll - (int) (scrollY * 12), 0, maxContentScroll());
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (GenesisHeartsClient.GUIDE_KEY.matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		LocalPlayer player = this.minecraft.player;
		this.minecraft.gui.setScreen(this.returnToInventory && player != null ? new InventoryScreen(player) : null);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ---- drawing --------------------------------------------------------------------------------

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.text(this.font, styled(this.title), this.left + PAD + 2, this.top + 7, COLOR_TEXT, false);
		drawTabs(graphics, mouseX, mouseY);
		drawContent(graphics, mouseX, mouseY);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		drawPanel(graphics); // drawn before widgets, so the font button stays visible
	}

	/** Vanilla container look: black outline, light top-left bevel, dark bottom-right bevel. */
	private void drawPanel(GuiGraphicsExtractor graphics) {
		int l = this.left, t = this.top, r = l + this.panelWidth, b = t + this.panelHeight;
		graphics.fill(l + 1, t, r - 1, b, 0xFF000000);
		graphics.fill(l, t + 1, r, b - 1, 0xFF000000);
		graphics.fill(l + 1, t + 1, r - 1, b - 1, 0xFFC6C6C6);
		graphics.fill(l + 1, t + 1, r - 2, t + 3, 0xFFFFFFFF);
		graphics.fill(l + 1, t + 1, l + 3, b - 2, 0xFFFFFFFF);
		graphics.fill(l + 3, b - 3, r - 1, b - 1, 0xFF555555);
		graphics.fill(r - 3, t + 3, r - 1, b - 1, 0xFF555555);

		// Inset content area
		int cl = this.contentX - 4, ct = this.contentY - 4, cr = this.left + this.panelWidth - PAD, cb = this.top + this.panelHeight - PAD;
		graphics.fill(cl, ct, cr, cb, 0xFFFFFFFF);
		graphics.fill(cl, ct, cr - 1, cb - 1, 0xFF373737);
		graphics.fill(cl + 1, ct + 1, cr - 1, cb - 1, 0xFFDCD6C8);
	}

	private void drawTabs(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int x = this.left + PAD;
		int end = Math.min(this.tabs.size(), this.tabScroll + visibleTabs());
		for (int i = this.tabScroll; i < end; i++) {
			GuideTab tab = this.tabs.get(i);
			int y = this.top + HEADER + (i - this.tabScroll) * TAB_HEIGHT;
			boolean hovered = mouseX >= x && mouseX < x + TAB_WIDTH && mouseY >= y && mouseY < y + TAB_HEIGHT - 2;
			boolean locked = isLocked(tab);
			int face = i == this.selected ? 0xFFDCD6C8 : hovered ? 0xFFB4B4B4 : 0xFF9C9C9C;
			graphics.fill(x, y, x + TAB_WIDTH, y + TAB_HEIGHT - 2, 0xFF373737);
			graphics.fill(x + 1, y + 1, x + TAB_WIDTH - 1, y + TAB_HEIGHT - 3, face);

			graphics.item(tab.icon(), x + 3, y + 2);
			int textWidth = TAB_WIDTH - 22 - 12;
			// Long titles are cut with "..." instead of wrapping (wrapping dropped whole words).
			Component full = styled(tab.title());
			FormattedCharSequence title = this.font.width(full) <= textWidth ? full.getVisualOrderText()
				: Language.getInstance().getVisualOrder(FormattedText.composite(
					this.font.substrByWidth(full, textWidth - this.font.width(styled(Component.literal("...")))),
					styled(Component.literal("..."))));
			graphics.text(this.font, title, x + 22, y + 6, locked ? COLOR_LOCKED : COLOR_TEXT, false);

			int markX = x + TAB_WIDTH - 11;
			if (locked) {
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, LOCK_SPRITE, markX, y + 5, 8, 9);
			} else if (isComplete(tab)) {
				graphics.text(this.font, "✔", markX, y + 6, COLOR_CHECK, false);
			}
		}
		// Little arrows when there are more tabs than fit
		if (this.tabScroll > 0) {
			graphics.centeredText(this.font, "▲", x + TAB_WIDTH / 2, this.top + HEADER - 9, COLOR_TEXT);
		}
		if (end < this.tabs.size()) {
			graphics.centeredText(this.font, "▼", x + TAB_WIDTH / 2, this.top + this.panelHeight - PAD - 2, COLOR_TEXT);
		}
	}

	private void drawContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int x0 = this.contentX, y0 = this.contentY - this.contentScroll;
		int clipBottom = this.contentY + this.contentHeightVisible;
		graphics.enableScissor(this.contentX - 3, this.contentY - 3, this.contentX + this.contentWidth + 3, clipBottom + 2);
		ItemStack hoveredStack = ItemStack.EMPTY;
		for (Placed p : this.placed) {
			switch (p) {
				case Line line -> graphics.text(this.font, line.text(), x0 + line.x(), y0 + line.y(), line.color(), false);
				case Arrow arrow -> graphics.text(this.font, "→", x0 + arrow.x(), y0 + arrow.y(), COLOR_TEXT, false);
				case Slot slot -> {
					int sx = x0 + slot.x(), sy = y0 + slot.y();
					graphics.fill(sx, sy, sx + 18, sy + 18, 0xFFFFFFFF);
					graphics.fill(sx, sy, sx + 17, sy + 17, 0xFF373737);
					graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, slot.result() ? 0xFFA8A8A8 : 0xFF8B8B8B);
					if (!slot.stack().isEmpty()) {
						graphics.item(slot.stack(), sx + 1, sy + 1);
						if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18
							&& mouseY >= this.contentY && mouseY < clipBottom) {
							hoveredStack = slot.stack();
						}
					}
				}
			}
		}
		graphics.disableScissor();

		// Scrollbar
		if (maxContentScroll() > 0) {
			int trackX = this.contentX + this.contentWidth + 4;
			int trackTop = this.contentY - 2, trackBottom = clipBottom;
			int trackHeight = trackBottom - trackTop;
			int thumb = Math.max(12, trackHeight * this.contentHeightVisible / this.contentHeight);
			int thumbY = trackTop + (trackHeight - thumb) * this.contentScroll / maxContentScroll();
			graphics.fill(trackX, trackTop, trackX + 3, trackBottom, 0xFF8B8B8B);
			graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumb, 0xFF373737);
		}

		if (!hoveredStack.isEmpty()) {
			graphics.setTooltipForNextFrame(this.font, hoveredStack, mouseX, mouseY);
		}
	}
}
