package com.genesishearts.client;

import com.genesishearts.GenesisHearts;
import com.genesishearts.agelock.ToolAge;
import com.genesishearts.client.mixin.BossHealthOverlayAccessor;
import com.genesishearts.client.mixin.HudAccessor;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * A small tracker at the top middle of the screen for the Tools age you're working on. It pops up for a few seconds
 * whenever one of its counts goes up; a key (unbound by default) pins it on screen. Sits below any boss bars.
 */
public final class ToolTracker {
	public static final KeyMapping PIN_KEY = new KeyMapping("key.genesis_hearts.tool_tracker",
		com.mojang.blaze3d.platform.InputConstants.UNKNOWN.getValue(), GenesisHeartsClient.CATEGORY);

	private static final int WIDTH = 230;
	private static final int SHOW_TICKS = 100; // 5 seconds

	private static boolean pinned;
	private static int visibleTicks;
	private static @Nullable ToolAge trackedAge;
	private static int lastTotal = -1;

	private ToolTracker() {
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ToolTracker::tick);
		HudElementRegistry.attachElementAfter(VanillaHudElements.BOSS_BAR, GenesisHearts.id("tool_tracker"), (g, delta) -> draw(g));
	}

	private static void tick(Minecraft client) {
		while (PIN_KEY.consumeClick()) {
			pinned = !pinned;
		}
		if (visibleTicks > 0) {
			visibleTicks--;
		}
		LocalPlayer player = client.player;
		ToolAge age = player == null ? null : ToolProgressRenderer.current(player);
		if (age == null) {
			trackedAge = null;
			lastTotal = -1;
			return;
		}
		int total = 0;
		for (int[] c : ToolProgressRenderer.counts(player, age)) {
			total += Math.min(c[0], c[1]);
		}
		// Only pop up when a count rises for the same age (not on joining, or when an age is unlocked).
		if (age == trackedAge && lastTotal >= 0 && total > lastTotal) {
			visibleTicks = SHOW_TICKS;
		}
		trackedAge = age;
		lastTotal = total;
	}

	private static void draw(GuiGraphicsExtractor g) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		ToolAge age = trackedAge;
		if (player == null || age == null || !(pinned || visibleTicks > 0)) {
			return;
		}
		int bosses = ((BossHealthOverlayAccessor) ((HudAccessor) client.gui.hud).genesisHearts$bossOverlay()).genesisHearts$events().size();
		int x = (g.guiWidth() - WIDTH) / 2;
		int y = 4 + Math.min(bosses, 3) * 19;

		g.fill(x - 3, y - 3, x + WIDTH + 3, y + ToolProgressRenderer.CARD_HEIGHT + 1, 0x6E000000);
		Component title = Component.translatable("guide.genesis_hearts.tool_progress.title", Component.translatable(age.translationKey()))
			.withStyle(s -> s.withBold(true));
		g.text(client.font, title, x, y, 0xFFFFFFFF, true);
		String pct = ToolProgressRenderer.percent(player, age) + "%";
		g.text(client.font, pct, x + WIDTH - client.font.width(pct), y, 0xFFFFFFFF, true);

		ItemStack[] icons = icons(age);
		int[][] counts = ToolProgressRenderer.counts(player, age);
		int barWidth = (WIDTH - 3 * 17 - 2 * 6) / 3;
		int bx = x;
		for (int i = 0; i < 3; i++) {
			g.item(icons[i], bx, y + 11);
			ToolProgressRenderer.drawBar(g, client.font, c -> c, bx + 17, y + 13, barWidth, 11,
				counts[i][0], counts[i][1], ToolProgressRenderer.color(age), true);
			bx += 17 + barWidth + 6;
		}
	}

	private static ItemStack[] icons(ToolAge age) {
		return switch (age) {
			case STONE -> stacks(Items.WOODEN_PICKAXE, Items.WOODEN_SWORD, age);
			case COPPER -> stacks(Items.STONE_PICKAXE, Items.STONE_SWORD, age);
			case IRON -> stacks(Items.COPPER_PICKAXE, Items.COPPER_SWORD, age);
			case DIAMOND -> stacks(Items.IRON_PICKAXE, Items.IRON_SWORD, age);
			case NETHERITE -> stacks(Items.DIAMOND_PICKAXE, Items.DIAMOND_SWORD, age);
		};
	}

	private static ItemStack[] stacks(net.minecraft.world.item.Item pickaxe, net.minecraft.world.item.Item sword, ToolAge age) {
		return new ItemStack[] {new ItemStack(pickaxe), new ItemStack(sword), new ItemStack(age.resource())};
	}
}
