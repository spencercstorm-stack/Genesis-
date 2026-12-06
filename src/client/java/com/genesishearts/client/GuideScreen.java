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
 * The Genesis Hearts+ progress screen: live heart status and tool-age progress, with a button to the wiki for
 * everything else. Tabs come from JSON files (see {@link GuideLoader}); this class only lays them out and draws them.
 */
public class GuideScreen extends Screen {
	private static final Identifier LOCK_SPRITE = GenesisHearts.id("guide/locked");
	/** Inter, bundled in assets/genesis_hearts/font; used when the Clean font option is on. */
	private static final FontDescription READABLE_FONT = new FontDescription.Resource(GenesisHearts.id("readable"));
	private static final FontDescription READABLE_BOLD_FONT = new FontDescription.Resource(GenesisHearts.id("readable_bold"));

	private static final java.net.URI WIKI = java.net.URI.create("https://github.com/spencercstorm-stack/Genesis-/wiki");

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

	private sealed interface Placed permits Line, Slot, Arrow, ToolCard, ToolDone, HeartStatus, CodexSummary, CodexRow {}

	/** The graphical heart status (stat boxes and a row per group of hearts). */
	private record HeartStatus(int y) implements Placed {}

	/** A Tools age with its three progress bars. */
	private record ToolCard(com.genesishearts.agelock.ToolAge age, int x, int y, boolean active) implements Placed {}

	/** A one-line row for an unlocked Tools age. */
	private record ToolDone(com.genesishearts.agelock.ToolAge age, int x, int y) implements Placed {}

	private record Line(FormattedCharSequence text, int x, int y, int color) implements Placed {}

	private record Slot(ItemStack stack, int x, int y, boolean result) implements Placed {}

	private record Arrow(int x, int y) implements Placed {}

	/** Arcane Points and how much of the Codex is learned, with a bar. */
	private record CodexSummary(int y, int points, int known, int total) implements Placed {}

	/** One learned enchantment: name, pips for how far it's learned, and the level. */
	private record CodexRow(Component name, int learned, int max, int y, boolean shaded) implements Placed {}

	private static final Identifier POINT_SPRITE = GenesisHearts.id("enchanter/point");
	private static final int COLOR_PURPLE = 0xFF7A3FA0, PIP_ON = 0xFF9B59D0, PIP_OFF = 0xFFAAA59B;
	private static final int CODEX_SUMMARY_HEIGHT = 26, CODEX_ROW = 11;
	private static final List<String> SECTION_ORDER = List.of("weapon", "tool", "armor", "bow", "crossbow", "trident", "mace",
		"fishing", "other", "general");
	private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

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
		// Everything that isn't live progress lives on the wiki now.
		this.addRenderableWidget(Button.builder(Component.translatable("guide.genesis_hearts.wiki"),
				net.minecraft.client.gui.screens.ConfirmLinkScreen.confirmLink(this, WIKI))
			.bounds(this.left + this.panelWidth - PAD - 96 - 4 - 50, this.top + 4, 50, 14)
			.tooltip(Tooltip.create(Component.translatable("guide.genesis_hearts.wiki.tooltip")))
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
				case GuideTab.Status ignored -> {
					this.placed.add(new HeartStatus(y));
					y += HeartStatusRenderer.HEIGHT + 4;
				}
				case GuideTab.ToolProgress ignored -> y = placeToolProgress(y);
				case GuideTab.Codex ignored -> y = placeCodex(y);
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

	/** Unlocked ages as one-line rows, then a card with three bars for each age still to earn (the first highlighted). */
	private int placeToolProgress(int y) {
		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return y;
		}
		com.genesishearts.agelock.ToolAge current = ToolProgressRenderer.current(player);
		boolean anyDone = false;
		for (com.genesishearts.agelock.ToolAge age : com.genesishearts.agelock.ToolAge.values()) {
			if (com.genesishearts.agelock.ToolAges.isDone(player, age)) {
				this.placed.add(new ToolDone(age, 0, y));
				y += ToolProgressRenderer.DONE_HEIGHT;
				anyDone = true;
			}
		}
		if (anyDone) {
			y += 3;
		}
		for (com.genesishearts.agelock.ToolAge age : com.genesishearts.agelock.ToolAge.values()) {
			if (!com.genesishearts.agelock.ToolAges.isDone(player, age)) {
				y += 2; // room for the highlight border
				this.placed.add(new ToolCard(age, 0, y, age == current));
				y += ToolProgressRenderer.CARD_HEIGHT + 4;
			}
		}
		return y + 2;
	}

	/** Points and progress, then every learned enchantment grouped like the enchanting table, then what's left to find. */
	private int placeCodex(int y) {
		LocalPlayer player = this.minecraft.player;
		if (player == null || this.minecraft.level == null) {
			return y;
		}
		java.util.Map<String, Integer> learned = com.genesishearts.enchanting.Codex.learned(player);
		List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> all = new ArrayList<>();
		this.minecraft.level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).listElements()
			.filter(e -> !com.genesishearts.enchanting.Codex.isCurse(e))
			.forEach(all::add);
		all.sort(java.util.Comparator.<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>>comparingInt(
				e -> SECTION_ORDER.indexOf(com.genesishearts.enchanting.Codex.section(e)))
			.thenComparing(e -> e.value().description().getString()));
		int known = 0;
		for (var e : all) {
			if (learned.getOrDefault(com.genesishearts.enchanting.Codex.id(e), 0) > 0) {
				known++;
			}
		}
		this.placed.add(new CodexSummary(y, com.genesishearts.enchanting.Codex.points(player), known, all.size()));
		y += CODEX_SUMMARY_HEIGHT + 4;
		if (known == 0) {
			return addText(Component.translatable("guide.genesis_hearts.codex.none"), y, COLOR_LOCKED) + 4;
		}
		String last = null;
		int index = 0;
		for (var e : all) {
			int level = learned.getOrDefault(com.genesishearts.enchanting.Codex.id(e), 0);
			if (level <= 0) {
				continue;
			}
			String section = com.genesishearts.enchanting.Codex.section(e);
			if (!section.equals(last)) {
				if (last != null) {
					y += 3;
				}
				Component head = Component.translatable("enchanter.genesis_hearts.section." + section).withStyle(ChatFormatting.BOLD);
				this.placed.add(new Line(forceFont(styled(head).getVisualOrderText()), 0, y, COLOR_LOCKED));
				y += 10;
				last = section;
			}
			this.placed.add(new CodexRow(e.value().description(), level, e.value().getMaxLevel(), y, index++ % 2 == 0));
			y += CODEX_ROW;
		}
		y += 5;
		int basicsKnown = 0;
		for (String id : com.genesishearts.enchanting.Codex.BASICS) {
			if (learned.getOrDefault(id, 0) > 0) {
				basicsKnown++;
			}
		}
		int basics = com.genesishearts.enchanting.Codex.BASICS.size();
		y = addText(basicsKnown >= basics
			? Component.translatable("guide.genesis_hearts.codex.research_done")
			: Component.translatable("guide.genesis_hearts.codex.research", basicsKnown, basics,
				com.genesishearts.enchanting.Codex.researchCost(player)), y, COLOR_TEXT);
		if (known < all.size()) {
			y = addText(Component.translatable("guide.genesis_hearts.codex.left", all.size() - known), y, COLOR_LOCKED);
		}
		return y + 4;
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

	/** A sunken box: Arcane Points on the left, "N of M learned" on the right, and a bar under them. */
	private void drawCodexSummary(GuiGraphicsExtractor g, CodexSummary s, int x, int y) {
		int w = this.contentWidth - 2;
		g.fill(x, y, x + w, y + CODEX_SUMMARY_HEIGHT, 0xFF8B8B8B);
		g.fill(x + 1, y + 1, x + w, y + CODEX_SUMMARY_HEIGHT, 0xFFFFFFFF);
		g.fill(x + 1, y + 1, x + w - 1, y + CODEX_SUMMARY_HEIGHT - 1, 0xFFE8E2D6);
		g.blitSprite(RenderPipelines.GUI_TEXTURED, POINT_SPRITE, x + 5, y + 5, 7, 7);
		Component pts = styled(Component.translatable("enchanter.genesis_hearts.points", s.points()).withStyle(ChatFormatting.BOLD));
		g.text(this.font, pts, x + 15, y + 5, COLOR_PURPLE, false);
		Component learned = styled(Component.translatable("guide.genesis_hearts.codex.learned", s.known(), s.total()));
		g.text(this.font, learned, x + w - 5 - this.font.width(learned), y + 5, COLOR_TEXT, false);
		int bx = x + 5, bw = w - 10, by = y + 17;
		g.fill(bx, by, bx + bw, by + 5, 0xFF373737);
		g.fill(bx + 1, by + 1, bx + bw - 1, by + 4, 0xFF787878);
		if (s.total() > 0) {
			g.fill(bx + 1, by + 1, bx + 1 + Math.round((bw - 2) * s.known() / (float) s.total()), by + 4, PIP_ON);
		}
	}

	/** Name on the left; pips (purple = learned) and the level (or MAX) on the right. */
	private void drawCodexRow(GuiGraphicsExtractor g, CodexRow row, int x, int y, int mouseX, int mouseY) {
		boolean maxed = row.learned() >= row.max();
		// stripes (and a highlight under the mouse) so the eye can follow a row across to its level
		boolean hover = mouseX >= x && mouseX < x + this.contentWidth && mouseY >= y - 1 && mouseY < y + CODEX_ROW - 1
			&& mouseY >= this.contentY && mouseY < this.contentY + this.contentHeightVisible;
		if (hover || row.shaded()) {
			g.fill(x, y - 1, x + this.contentWidth - 1, y + CODEX_ROW - 1, hover ? 0xFFECE2F6 : 0xFFCCC5B5);
		}
		g.text(this.font, styled(row.name()), x + 6, y + 1, COLOR_TEXT, false);
		int right = x + this.contentWidth - 4;
		Component level = styled(maxed
			? Component.translatable("enchanter.genesis_hearts.max").withStyle(ChatFormatting.BOLD)
			: Component.literal(row.learned() < ROMAN.length ? ROMAN[row.learned()] : String.valueOf(row.learned())).withStyle(ChatFormatting.BOLD));
		g.text(this.font, level, right - this.font.width(level), y + 1, maxed ? COLOR_CHECK : COLOR_PURPLE, false);
		int pips = Math.min(row.max(), 10);
		int px = right - 30 - pips * 5;
		for (int i = 0; i < pips; i++) {
			g.fill(px + i * 5, y + 2, px + i * 5 + 4, y + 7, 0xFF3C3C3C);
			g.fill(px + i * 5 + 1, y + 3, px + i * 5 + 3, y + 6, i < row.learned() ? PIP_ON : PIP_OFF);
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
				case ToolCard card -> {
					if (this.minecraft.player != null) {
						ToolProgressRenderer.drawCard(graphics, this.font, this::styled, this.minecraft.player, card.age(),
							x0 + card.x() + 2, y0 + card.y(), this.contentWidth - 4, card.active(), 0xFFDCD6C8);
					}
				}
				case HeartStatus status -> {
					if (this.minecraft.player != null) {
						HeartStatusRenderer.draw(graphics, this.font, this::styled, this.minecraft.player, x0 + 2, y0 + status.y(), this.contentWidth - 4);
					}
				}
				case CodexSummary s -> drawCodexSummary(graphics, s, x0, y0 + s.y());
				case CodexRow row -> drawCodexRow(graphics, row, x0, y0 + row.y(), mouseX, mouseY);
				case ToolDone done -> ToolProgressRenderer.drawDone(graphics, this.font, this::styled, done.age(),
					x0 + done.x(), y0 + done.y(), this.contentWidth);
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
