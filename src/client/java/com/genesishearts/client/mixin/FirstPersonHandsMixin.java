package com.genesishearts.client.mixin;

import com.genesishearts.GenesisHearts;
import com.genesishearts.item.CrystalItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * First-person Heart Crystal ritual: the crystal rises toward the middle of the screen, hovers, bobs and spins faster
 * and faster, pulsing with each chime; it flares when the heart fills, then spins down and settles back into the hand.
 *
 * <p>Hooks the arm transform of the normal (not using an item) branch: ordinal 4 of applyItemArmTransform in
 * submitArmWithItem (0 crossbow, 1 and 2 using an item, 3 riptide).
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {
	/** Spin angle when the heart fills, and speed then (degrees per tick); spinning down after adds 4 x speed = 1440. */
	private static final float SPIN = 1440.0F / (1.0F + 4.0F * 2.0F / CrystalItem.FILL_TICKS);
	private static final float SPIN_SPEED = SPIN * 2.0F / CrystalItem.FILL_TICKS;

	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", ordinal = 4, shift = At.Shift.AFTER,
		target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;applyItemArmTransform(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/entity/HumanoidArm;F)V"))
	private void genesis$crystalRitual(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks,
		float xRot, InteractionHand hand, float attack, ItemStack stack, float inverseArmHeight, PoseStack pose,
		SubmitNodeCollector collector, int light, CallbackInfo ci) {
		if (!(stack.getItem() instanceof CrystalItem)) {
			return;
		}
		LocalPlayer player = Minecraft.getInstance().player;
		Long start = player == null ? null : player.getAttached(GenesisHearts.CRYSTAL_RITUAL);
		if (start == null) {
			return;
		}
		// the server uses the main hand's crystal first
		if (hand == InteractionHand.OFF_HAND && player.getMainHandItem().getItem() instanceof CrystalItem) {
			return;
		}
		float t = player.level().getGameTime() - start + partialTicks;
		if (t < 0 || t > CrystalItem.END_TICKS) {
			return;
		}
		boolean main = hand == InteractionHand.MAIN_HAND;
		HumanoidArm arm = main ? playerState.avatarRenderState.mainArm : playerState.avatarRenderState.mainArm.getOpposite();
		int invert = arm == HumanoidArm.RIGHT ? 1 : -1;
		float fill = CrystalItem.FILL_TICKS;
		float settleTicks = CrystalItem.END_TICKS - fill;

		float rise;
		float angle;
		float scale = 1.0F;
		if (t <= fill) {
			rise = smooth(t / 12.0F);
			float p = t / fill;
			angle = SPIN * p * p; // speeds up
			float sinceChime = (t % 10.0F) / 10.0F;
			scale += 0.10F * (1.0F - sinceChime) * (1.0F - sinceChime) * rise; // pulse on each chime
		} else {
			float u = t - fill;
			rise = 1.0F - smooth(u / settleTicks);
			angle = SPIN + SPIN_SPEED * u - SPIN_SPEED * u * u / (2.0F * settleTicks); // spins down to a full turn
			scale += 0.35F * (1.0F - smooth(u / 4.0F)); // flare as the heart fills
		}
		float bob = Mth.sin(t * 0.3F) * 0.015F * rise;

		pose.translate(invert * -0.42F * rise, 0.30F * rise + bob, 0.12F * rise);
		pose.rotateDegrees(Axis.YP, invert * angle);
		pose.scale(scale, scale, scale);
	}

	private static float smooth(float x) {
		x = Mth.clamp(x, 0.0F, 1.0F);
		return x * x * (3.0F - 2.0F * x);
	}
}
