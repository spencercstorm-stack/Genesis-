package com.genesishearts.client.mixin;

import com.genesishearts.GenesisHearts;
import com.genesishearts.HeartManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cracked hearts are still counted in max health, so vanilla draws an empty container for them.
 * After vanilla draws the hearts, paint the cracked sprite over the last N containers.
 */
@Mixin(Hud.class)
public abstract class HudMixin {
	private static final Identifier CRACKED_SPRITE = GenesisHearts.id("hud/heart/cracked");

	@Inject(method = "extractHearts", at = @At("TAIL"))
	private void genesisHearts$drawCracked(
		GuiGraphicsExtractor graphics, Player player, int xLeft, int yLineBase, int healthRowHeight, int heartOffsetIndex,
		float maxHealth, int currentHealth, int oldHealth, int absorption, boolean blink, CallbackInfo ci
	) {
		int cracked = HeartManager.getCracked(player);
		if (cracked <= 0) {
			return;
		}
		int containers = Mth.ceil(maxHealth / 2.0F);
		for (int i = Math.max(0, containers - cracked); i < containers; i++) {
			int x = xLeft + (i % 10) * 8;
			int y = yLineBase - (i / 10) * healthRowHeight;
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, CRACKED_SPRITE, x, y, 9, 9);
		}
	}
}
