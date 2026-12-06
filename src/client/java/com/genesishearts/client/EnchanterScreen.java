package com.genesishearts.client;

import com.genesishearts.GenesisHearts;
import com.genesishearts.enchanting.Codex;
import com.genesishearts.enchanting.EnchanterMenu;
import com.genesishearts.enchanting.EnchanterNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * The reworked enchanting table: put gear in and tick the enchantments you've learned (free), spend Arcane Points to
 * learn higher levels, read enchanted books into your Codex, and turn lapis and amethyst into points.
 */
public class EnchanterScreen extends AbstractContainerScreen<EnchanterMenu> {
	private static final int W = 330, H = 236;
	private static final int LIST_X = 92, LIST_Y = 18, LIST_W = 230, LIST_H = 120;
	private static final int ROW = 14, HEAD = 10;
	private static final List<String> SECTION_ORDER = List.of("weapon", "tool", "armor", "bow", "crossbow", "trident", "mace",
		"fishing", "other", "general");

	private static final int TEXT = 0xFF404040, GREY = 0xFF808080, PURPLE = 0xFF7A3FA0, GREEN = 0xFF2E7D32, WHITE = 0xFFFFFFFF;
	private static final int PIP_ON = 0xFF9B59D0, PIP_OFF = 0xFFAAA59B;
	private static final Identifier POINT = GenesisHearts.id("enchanter/point");
	private static final Identifier CHECK = GenesisHearts.id("enchanter/check");
	private static final Identifier CROSS = GenesisHearts.id("enchanter/cross");
	private static final Identifier LOCK = GenesisHearts.id("enchanter/lock");
	private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button");
	private static final Identifier BUTTON_HOVER = Identifier.withDefaultNamespace("widget/button_highlighted");
	private static final Identifier BUTTON_OFF = Identifier.withDefaultNamespace("widget/button_disabled");
	private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

	/** A heading or an enchantment row of the list. */
	private record Entry(String section, Holder<Enchantment> enchantment) {
	}

	/** A clickable area found while drawing this frame. */
	private record Hit(int x, int y, int w, int h, Runnable action) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private final List<Entry> rows = new ArrayList<>();
	private final Map<Holder<Enchantment>, Integer> chosen = new LinkedHashMap<>();
	private final List<Hit> hits = new ArrayList<>();
	private ItemStack shown = ItemStack.EMPTY;
	private int scroll;
	private String gift = Codex.GIFTS.getFirst();
	private Map<String, Integer> lastLearned;
	private Component unlocked;
	private long unlockedUntil;
	private Component tooltip;

	public EnchanterScreen(EnchanterMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, W, H);
		this.inventoryLabelY = 143;
	}

	// ---- state ---------------------------------------------------------------------------------------------------

	private ItemStack item() {
		return this.menu.item();
	}

	private boolean isGear(ItemStack stack) {
		return !stack.isEmpty() && !stack.is(Items.ENCHANTED_BOOK);
	}

	/** Rebuilds the list when a different item (or the same item with new enchantments) is in the slot. */
	private void refresh() {
		ItemStack stack = item();
		if (ItemStack.matches(stack, this.shown)) {
			return;
		}
		this.shown = stack.copy();
		this.rows.clear();
		this.chosen.clear();
		this.scroll = 0;
		if (!isGear(stack) || this.minecraft.level == null) {
			return;
		}
		List<Holder<Enchantment>> list = new ArrayList<>();
		this.minecraft.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
			.filter(e -> !Codex.isCurse(e) && e.value().isSupportedItem(stack))
			.forEach(list::add);
		list.sort(Comparator.<Holder<Enchantment>>comparingInt(e -> SECTION_ORDER.indexOf(Codex.section(e)))
			.thenComparing(e -> e.value().description().getString()));
		String last = null;
		for (Holder<Enchantment> e : list) {
			String section = Codex.section(e);
			if (!section.equals(last)) {
				this.rows.add(new Entry(section, null));
				last = section;
			}
			this.rows.add(new Entry(section, e));
		}
		ItemEnchantments current = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		for (Holder<Enchantment> e : current.keySet()) {
			if (!Codex.isCurse(e)) {
				this.chosen.put(e, current.getLevel(e));
			}
		}
	}

	private int learned(Holder<Enchantment> e) {
		return this.minecraft.player == null ? 0 : Codex.learned(this.minecraft.player, e);
	}

	private int points() {
		return this.minecraft.player == null ? 0 : Codex.points(this.minecraft.player);
	}

	private int existing(Holder<Enchantment> e) {
		return this.shown.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(e);
	}

	/** Levels that may be put on this item: up to what you've learned and the library allows, plus what's already on it. */
	private List<Integer> allowedLevels(Holder<Enchantment> e) {
		int top = Math.min(Math.min(learned(e), e.value().getMaxLevel()), Codex.maxLevelFor(this.menu.shelves()));
		List<Integer> levels = new ArrayList<>();
		for (int i = 1; i <= top; i++) {
			levels.add(i);
		}
		int had = existing(e);
		if (had > top) {
			levels.add(had);
		}
		return levels;
	}

	/** The ticked enchantment this one can't go with, or null. */
	private Holder<Enchantment> blockedBy(Holder<Enchantment> e) {
		for (Holder<Enchantment> other : this.chosen.keySet()) {
			if (!other.equals(e) && !Enchantment.areCompatible(e, other)) {
				return other;
			}
		}
		return null;
	}

	private boolean changed() {
		Map<Holder<Enchantment>, Integer> now = new HashMap<>();
		ItemEnchantments current = this.shown.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		for (Holder<Enchantment> e : current.keySet()) {
			if (!Codex.isCurse(e)) {
				now.put(e, current.getLevel(e));
			}
		}
		return !now.equals(new HashMap<>(this.chosen));
	}

	// ---- drawing -------------------------------------------------------------------------------------------------

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractBackground(g, mouseX, mouseY, a);
		refresh();
		watchCodex();
		this.hits.clear();
		this.tooltip = null;
		int l = this.leftPos, t = this.topPos;
		panel(g, l, t, W, H);

		// points, top right
		String pts = String.valueOf(points());
		Component label = Component.translatable("enchanter.genesis_hearts.points", pts);
		int lw = this.font.width(label);
		g.text(this.font, label, l + W - 8 - lw, t + 6, PURPLE, false);
		g.blitSprite(RenderPipelines.GUI_TEXTURED, POINT, l + W - 8 - lw - 10, t + 6, 7, 7);

		drawLeftColumn(g, l, t, mouseX, mouseY);
		drawList(g, l, t, mouseX, mouseY);
		drawInventorySlots(g, l, t);
		drawApply(g, l, t, mouseX, mouseY);
	}

	private boolean showingUnlocked() {
		return this.unlocked != null && net.minecraft.util.Util.getMillis() <= this.unlockedUntil;
	}

	/** Watches the Codex: anything newly learned while the table is open (research, gift, a book) pops up. */
	private void watchCodex() {
		Map<String, Integer> now = Codex.learned(this.minecraft.player);
		if (this.lastLearned == null) {
			this.lastLearned = now;
		} else if (now != this.lastLearned) {
			for (Map.Entry<String, Integer> e : now.entrySet()) {
				if (e.getValue() > 0 && this.lastLearned.getOrDefault(e.getKey(), 0) == 0) {
					this.unlocked = Codex.byId(this.minecraft.level, e.getKey()).map(h -> h.value().description())
						.orElse(Component.literal(e.getKey()));
					this.unlockedUntil = net.minecraft.util.Util.getMillis() + 4000;
				}
			}
			this.lastLearned = now;
		}
	}

	/** The popup, drawn in place of the list contents (text drawn earlier would show through a box on top). */
	private void drawUnlocked(GuiGraphicsExtractor g, int x0, int y0) {
		Component name = this.unlocked.copy().withStyle(s -> s.withBold(true));
		Component title = Component.translatable("enchanter.genesis_hearts.unlocked");
		Component sub = Component.translatable("enchanter.genesis_hearts.unlocked_sub");
		int textW = Math.max(Math.max(this.font.width(title), this.font.width(name)), Math.round(this.font.width(sub) * 0.75F));
		int bw = Math.min(LIST_W - 8, textW + 40), bh = 46;
		int x = x0 + (LIST_W - bw) / 2, y = y0 + (LIST_H - bh) / 2;
		g.fill(x - 1, y - 1, x + bw + 1, y + bh + 1, 0xFF2A1640);
		g.fill(x, y, x + bw, y + bh, PIP_ON);
		g.fill(x + 2, y + 2, x + bw - 2, y + bh - 2, 0xFFF7F1FC);
		g.item(new ItemStack(Items.ENCHANTED_BOOK), x + 8, y + (bh - 16) / 2);
		int tx = x + 30;
		g.text(this.font, title, tx, y + 9, GREEN, false);
		g.text(this.font, name, tx, y + 21, PURPLE, false);
		small(g, sub, tx, y + 33, GREY, false, false, 0);
	}

	private void drawLeftColumn(GuiGraphicsExtractor g, int l, int t, int mx, int my) {
		// sunken box with the item slot, its name and the bookshelf count
		inset(g, l + 8, t + 17, l + 86, t + 79, 0xFF8B8B8B);
		slot(g, l + EnchanterMenu.ITEM_X - 3, t + EnchanterMenu.ITEM_Y - 3, 22);
		ItemStack stack = item();
		Component name = stack.isEmpty() ? Component.translatable("enchanter.genesis_hearts.empty") : stack.getHoverName();
		small(g, name, l + 47, t + 45, stack.isEmpty() ? 0xFFC8C8C8 : WHITE, true, !stack.isEmpty(), 74);
		// the library: shelves around the table set the highest level you can put on
		int shelves = this.menu.shelves();
		int top = Codex.maxLevelFor(shelves);
		int next = Codex.nextTier(shelves);
		g.pose().pushMatrix();
		g.pose().translate(l + 11, t + 52);
		g.pose().scale(0.625F, 0.625F);
		g.item(new ItemStack(Items.BOOKSHELF), 0, 0);
		g.pose().popMatrix();
		small(g, Component.translatable("enchanter.genesis_hearts.library", shelves), l + 24, t + 52, WHITE, false, true, 0);
		small(g, Component.translatable("enchanter.genesis_hearts.library_max", roman(top)), l + 24, t + 58, 0xFF78E678, false, true, 0);
		g.fill(l + 11, t + 65, l + 82, t + 69, 0xFF373737);
		g.fill(l + 12, t + 66, l + 81, t + 68, 0xFF5A5A5A);
		if (next < 0) {
			g.fill(l + 12, t + 66, l + 81, t + 68, 0xFF78C85A);
		} else {
			int lo = Codex.SHELF_TIERS[top - 1];
			g.fill(l + 12, t + 66, l + 12 + Math.round(69F * (shelves - lo) / (next - lo)), t + 68, PIP_ON);
			small(g, Component.translatable("enchanter.genesis_hearts.library_next", next - shelves, roman(top + 1)), l + 47, t + 71,
				0xFFE6E6E6, true, true, 0);
		}
		if (mx >= l + 9 && mx < l + 85 && my >= t + 50 && my < t + 78 && this.hoveredSlot == null) {
			this.tooltip = Component.translatable("enchanter.genesis_hearts.tip.library");
		}

		// turn in lapis / amethyst
		g.text(this.font, Component.translatable("enchanter.genesis_hearts.turn_in"), l + 8, t + 84, TEXT, false);
		slot(g, l + EnchanterMenu.TURN_IN_X - 1, t + EnchanterMenu.TURN_IN_Y - 1, 18);
		ItemStack turnIn = this.menu.turnIn();
		int value = Codex.turnInValue(turnIn) * turnIn.getCount();
		if (value > 0) {
			String v = "= +" + value;
			g.text(this.font, v, l + 30, t + 99, PURPLE, false);
			g.blitSprite(RenderPipelines.GUI_TEXTURED, POINT, l + 32 + this.font.width(v), t + 99, 7, 7);
		} else {
			small(g, Component.translatable("enchanter.genesis_hearts.lapis_value"), l + 30, t + 96, GREY, false, false, 0);
			small(g, Component.translatable("enchanter.genesis_hearts.amethyst_value"), l + 30, t + 102, GREY, false, false, 0);
		}
		button(g, l + 8, t + 116, 78, 16, Component.translatable("enchanter.genesis_hearts.convert"), value > 0, mx, my,
			() -> send(EnchanterNetwork.CONVERT, ""));
	}

	private void drawList(GuiGraphicsExtractor g, int l, int t, int mx, int my) {
		int x0 = l + LIST_X, y0 = t + LIST_Y;
		g.fill(x0 - 1, y0 - 1, x0 + LIST_W + 1, y0 + LIST_H + 1, 0xFF373737);
		g.fill(x0, y0, x0 + LIST_W + 1, y0 + LIST_H + 1, WHITE);
		g.fill(x0, y0, x0 + LIST_W, y0 + LIST_H, 0xFF8B8B8B);
		g.fill(x0 + 1, y0 + 1, x0 + LIST_W - 1, y0 + LIST_H - 1, 0xFFE1DCD2);
		ItemStack stack = item();
		int cx = x0 + LIST_W / 2;
		if (showingUnlocked()) {
			drawUnlocked(g, x0, y0);
			return;
		}
		if (stack.isEmpty() && !Codex.giftTaken(this.minecraft.player)) {
			drawGift(g, x0, y0, mx, my);
			return;
		}
		if (stack.is(Items.BOOK)) {
			drawResearch(g, x0, y0);
			return;
		}
		if (stack.isEmpty()) {
			g.item(new ItemStack(Items.BOOK), cx - 8, y0 + 22);
			centered(g, Component.translatable("enchanter.genesis_hearts.put_in_1"), cx, y0 + 44, TEXT);
			centered(g, Component.translatable("enchanter.genesis_hearts.put_in_2"), cx, y0 + 54, TEXT);
			int total = (int) this.minecraft.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
				.filter(e -> !Codex.isCurse(e)).count();
			int known = (int) Codex.learned(this.minecraft.player).values().stream().filter(v -> v > 0).count();
			centered(g, Component.translatable("enchanter.genesis_hearts.codex", known, total).withStyle(s -> s.withBold(true)), cx, y0 + 74, PURPLE);
			int bx = x0 + 30, bw = LIST_W - 60;
			g.fill(bx, y0 + 86, bx + bw, y0 + 94, 0xFF373737);
			g.fill(bx + 1, y0 + 87, bx + bw - 1, y0 + 93, 0xFF787878);
			if (total > 0) {
				g.fill(bx + 1, y0 + 87, bx + 1 + Math.round((bw - 2) * known / (float) total), y0 + 93, PIP_ON);
			}
			return;
		}
		if (stack.is(Items.ENCHANTED_BOOK)) {
			drawBook(g, stack, cx, y0, mx, my);
			return;
		}
		// the enchantments for this item
		int content = contentHeight();
		this.scroll = Mth.clamp(this.scroll, 0, Math.max(0, content - (LIST_H - 6)));
		g.enableScissor(x0 + 1, y0 + 1, x0 + LIST_W - 8, y0 + LIST_H - 1);
		int y = y0 + 3 - this.scroll;
		for (Entry entry : this.rows) {
			if (entry.enchantment() == null) {
				if (y + HEAD > y0 && y < y0 + LIST_H) {
					Component head = Component.translatable("enchanter.genesis_hearts.section." + entry.section()).withStyle(s -> s.withBold(true));
					small(g, head, x0 + 4, y + 1, GREY, false, false, 0);
					int hw = Math.round(this.font.width(head) * 0.75F);
					g.fill(x0 + 7 + hw, y + 4, x0 + LIST_W - 12, y + 5, 0xFFBEB8AC);
				}
				y += HEAD;
				continue;
			}
			if (y + ROW > y0 && y < y0 + LIST_H) {
				drawRow(g, entry.enchantment(), x0, y, mx, my, my >= y0 && my < y0 + LIST_H);
			}
			y += ROW;
		}
		g.disableScissor();
		// scrollbar
		int track = LIST_H - 4;
		g.fill(x0 + LIST_W - 7, y0 + 2, x0 + LIST_W - 2, y0 + LIST_H - 2, 0xFFA09C94);
		if (content > LIST_H - 6) {
			int thumb = Math.max(12, track * (LIST_H - 6) / content);
			int ty = y0 + 2 + (track - thumb) * this.scroll / Math.max(1, content - (LIST_H - 6));
			g.fill(x0 + LIST_W - 7, ty, x0 + LIST_W - 2, ty + thumb, 0xFF646464);
			g.fill(x0 + LIST_W - 7, ty, x0 + LIST_W - 3, ty + thumb - 1, 0xFFC8C8C8);
		}
	}

	private void drawRow(GuiGraphicsExtractor g, Holder<Enchantment> e, int x0, int y, int mx, int my, boolean mouseInList) {
		int learned = learned(e);
		int max = e.value().getMaxLevel();
		boolean locked = learned == 0 && existing(e) == 0;
		boolean checked = this.chosen.containsKey(e);
		Holder<Enchantment> blocker = checked ? null : blockedBy(e);
		int bx = x0 + 4;
		if (checked) {
			g.fill(x0 + 1, y - 1, x0 + LIST_W - 9, y + ROW - 2, 0xFFECE2F6);
		}
		boolean rowHover = mouseInList && mx >= x0 && mx < x0 + LIST_W - 8 && my >= y - 1 && my < y + ROW - 1;
		// checkbox
		if (locked) {
			g.blitSprite(RenderPipelines.GUI_TEXTURED, LOCK, bx + 2, y + 2, 5, 8);
			if (rowHover) {
				this.tooltip = Component.translatable(Codex.isTreasure(e) ? "enchanter.genesis_hearts.tip.treasure" : "enchanter.genesis_hearts.tip.locked");
			}
		} else {
			g.fill(bx, y + 2, bx + 9, y + 11, 0xFF373737);
			g.fill(bx + 1, y + 3, bx + 8, y + 10, blocker != null ? 0xFFCDC8BE : 0xFFFAFAFA);
			if (checked) {
				g.blitSprite(RenderPipelines.GUI_TEXTURED, CHECK, bx + 1, y + 4, 7, 6);
			} else if (blocker != null) {
				g.blitSprite(RenderPipelines.GUI_TEXTURED, CROSS, bx + 2, y + 4, 5, 5);
				if (rowHover) {
					this.tooltip = Component.translatable("enchanter.genesis_hearts.tip.blocked", blocker.value().description());
				}
			}
			if (blocker == null && mouseInList) {
				this.hits.add(new Hit(bx - 1, y, 13 + this.font.width(e.value().description()) + 2, ROW - 2, () -> toggle(e)));
			}
		}
		// name
		int color = locked || blocker != null ? GREY : checked ? PURPLE : TEXT;
		Component name = e.value().description().copy().withStyle(s -> s.withBold(checked));
		g.text(this.font, name, x0 + 17, y + 3, color, false);
		// pips: how far you've learned it
		if (!locked) {
			int px = x0 + 122;
			for (int i = 0; i < max && i < 10; i++) {
				g.fill(px + i * 5, y + 4, px + i * 5 + 4, y + 9, 0xFF3C3C3C);
				g.fill(px + i * 5 + 1, y + 5, px + i * 5 + 3, y + 8, i < learned ? PIP_ON : PIP_OFF);
			}
		}
		// level to apply
		if (checked) {
			int level = this.chosen.get(e);
			int sx = x0 + 152;
			g.text(this.font, "<", sx, y + 3, GREY, false);
			Component lv = Component.literal(roman(level)).withStyle(s -> s.withBold(true));
			g.text(this.font, lv, sx + 15 - this.font.width(lv) / 2, y + 3, PURPLE, false);
			g.text(this.font, ">", sx + 25, y + 3, GREY, false);
			if (mouseInList) {
				this.hits.add(new Hit(sx - 2, y, 9, ROW - 2, () -> stepLevel(e, -1)));
				this.hits.add(new Hit(sx + 23, y, 9, ROW - 2, () -> stepLevel(e, 1)));
			}
		}
		// upgrade / status
		int right = x0 + LIST_W - 11;
		if (locked) {
			Component msg = Component.translatable(Codex.isTreasure(e) ? "enchanter.genesis_hearts.treasure" : "enchanter.genesis_hearts.find_book");
			small(g, msg, right - this.font.width(msg) * 0.75F, y + 4, GREY, false, false, 0);
		} else if (learned >= max) {
			Component maxed = Component.translatable("enchanter.genesis_hearts.max").withStyle(s -> s.withBold(true));
			g.text(this.font, maxed, right - this.font.width(maxed), y + 3, GREEN, false);
		} else if (learned > 0) {
			int cost = Codex.cost(max, learned + 1);
			boolean afford = points() >= cost;
			int ux = x0 + LIST_W - 40;
			String label = "+" + cost;
			Hit hit = button(g, ux, y + 1, 29, 11, null, afford, mx, my, () -> send(EnchanterNetwork.UPGRADE, Codex.id(e)), label);
			if (hit.contains(mx, my) && mouseInList) {
				this.tooltip = Component.translatable("enchanter.genesis_hearts.tip.upgrade", e.value().description(), roman(learned + 1), cost);
			}
		}
	}

	private void drawBook(GuiGraphicsExtractor g, ItemStack book, int cx, int y0, int mx, int my) {
		ItemEnchantments stored = book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
		g.item(book, cx - 8, y0 + 12);
		if (stored.isEmpty()) {
			centered(g, Component.translatable("enchanter.genesis_hearts.book_empty"), cx, y0 + 40, GREY);
			return;
		}
		List<Holder<Enchantment>> fresh = new ArrayList<>();
		int dupes = 0;
		for (Holder<Enchantment> e : stored.keySet()) {
			if (learned(e) == 0) {
				fresh.add(e);
			} else {
				dupes++;
			}
		}
		Holder<Enchantment> first = fresh.isEmpty() ? stored.keySet().iterator().next() : fresh.getFirst();
		Component title = first.value().description().copy().withStyle(s -> s.withBold(true));
		if (stored.size() > 1) {
			title = Component.translatable("enchanter.genesis_hearts.and_more", title, stored.size() - 1).withStyle(s -> s.withBold(true));
		}
		centered(g, title, cx, y0 + 34, PURPLE);
		Component button;
		if (!fresh.isEmpty()) {
			centered(g, Component.translatable("enchanter.genesis_hearts.new_book"), cx, y0 + 46, GREEN);
			smallCentered(g, Component.translatable("enchanter.genesis_hearts.learn_info_1", first.value().description()), cx, y0 + 60, TEXT);
			smallCentered(g, Component.translatable("enchanter.genesis_hearts.learn_info_2"), cx, y0 + 67, TEXT);
			button = Component.translatable("enchanter.genesis_hearts.learn");
		} else {
			centered(g, Component.translatable("enchanter.genesis_hearts.known_book"), cx, y0 + 46, GREY);
			smallCentered(g, Component.translatable("enchanter.genesis_hearts.convert_info_1"), cx, y0 + 60, TEXT);
			smallCentered(g, Component.translatable("enchanter.genesis_hearts.convert_info_2", Codex.DUPLICATE_BOOK_POINTS), cx, y0 + 67, TEXT);
			button = Component.translatable("enchanter.genesis_hearts.convert_points", dupes * Codex.DUPLICATE_BOOK_POINTS);
		}
		int bw = Math.max(70, this.font.width(button) + 20);
		button(g, cx - bw / 2, y0 + 82, bw, 18, button, true, mx, my, () -> send(EnchanterNetwork.LEARN, ""));
	}

	private static final Item[] GIFT_ICONS = {Items.DIAMOND_PICKAXE, Items.IRON_INGOT, Items.IRON_CHESTPLATE, Items.DIAMOND_SWORD, Items.BOW};

	/** The Novice gift: pick one of five enchantments for free, once. */
	private void drawGift(GuiGraphicsExtractor g, int x0, int y0, int mx, int my) {
		int cx = x0 + LIST_W / 2;
		centered(g, Component.translatable("enchanter.genesis_hearts.gift_title").withStyle(s -> s.withBold(true)), cx, y0 + 7, PURPLE);
		smallCentered(g, Component.translatable("enchanter.genesis_hearts.gift_pick"), cx, y0 + 20, TEXT);
		int tw = 44, gap = 1;
		int x = x0 + (LIST_W - (5 * tw + 4 * gap)) / 2;
		for (int i = 0; i < Codex.GIFTS.size(); i++) {
			String id = Codex.GIFTS.get(i);
			boolean sel = id.equals(this.gift);
			int ty = y0 + 32;
			g.fill(x, ty, x + tw, ty + 44, 0xFF373737);
			Hit hit = new Hit(x, ty, tw, 44, () -> this.gift = id);
			boolean hover = hit.contains(mx, my);
			g.fill(x + 1, ty + 1, x + tw - 1, ty + 43, sel ? 0xFFECE2F6 : hover ? 0xFFFFFFFF : 0xFFF5F2EC);
			if (sel) {
				g.fill(x, ty, x + tw, ty + 2, PIP_ON);
			}
			g.item(new ItemStack(GIFT_ICONS[i]), x + tw / 2 - 8, ty + 8);
			Component name = Codex.byId(this.minecraft.level, id).map(e -> e.value().description()).orElse(Component.literal(id));
			small(g, name, x + tw / 2.0F, ty + 30, sel ? PURPLE : TEXT, true, false, tw - 2);
			this.hits.add(hit);
			x += tw + gap;
		}
		smallCentered(g, Component.translatable("enchanter.genesis_hearts.gift_after_1"), cx, y0 + 86, GREY);
		smallCentered(g, Component.translatable("enchanter.genesis_hearts.gift_after_2"), cx, y0 + 93, GREY);
	}

	/** Research: the basic enchantments a plain book can give, ticked when already known. */
	private void drawResearch(GuiGraphicsExtractor g, int x0, int y0) {
		int x = x0 + 6, y = y0 + 4;
		Component head = Component.translatable("enchanter.genesis_hearts.research").withStyle(s -> s.withBold(true));
		g.text(this.font, head, x, y, PURPLE, false);
		small(g, Component.translatable("enchanter.genesis_hearts.research_sub"), x + this.font.width(head) + 5, y + 1.5F, GREY, false, false, 0);
		int known = 0;
		for (String id : Codex.BASICS) {
			if (Codex.learned(this.minecraft.player).getOrDefault(id, 0) > 0) {
				known++;
			}
		}
		small(g, Component.translatable("enchanter.genesis_hearts.research_can", known, Codex.BASICS.size()), x, y + 12, TEXT, false, false, 0);
		for (int i = 0; i < Codex.BASICS.size(); i++) {
			String id = Codex.BASICS.get(i);
			int cx = x + (i / 8) * 110, cy = y + 21 + (i % 8) * 8;
			Component name = Codex.byId(this.minecraft.level, id).map(e -> e.value().description()).orElse(Component.literal(id));
			if (Codex.learned(this.minecraft.player).getOrDefault(id, 0) > 0) {
				g.pose().pushMatrix();
				g.pose().translate(cx, cy + 0.5F);
				g.pose().scale(0.72F, 0.72F);
				g.blitSprite(RenderPipelines.GUI_TEXTURED, CHECK, 0, 0, 7, 6);
				g.pose().popMatrix();
				small(g, name, cx + 7, cy, GREY, false, false, 100);
			} else {
				g.fill(cx + 1, cy + 1, cx + 4, cy + 4, PIP_ON);
				small(g, name, cx + 7, cy, PURPLE, false, false, 100);
			}
		}
		g.fill(x, y + 88, x0 + LIST_W - 6, y + 89, 0xFFBEB8AC);
		small(g, Component.translatable("enchanter.genesis_hearts.research_only_1"), x, y + 92, GREY, false, false, 0);
		small(g, Component.translatable("enchanter.genesis_hearts.research_only_2"), x, y + 99, GREY, false, false, 0);
	}

	private void drawApply(GuiGraphicsExtractor g, int l, int t, int mx, int my) {
		int rx = l + 178;
		int bw = W - 8 - 178;
		if (item().is(Items.BOOK)) {
			int left = 0;
			for (String id : Codex.BASICS) {
				if (Codex.learned(this.minecraft.player).getOrDefault(id, 0) == 0) {
					left++;
				}
			}
			int cost = Codex.researchCost(this.minecraft.player);
			if (left == 0) {
				g.text(this.font, Component.translatable("enchanter.genesis_hearts.research_done"), rx, t + 153, GREEN, false);
				small(g, Component.translatable("enchanter.genesis_hearts.research_done_2"), rx, t + 164, GREY, false, false, 0);
			} else {
				g.text(this.font, Component.translatable("enchanter.genesis_hearts.research_n", Codex.researched(this.minecraft.player) + 1), rx, t + 153, TEXT, false);
				small(g, Component.translatable("enchanter.genesis_hearts.research_cost", cost), rx, t + 164, GREY, false, false, 0);
				small(g, Component.translatable("enchanter.genesis_hearts.research_ramp_1"), rx, t + 171, GREY, false, false, 0);
				small(g, Component.translatable("enchanter.genesis_hearts.research_ramp_2"), rx, t + 178, GREY, false, false, 0);
				if (points() < cost) {
					small(g, Component.translatable("enchanter.genesis_hearts.research_short", cost - points()), rx, t + 192, 0xFFB03030, false, false, 0);
				}
			}
			boolean can = left > 0 && points() >= cost;
			Component label = Component.translatable("enchanter.genesis_hearts.research_button", cost);
			button(g, rx, t + 210, bw, 20, label, can, mx, my, () -> send(EnchanterNetwork.RESEARCH, ""));
			int lx = rx + (bw + this.font.width(label)) / 2 + 2;
			g.blitSprite(RenderPipelines.GUI_TEXTURED, POINT, lx, t + 216, 7, 7);
			return;
		}
		if (item().isEmpty() && !Codex.giftTaken(this.minecraft.player)) {
			for (int i = 0; i < 3; i++) {
				small(g, Component.translatable("enchanter.genesis_hearts.gift_info_" + (i + 1)), rx, t + 153 + i * 7, GREY, false, false, 0);
			}
			Component name = Codex.byId(this.minecraft.level, this.gift).map(e -> e.value().description()).orElse(Component.literal(this.gift));
			button(g, rx, t + 210, bw, 20, Component.translatable("enchanter.genesis_hearts.gift_button", name), true, mx, my,
				() -> send(EnchanterNetwork.GIFT, this.gift));
			return;
		}
		if (isGear(item())) {
			g.text(this.font, Component.translatable("enchanter.genesis_hearts.will_apply"), rx, t + 153, TEXT, false);
			int i = 0;
			for (Map.Entry<Holder<Enchantment>, Integer> e : this.chosen.entrySet()) {
				if (i >= 5) {
					small(g, Component.literal("..."), rx + 4, t + 164 + i * 7, PURPLE, false, false, 0);
					break;
				}
				small(g, Component.empty().append(e.getKey().value().description()).append(" " + roman(e.getValue())), rx + 4, t + 164 + i * 7, PURPLE, false, false, 0);
				i++;
			}
			g.text(this.font, Component.translatable("enchanter.genesis_hearts.free"), rx, t + 200, GREEN, false);
			button(g, rx, t + 210, bw, 20, Component.translatable("enchanter.genesis_hearts.enchant"), changed(), mx, my, this::applyChosen);
		} else {
			for (int i = 0; i < 4; i++) {
				small(g, Component.translatable("enchanter.genesis_hearts.free_info_" + (i + 1)), rx, t + 153 + i * 7, GREY, false, false, 0);
			}
			button(g, rx, t + 210, bw, 20, Component.translatable("enchanter.genesis_hearts.enchant"), false, mx, my, () -> {
			});
		}
	}

	private void drawInventorySlots(GuiGraphicsExtractor g, int l, int t) {
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				slot(g, l + EnchanterMenu.INV_X - 1 + col * 18, t + EnchanterMenu.INV_Y - 1 + row * 18, 18);
			}
		}
		for (int col = 0; col < 9; col++) {
			slot(g, l + EnchanterMenu.INV_X - 1 + col * 18, t + EnchanterMenu.INV_Y + 57, 18);
		}
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		super.extractTooltip(g, mouseX, mouseY);
		if (this.tooltip != null && this.hoveredSlot == null) {
			g.setTooltipForNextFrame(this.font, this.font.split(this.tooltip, 180), mouseX, mouseY);
		}
	}

	// ---- input ---------------------------------------------------------------------------------------------------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			int x0 = this.leftPos + LIST_X, y0 = this.topPos + LIST_Y;
			if (showingUnlocked() && event.x() >= x0 && event.x() < x0 + LIST_W && event.y() >= y0 && event.y() < y0 + LIST_H) {
				this.unlockedUntil = 0;
				return true;
			}
			for (Hit hit : List.copyOf(this.hits)) {
				if (hit.contains(event.x(), event.y())) {
					this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
					hit.action().run();
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		int x0 = this.leftPos + LIST_X, y0 = this.topPos + LIST_Y;
		if (x >= x0 && x < x0 + LIST_W && y >= y0 && y < y0 + LIST_H) {
			this.scroll = Mth.clamp(this.scroll - (int) (scrollY * ROW), 0, Math.max(0, contentHeight() - (LIST_H - 6)));
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	private void toggle(Holder<Enchantment> e) {
		if (this.chosen.remove(e) == null) {
			List<Integer> levels = allowedLevels(e);
			if (levels.isEmpty()) {
				return;
			}
			// what's already on the item, otherwise the highest level you can put on
			int had = existing(e);
			this.chosen.put(e, had > 0 ? had : levels.getLast());
		}
	}

	private void stepLevel(Holder<Enchantment> e, int dir) {
		List<Integer> levels = allowedLevels(e);
		int index = levels.indexOf(this.chosen.getOrDefault(e, levels.getFirst()));
		index = Math.floorMod(index + dir, levels.size());
		this.chosen.put(e, levels.get(index));
	}

	private void applyChosen() {
		Map<String, Integer> out = new HashMap<>();
		this.chosen.forEach((e, level) -> out.put(Codex.id(e), level));
		ClientPlayNetworking.send(new EnchanterNetwork.Apply(out));
	}

	private static void send(int action, String id) {
		ClientPlayNetworking.send(new EnchanterNetwork.Action(action, id));
	}

	private int contentHeight() {
		int h = 0;
		for (Entry e : this.rows) {
			h += e.enchantment() == null ? HEAD : ROW;
		}
		return h;
	}

	// ---- helpers -------------------------------------------------------------------------------------------------

	private static String roman(int level) {
		return level >= 0 && level < ROMAN.length ? ROMAN[level] : String.valueOf(level);
	}

	/** A vanilla button; returns its hit area. {@code text} is drawn small when {@code smallText} is given instead. */
	private Hit button(GuiGraphicsExtractor g, int x, int y, int w, int h, Component text, boolean enabled, int mx, int my,
		Runnable action, String... smallText) {
		Hit hit = new Hit(x, y, w, h, action);
		boolean hover = enabled && hit.contains(mx, my);
		g.blitSprite(RenderPipelines.GUI_TEXTURED, !enabled ? BUTTON_OFF : hover ? BUTTON_HOVER : BUTTON, x, y, w, h);
		int color = enabled ? WHITE : 0xFFA0A0A0;
		if (smallText.length > 0) {
			Component label = Component.literal(smallText[0]);
			float tw = this.font.width(label) * 0.75F + 6;
			float tx = x + (w - tw) / 2.0F;
			small(g, label, tx, y + (h - 6) / 2.0F, color, false, enabled, 0);
			g.blitSprite(RenderPipelines.GUI_TEXTURED, POINT, Math.round(tx + tw - 5), y + (h - 5) / 2, 5, 5);
		} else if (text != null) {
			g.text(this.font, text, x + (w - this.font.width(text)) / 2, y + (h - 8) / 2, color, enabled);
		}
		if (enabled) {
			this.hits.add(hit);
		}
		return hit;
	}

	private void centered(GuiGraphicsExtractor g, Component text, int cx, int y, int color) {
		g.text(this.font, text, cx - this.font.width(text) / 2, y, color, false);
	}

	private void smallCentered(GuiGraphicsExtractor g, Component text, int cx, int y, int color) {
		small(g, text, cx, y, color, true, false, 0);
	}

	/** Text at 3/4 size; x is the left edge, or the centre when {@code centred}. Cut to {@code maxWidth} if given. */
	private void small(GuiGraphicsExtractor g, Component text, float x, float y, int color, boolean centred, boolean shadow, int maxWidth) {
		float scale = 0.75F;
		String s = text.getString();
		Component shownText = text;
		if (maxWidth > 0 && this.font.width(text) * scale > maxWidth) {
			shownText = Component.literal(this.font.plainSubstrByWidth(s, (int) (maxWidth / scale) - this.font.width("...")) + "...");
		}
		g.pose().pushMatrix();
		g.pose().translate(centred ? x - this.font.width(shownText) * scale / 2.0F : x, y);
		g.pose().scale(scale, scale);
		g.text(this.font, shownText, 0, 0, color, shadow);
		g.pose().popMatrix();
	}

	private static void slot(GuiGraphicsExtractor g, int x, int y, int size) {
		g.fill(x, y, x + size, y + size, 0xFF373737);
		g.fill(x + 1, y + 1, x + size, y + size, WHITE);
		g.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xFF8B8B8B);
	}

	private static void inset(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int fill) {
		g.fill(x0, y0, x1, y1, fill);
		g.fill(x0, y0, x1, y0 + 1, 0xFF373737);
		g.fill(x0, y0, x0 + 1, y1, 0xFF373737);
		g.fill(x0 + 1, y1 - 1, x1, y1, WHITE);
		g.fill(x1 - 1, y0 + 1, x1, y1, WHITE);
	}

	private static void panel(GuiGraphicsExtractor g, int l, int t, int w, int h) {
		int r = l + w, b = t + h;
		g.fill(l + 1, t, r - 1, b, 0xFF000000);
		g.fill(l, t + 1, r, b - 1, 0xFF000000);
		g.fill(l + 1, t + 1, r - 1, b - 1, 0xFFC6C6C6);
		g.fill(l + 1, t + 1, r - 2, t + 3, WHITE);
		g.fill(l + 1, t + 1, l + 3, b - 2, WHITE);
		g.fill(l + 3, b - 3, r - 1, b - 1, 0xFF555555);
		g.fill(r - 3, t + 3, r - 1, b - 1, 0xFF555555);
	}
}
