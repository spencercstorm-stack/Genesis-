package com.genesishearts.client;

import com.genesishearts.agelock.ToolAge;
import com.genesishearts.agelock.ToolAges;
import java.util.function.UnaryOperator;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Draws Tools-age progress as cards of three bars (mine, kill, collect). Shared by the progress screen's Tool Ages tab
 * and the HUD tracker so both look the same.
 */
public final class ToolProgressRenderer {
	/** Height of one age card (title line + a row of bars), not counting the gap after it. */
	public static final int CARD_HEIGHT = 30;
	/** Height of a one-line "unlocked" row. */
	public static final int DONE_HEIGHT = 11;

	private static final int TEXT = 0xFF3F3F3F;
	private static final int GREY = 0xFF7A7A7A;
	private static final int GREEN = 0xFF2E7D32;

	private ToolProgressRenderer() {
	}

	/** The age the player is working on: the first one not unlocked yet, or null when they're all done. */
	public static @Nullable ToolAge current(Player player) {
		for (ToolAge age : ToolAge.values()) {
			if (!ToolAges.isDone(player, age)) {
				return age;
			}
		}
		return null;
	}

	/** Bar colour for each age: the colour of the tier it unlocks. */
	public static int color(ToolAge age) {
		return switch (age) {
			case STONE -> 0xFF969696;
			case COPPER -> 0xFFE07B45;
			case IRON -> 0xFF96A0AC;
			case DIAMOND -> 0xFF57D6DD;
			case NETHERITE -> 0xFF8C6496;
		};
	}

	/** The pickaxe and sword of the tier you use to earn this age. */
	private static Item pickaxe(ToolAge age) {
		return switch (age) {
			case STONE -> Items.WOODEN_PICKAXE;
			case COPPER -> Items.STONE_PICKAXE;
			case IRON -> Items.COPPER_PICKAXE;
			case DIAMOND -> Items.IRON_PICKAXE;
			case NETHERITE -> Items.DIAMOND_PICKAXE;
		};
	}

	private static Item sword(ToolAge age) {
		return switch (age) {
			case STONE -> Items.WOODEN_SWORD;
			case COPPER -> Items.STONE_SWORD;
			case IRON -> Items.COPPER_SWORD;
			case DIAMOND -> Items.IRON_SWORD;
			case NETHERITE -> Items.DIAMOND_SWORD;
		};
	}

	private static final String[] PREVIOUS = {"wooden", "stone", "copper", "iron", "diamond"};

	public static int[][] counts(Player player, ToolAge age) {
		return new int[][] {
			{ToolAges.get(player, age, ToolAges.BLOCKS), age.blocks},
			{ToolAges.get(player, age, ToolAges.KILLS), age.kills},
			{ToolAges.get(player, age, ToolAges.RESOURCES), age.resources},
		};
	}

	/** Average of the three bars, 0-100. */
	public static int percent(Player player, ToolAge age) {
		float sum = 0;
		for (int[] c : counts(player, age)) {
			sum += Math.min(1.0F, c[0] / (float) c[1]);
		}
		return Math.round(sum * 100 / 3);
	}

	/**
	 * One age: "Stone Tools  with wooden tools ...... 7%" and a row of three bars. {@code active} is the age being worked
	 * on (drawn highlighted); later ages are greyed out.
	 */
	public static void drawCard(GuiGraphicsExtractor g, Font font, UnaryOperator<Component> style, Player player, ToolAge age,
		int x, int y, int width, boolean active, int background) {
		if (active) {
			g.fill(x - 2, y - 2, x + width + 2, y + CARD_HEIGHT + 1, 0xFFB0A896);
			g.fill(x - 1, y - 1, x + width + 1, y + CARD_HEIGHT, 0xFFECE7DC);
			background = 0xFFECE7DC;
		}
		int titleColor = active ? TEXT : GREY;
		Component title = style.apply(Component.translatable("guide.genesis_hearts.tool_progress.title",
			Component.translatable(age.translationKey())).withStyle(s -> s.withBold(true)));
		g.text(font, title, x, y, titleColor, false);
		Component with = style.apply(Component.translatable("guide.genesis_hearts.tool_progress.with",
			Component.translatable("guide.genesis_hearts.tool_progress." + PREVIOUS[age.ordinal()])));
		g.text(font, with, x + font.width(title) + 4, y, GREY, false);
		Component pct = style.apply(Component.literal(percent(player, age) + "%").withStyle(s -> s.withBold(true)));
		g.text(font, pct, x + width - font.width(pct), y, titleColor, false);

		Item[] icons = {pickaxe(age), sword(age), age.resource()};
		int[][] counts = counts(player, age);
		int barWidth = (width - 3 * 17 - 2 * 6) / 3;
		int bx = x;
		for (int i = 0; i < 3; i++) {
			g.item(new ItemStack(icons[i]), bx, y + 11);
			if (!active) {
				g.fill(bx, y + 11, bx + 16, y + 27, (background & 0x00FFFFFF) | 0x88000000); // fade the icon
			}
			drawBar(g, font, style, bx + 17, y + 13, barWidth, 11, counts[i][0], counts[i][1], color(age), active);
			bx += 17 + barWidth + 6;
		}
	}

	/** A one-line row for an unlocked age: "Stone Tools ...... ✔ Unlocked". */
	public static void drawDone(GuiGraphicsExtractor g, Font font, UnaryOperator<Component> style, ToolAge age, int x, int y, int width) {
		Component title = style.apply(Component.translatable("guide.genesis_hearts.tool_progress.title",
			Component.translatable(age.translationKey())).withStyle(s -> s.withBold(true)));
		g.text(font, title, x, y, TEXT, false);
		Component unlocked = style.apply(Component.translatable("guide.genesis_hearts.tool_progress.unlocked").withStyle(s -> s.withBold(true)));
		int ux = x + width - font.width(unlocked);
		g.text(font, unlocked, ux, y, GREEN, false);
		g.text(font, "✔", ux - font.width("✔") - 2, y, GREEN, false); // Minecraft font: Inter has no check mark
	}

	/** Vanilla-style sunken bar, filled in the age's colour, with the count written inside. Full bars turn green. */
	public static void drawBar(GuiGraphicsExtractor g, Font font, UnaryOperator<Component> style, int x, int y, int w, int h,
		int have, int need, int color, boolean active) {
		boolean done = have >= need;
		g.fill(x, y, x + w, y + h, 0xFF373737);
		g.fill(x + 1, y + 1, x + w, y + h, 0xFFFFFFFF);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, active ? 0xFF787878 : 0xFF969696);
		if (done) {
			color = 0xFF4C963C;
		} else if (!active) {
			color = mix(color, 0xFF969696);
		}
		int filled = done ? w - 2 : Math.round((w - 2) * Math.min(1.0F, have / (float) need));
		if (filled > 0) {
			g.fill(x + 1, y + 1, x + 1 + filled, y + h - 1, color);
			g.fill(x + 1, y + 1, x + 1 + filled, y + 2, lighten(color));
		}
		// The count is drawn at 3/4 size so it sits inside the bar instead of spilling over its edges.
		Component label = done ? Component.literal("✔")
			: style.apply(Component.literal(String.format("%,d/%,d", have, need)));
		float scale = 0.75F;
		float textWidth = font.width(label) * scale;
		g.pose().pushMatrix();
		g.pose().translate(x + (w - textWidth) / 2.0F, y + (h - 8 * scale) / 2.0F + 0.5F);
		g.pose().scale(scale, scale);
		g.text(font, label, 0, 0, active || done ? 0xFFFFFFFF : 0xFFEBEBEB, true);
		g.pose().popMatrix();
	}

	private static int mix(int a, int b) {
		int r = (((a >> 16) & 0xFF) + ((b >> 16) & 0xFF)) / 2;
		int gr = (((a >> 8) & 0xFF) + ((b >> 8) & 0xFF)) / 2;
		int bl = ((a & 0xFF) + (b & 0xFF)) / 2;
		return 0xFF000000 | r << 16 | gr << 8 | bl;
	}

	private static int lighten(int c) {
		int r = Math.min(255, ((c >> 16) & 0xFF) + 50);
		int gr = Math.min(255, ((c >> 8) & 0xFF) + 50);
		int bl = Math.min(255, (c & 0xFF) + 50);
		return 0xFF000000 | r << 16 | gr << 8 | bl;
	}
}
