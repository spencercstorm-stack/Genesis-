package com.genesishearts.backpack;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A backpack. Worn in the backpack slot (or by using it); holds its items in the CONTAINER component. */
public class BackpackItem extends Item {
	public final BackpackTier tier;

	public BackpackItem(BackpackTier tier, Properties properties) {
		super(properties);
		this.tier = tier;
	}

	public Component ageName() {
		return Component.translatable("age.genesis_hearts.storage." + tier.name);
	}

	/** Use it to put it on, when the backpack slot is free. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!Backpacks.worn(player).isEmpty()) {
			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.sendSystemMessage(Component.translatable("message.genesis_hearts.backpack_already_worn").withStyle(ChatFormatting.YELLOW), true);
			}
			return InteractionResult.FAIL;
		}
		if (!Backpacks.canWear(player, tier)) {
			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.sendSystemMessage(Component.translatable("message.genesis_hearts.backpack_locked", ageName()).withStyle(ChatFormatting.YELLOW), true);
			}
			return InteractionResult.FAIL;
		}
		if (!level.isClientSide()) {
			Backpacks.setWorn(player, stack.copyWithCount(1));
			stack.shrink(1);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 1.0F, 1.0F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean canFitInsideContainerItems() {
		return false;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.genesis_hearts.backpack.slots", tier.slots).withStyle(ChatFormatting.GRAY));
		ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
		long used = contents == null ? 0 : contents.nonEmptyItemCopyStream().count();
		if (used > 0) {
			builder.accept(Component.translatable("tooltip.genesis_hearts.backpack.used", used, tier.slots).withStyle(ChatFormatting.GOLD));
		}
		builder.accept(Component.translatable("tooltip.genesis_hearts.backpack.requires", ageName()).withStyle(ChatFormatting.DARK_GRAY));
	}
}
