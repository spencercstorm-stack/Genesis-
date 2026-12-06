package com.genesishearts.item;

import com.genesishearts.GenesisHearts;
import com.genesishearts.HeartManager;
import com.genesishearts.Vitality;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * A Heart Crystal repairs a cracked heart or fills an empty one, in its own tier. One click starts a short ritual
 * (no holding the button): the crystal rises and spins while amethyst chimes ring, then the heart fills and the
 * crystal is used up. Switching away from the crystal cancels it. If the crystal can't be used, nothing starts.
 *
 * <p>The ritual's start time is the {@link GenesisHearts#CRYSTAL_RITUAL} attachment, synced to the player's client so
 * it can animate the crystal.
 */
public class CrystalItem extends Item {
	/** Chimes ring for this long; then the heart fills. */
	public static final int FILL_TICKS = 60;
	/** After the heart fills, the crystal settles back down for a few ticks before the ritual ends. */
	public static final int END_TICKS = FILL_TICKS + 8;
	private static final int CHIME_EVERY = 10;

	public final Vitality vitality;

	public CrystalItem(Vitality vitality, Properties properties) {
		super(properties);
		this.vitality = vitality;
	}

	private static Component blockReason(ServerPlayer player, Vitality vitality) {
		int needed = HeartManager.nextRepairTier(player);
		if (needed == 0) {
			return Component.translatable("message.genesis_hearts.crystal_none");
		}
		if (needed != vitality.tier) {
			return Component.translatable("message.genesis_hearts.crystal_wrong",
				Component.translatable("item.genesis_hearts.crystal_" + Vitality.byTier(needed).name));
		}
		return null;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer serverPlayer) {
			if (serverPlayer.hasAttached(GenesisHearts.CRYSTAL_RITUAL)) {
				return InteractionResult.FAIL; // already restoring a heart
			}
			Component reason = blockReason(serverPlayer, vitality);
			if (reason != null) {
				serverPlayer.sendSystemMessage(reason.copy().withStyle(ChatFormatting.YELLOW), true);
				return InteractionResult.FAIL;
			}
			serverPlayer.setAttached(GenesisHearts.CRYSTAL_RITUAL, level.getGameTime());
		}
		return InteractionResult.CONSUME; // no arm swing, no holding
	}

	/** The hand holding the crystal this ritual can use: main hand first. */
	private static InteractionHand crystalHand(ServerPlayer player) {
		int needed = HeartManager.nextRepairTier(player);
		for (InteractionHand hand : InteractionHand.values()) {
			if (player.getItemInHand(hand).getItem() instanceof CrystalItem crystal && crystal.vitality.tier == needed) {
				return hand;
			}
		}
		return null;
	}

	/** Runs every server tick for each player. */
	public static void tickRitual(ServerPlayer player) {
		Long start = player.getAttached(GenesisHearts.CRYSTAL_RITUAL);
		if (start == null) {
			return;
		}
		long elapsed = player.level().getGameTime() - start;
		if (elapsed >= END_TICKS || elapsed < 0) {
			player.removeAttached(GenesisHearts.CRYSTAL_RITUAL);
			return;
		}
		if (elapsed > FILL_TICKS) {
			return; // settling down after the heart filled
		}
		InteractionHand hand = crystalHand(player);
		if (hand == null || !player.isAlive()) {
			player.removeAttached(GenesisHearts.CRYSTAL_RITUAL); // switched away from the crystal: cancelled
			return;
		}
		if (elapsed < FILL_TICKS && elapsed % CHIME_EVERY == 0) {
			float pitch = 1.0F + elapsed / (float) FILL_TICKS * 0.6F; // rises with each chime
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), GenesisHearts.CRYSTAL_CHIME,
				player.getSoundSource(), 1.0F, pitch);
		} else if (elapsed == FILL_TICKS) {
			ItemStack stack = player.getItemInHand(hand);
			HeartManager.repairOne(player);
			player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
			stack.consume(1, player);
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), GenesisHearts.CRYSTAL_FILL,
				player.getSoundSource(), 1.0F, 1.0F);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.genesis_hearts.crystal", vitality.minHearts() + 1, vitality.maxHearts).withStyle(ChatFormatting.GRAY));
	}
}
