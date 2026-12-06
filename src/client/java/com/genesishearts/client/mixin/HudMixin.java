package com.genesishearts.client.mixin;

import com.genesishearts.GenesisHearts;
import com.genesishearts.HeartManager;
import com.genesishearts.Vitality;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Health bar hearts in each Vitality age's colour. Hearts 1-5 stay vanilla red; each later group of five uses its
 * age's sprite. Cracked hearts show the cracked sprite, and unlocked hearts not yet filled with a crystal show as a
 * hollow heart outlined in their age's colour. Order in the bar: [working][cracked][unfilled].
 *
 * <p>Vanilla draws each heart slot as a container followed by its fill, walking the slots from the last down to the
 * first, so the slot being drawn is tracked by counting container draws.
 */
@Mixin(Hud.class)
public abstract class HudMixin {
	@Unique
	private static final Identifier CRACKED_SPRITE = GenesisHearts.id("hud/heart/cracked");
	@Unique
	private static final Identifier CONTAINER = Identifier.withDefaultNamespace("hud/heart/container");
	@Unique
	private static final Identifier CONTAINER_HARDCORE = Identifier.withDefaultNamespace("hud/heart/container_hardcore");

	@Unique
	private boolean genesisHearts$active;
	@Unique
	private int genesisHearts$slot;
	@Unique
	private int genesisHearts$healthSlots;
	@Unique
	private int genesisHearts$working;
	@Unique
	private int genesisHearts$cracked;

	@Inject(method = "extractHearts", at = @At("HEAD"))
	private void genesisHearts$begin(
		GuiGraphicsExtractor graphics, Player player, int xLeft, int yLineBase, int healthRowHeight, int heartOffsetIndex,
		float maxHealth, int currentHealth, int oldHealth, int absorption, boolean blink, CallbackInfo ci
	) {
		this.genesisHearts$healthSlots = Mth.ceil(maxHealth / 2.0F);
		this.genesisHearts$slot = this.genesisHearts$healthSlots + Mth.ceil(absorption / 2.0F);
		this.genesisHearts$cracked = HeartManager.getCracked(player);
		this.genesisHearts$working = this.genesisHearts$healthSlots - this.genesisHearts$cracked - HeartManager.getUnfilled(player);
		this.genesisHearts$active = true;
	}

	@Inject(method = "extractHearts", at = @At("TAIL"))
	private void genesisHearts$end(
		GuiGraphicsExtractor graphics, Player player, int xLeft, int yLineBase, int healthRowHeight, int heartOffsetIndex,
		float maxHealth, int currentHealth, int oldHealth, int absorption, boolean blink, CallbackInfo ci
	) {
		this.genesisHearts$active = false;
	}

	@Inject(method = "extractHeart", at = @At("HEAD"), cancellable = true)
	private void genesisHearts$tierHeart(
		GuiGraphicsExtractor graphics, @Coerce Object type, int x, int y, boolean hardcore, boolean blinks, boolean half, CallbackInfo ci
	) {
		if (!this.genesisHearts$active) {
			return;
		}
		String kind = ((Enum<?>) type).name();
		if (kind.equals("CONTAINER")) {
			this.genesisHearts$slot--;
		}
		int slot = this.genesisHearts$slot;
		if (slot < 0 || slot >= this.genesisHearts$healthSlots) {
			return; // absorption hearts stay vanilla
		}
		int tier = Vitality.tierOfHeart(slot + 1);
		if (kind.equals("CONTAINER")) {
			if (slot >= this.genesisHearts$working + this.genesisHearts$cracked && tier > 0) {
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, GenesisHearts.id("hud/heart/" + Vitality.byTier(tier).name + "_unfilled"), x, y, 9, 9);
				ci.cancel();
			} else if (slot >= this.genesisHearts$working) {
				if (tier > 0) {
					// outlined in its age's colour, so you can tell which crystal repairs it
					graphics.blitSprite(RenderPipelines.GUI_TEXTURED, GenesisHearts.id("hud/heart/" + Vitality.byTier(tier).name + "_cracked"), x, y, 9, 9);
				} else {
					graphics.blitSprite(RenderPipelines.GUI_TEXTURED, hardcore ? CONTAINER_HARDCORE : CONTAINER, x, y, 9, 9);
					graphics.blitSprite(RenderPipelines.GUI_TEXTURED, CRACKED_SPRITE, x, y, 9, 9);
				}
				ci.cancel();
			}
			return;
		}
		// Normal red fill (not poisoned, withered, frozen or the white damage flash): use the age's colour instead.
		if (kind.equals("NORMAL") && !blinks && tier > 0) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
				GenesisHearts.id("hud/heart/" + Vitality.byTier(tier).name + (half ? "_half" : "_full")), x, y, 9, 9);
			ci.cancel();
		}
	}
}
