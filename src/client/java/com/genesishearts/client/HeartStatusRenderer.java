package com.genesishearts.client;

import com.genesishearts.GenesisHearts;
import com.genesishearts.HeartManager;
import com.genesishearts.Vitality;
import com.genesishearts.client.guide.GuideCondition;
import java.util.function.UnaryOperator;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The My Hearts tab: three stat boxes (working, cracked, Vitality ages), then one row per group of five hearts with
 * the hearts drawn in their age's colour and what that group still needs.
 */
public final class HeartStatusRenderer {
	private static final int STATS_HEIGHT = 22;
	private static final int ROW_HEIGHT = 20;
	/** Total height drawn: stat boxes, gap, six rows. */
	public static final int HEIGHT = STATS_HEIGHT + 6 + 6 * ROW_HEIGHT;

	private static final int TEXT = 0xFF3F3F3F;
	private static final int GREY = 0xFF7A7A7A;
	private static final int GREEN = 0xFF2E7D32;
	private static final int RUST = 0xFF963C1E;

	private static final Identifier CONTAINER = Identifier.withDefaultNamespace("hud/heart/container");
	private static final Identifier RED_FULL = Identifier.withDefaultNamespace("hud/heart/full");
	private static final Identifier CRACKED = GenesisHearts.id("hud/heart/cracked");

	private HeartStatusRenderer() {
	}

	public static void draw(GuiGraphicsExtractor g, Font font, UnaryOperator<Component> style, LocalPlayer player, int x, int y, int width) {
		int total = Math.round(player.getMaxHealth() / 2.0F);
		int cracked = HeartManager.getCracked(player);
		int unfilled = HeartManager.getUnfilled(player);
		int working = total - cracked - unfilled;
		int unlocked = GuideCondition.unlockedTiers(player);

		int boxWidth = (width - 8) / 3;
		stat(g, font, style, x, y, boxWidth, working + " / " + total, "guide.genesis_hearts.hearts.working", 0xFFAA1E1E);
		stat(g, font, style, x + boxWidth + 4, y, boxWidth, String.valueOf(cracked), "guide.genesis_hearts.hearts.cracked",
			cracked > 0 ? RUST : 0xFF5A5A5A);
		stat(g, font, style, x + 2 * (boxWidth + 4), y, boxWidth, unlocked + " / 5", "guide.genesis_hearts.hearts.ages", GREEN);

		int nameWidth = 0;
		for (int tier = 0; tier <= Vitality.values().length; tier++) {
			nameWidth = Math.max(nameWidth, font.width(name(style, tier)));
		}
		int heartsX = x + 19 + nameWidth + 5;
		int rowY = y + STATS_HEIGHT + 6;
		for (int tier = 0; tier <= Vitality.values().length; tier++) {
			drawRow(g, font, style, x, rowY, width, heartsX, tier, unlocked, working, cracked);
			rowY += ROW_HEIGHT;
		}
	}

	private static void stat(GuiGraphicsExtractor g, Font font, UnaryOperator<Component> style, int x, int y, int w,
		String value, String labelKey, int color) {
		g.fill(x, y, x + w, y + STATS_HEIGHT, 0xFF373737);
		g.fill(x + 1, y + 1, x + w, y + STATS_HEIGHT, 0xFFFFFFFF);
		g.fill(x + 1, y + 1, x + w - 1, y + STATS_HEIGHT - 1, 0xFFECE7DC);
		Component big = style.apply(Component.literal(value).withStyle(s -> s.withBold(true)));
		g.text(font, big, x + (w - font.width(big)) / 2, y + 3, color, false);
		small(g, font, style.apply(Component.translatable(labelKey)), x + w / 2.0F, y + 13, GREY, true);
	}

	private static Component name(UnaryOperator<Component> style, int tier) {
		return style.apply(Component.translatable(tier == 0 ? "guide.genesis_hearts.hearts.starting"
			: "age.genesis_hearts.vitality." + Vitality.byTier(tier).name).withStyle(s -> s.withBold(true)));
	}

	private static void drawRow(GuiGraphicsExtractor g, Font font, UnaryOperator<Component> style, int x, int y, int width,
		int heartsX, int tier, int unlocked, int working, int cracked) {
		boolean have = tier <= unlocked;
		boolean next = tier == unlocked + 1;
		if (next) {
			g.fill(x - 2, y - 2, x + width + 2, y + 17, 0xFFB0A896);
			g.fill(x - 1, y - 1, x + width + 1, y + 16, 0xFFECE7DC);
		}
		int lo = tier == 0 ? 1 : Vitality.byTier(tier).minHearts() + 1;
		int hi = tier == 0 ? Vitality.BASE_HEARTS : Vitality.byTier(tier).maxHearts;

		g.item(new ItemStack(icon(tier)), x, y - 1);
		if (!have && !next) {
			g.fill(x, y - 1, x + 16, y + 15, 0x88DCD6C8); // fade the icon
		}
		Component name = name(style, tier);
		g.text(font, name, x + 19, y, have || next ? TEXT : GREY, false);
		small(g, font, style.apply(Component.translatable("guide.genesis_hearts.hearts.range", lo, hi)), x + 19, y + 9, GREY, false);

		// the five hearts
		int hx = heartsX;
		for (int heart = lo; heart <= hi; heart++) {
			int px = hx + (heart - lo) * 9;
			if (!have) {
				g.blitSprite(RenderPipelines.GUI_TEXTURED, CONTAINER, px, y + 3, 9, 9);
				g.fill(px, y + 3, px + 9, y + 12, 0xAADCD6C8); // faint outline: not unlocked yet
			} else if (heart > working + cracked) {
				g.blitSprite(RenderPipelines.GUI_TEXTURED, GenesisHearts.id("hud/heart/" + Vitality.byTier(tier).name + "_unfilled"), px, y + 3, 9, 9);
			} else if (heart > working && tier > 0) {
				g.blitSprite(RenderPipelines.GUI_TEXTURED, GenesisHearts.id("hud/heart/" + Vitality.byTier(tier).name + "_cracked"), px, y + 3, 9, 9);
			} else {
				g.blitSprite(RenderPipelines.GUI_TEXTURED, CONTAINER, px, y + 3, 9, 9);
				g.blitSprite(RenderPipelines.GUI_TEXTURED, heart > working ? CRACKED
					: tier == 0 ? RED_FULL : GenesisHearts.id("hud/heart/" + Vitality.byTier(tier).name + "_full"), px, y + 3, 9, 9);
			}
		}

		// what this group still needs
		int right = x + width;
		int broken = 0, empty = 0;
		if (have) {
			for (int heart = lo; heart <= hi; heart++) {
				if (heart > working + cracked) {
					empty++;
				} else if (heart > working) {
					broken++;
				}
			}
		}
		if (broken + empty > 0) {
			g.item(new ItemStack(crystal(tier)), right - 16, y - 1);
			Component what = broken > 0 && empty > 0
				? Component.translatable("guide.genesis_hearts.hearts.cracked_and_empty", broken, empty)
				: broken > 0 ? Component.translatable("guide.genesis_hearts.hearts.cracked_n", broken)
				: Component.translatable("guide.genesis_hearts.hearts.empty_n", empty);
			Component whatStyled = style.apply(what);
			small(g, font, whatStyled, right - 19 - font.width(whatStyled) * 0.75F, y + 1, RUST, false);
			Component need = style.apply(Component.translatable("guide.genesis_hearts.hearts.crystals_needed", broken + empty));
			small(g, font, need, right - 19 - font.width(need) * 0.75F, y + 9, GREY, false);
		} else if (have) {
			g.text(font, "✔", right - font.width("✔"), y + 4, GREEN, false);
		} else if (next) {
			Vitality v = Vitality.byTier(tier);
			Component needs = style.apply(Component.translatable("guide.genesis_hearts.hearts.needs", v.prerequisiteName));
			small(g, font, needs, right - font.width(needs) * 0.75F, y + 1, TEXT, false);
			Component then = style.apply(Component.translatable("guide.genesis_hearts.hearts.then_vessel"));
			small(g, font, then, right - font.width(then) * 0.75F, y + 9, GREY, false);
		} else {
			Component needs = style.apply(Component.translatable("guide.genesis_hearts.hearts.needs", Vitality.byTier(tier).prerequisiteName));
			small(g, font, needs, right - font.width(needs) * 0.75F, y + 4, GREY, false);
		}
	}

	/** Text at 3/4 size; x is the left edge, or the centre when {@code centred}. */
	private static void small(GuiGraphicsExtractor g, Font font, Component text, float x, float y, int color, boolean centred) {
		float scale = 0.75F;
		g.pose().pushMatrix();
		g.pose().translate(centred ? x - font.width(text) * scale / 2.0F : x, y);
		g.pose().scale(scale, scale);
		g.text(font, text, 0, 0, color, false);
		g.pose().popMatrix();
	}

	private static Item icon(int tier) {
		return switch (tier) {
			case 0 -> Items.GOLDEN_APPLE;
			case 1 -> GenesisHearts.VESSEL_BURNISHED;
			case 2 -> GenesisHearts.VESSEL_KINDLED;
			case 3 -> GenesisHearts.VESSEL_GEMMED;
			case 4 -> GenesisHearts.VESSEL_BLAZING;
			default -> GenesisHearts.VESSEL_ECHOING;
		};
	}

	private static Item crystal(int tier) {
		return switch (tier) {
			case 1 -> GenesisHearts.CRYSTAL_BURNISHED;
			case 2 -> GenesisHearts.CRYSTAL_KINDLED;
			case 3 -> GenesisHearts.CRYSTAL_GEMMED;
			case 4 -> GenesisHearts.CRYSTAL_BLAZING;
			default -> GenesisHearts.CRYSTAL_ECHOING;
		};
	}
}
