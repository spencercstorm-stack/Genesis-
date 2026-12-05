package com.genesishearts.item;

import com.genesishearts.HeartManager;
import com.genesishearts.Vitality;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Eating a Heart Crystal repairs one cracked heart of its own tier. */
public class CrystalItem extends Item {
	private final Vitality vitality;

	public CrystalItem(Vitality vitality, Properties properties) {
		super(properties);
		this.vitality = vitality;
	}

	private Component blockReason(ServerPlayer player) {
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
			Component reason = blockReason(serverPlayer);
			if (reason != null) {
				serverPlayer.sendSystemMessage(reason.copy().withStyle(ChatFormatting.YELLOW), true);
				return InteractionResult.FAIL;
			}
		}
		return super.use(level, player, hand);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		if (entity instanceof ServerPlayer player) {
			Component reason = blockReason(player);
			if (reason != null) {
				player.sendSystemMessage(reason.copy().withStyle(ChatFormatting.YELLOW), true);
				return stack;
			}
			HeartManager.repairOne(player);
		}
		return super.finishUsingItem(stack, level, entity);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.genesis_hearts.crystal", vitality.minHearts() + 1, vitality.maxHearts).withStyle(ChatFormatting.GRAY));
	}
}
