package com.genesishearts.item;

import com.genesishearts.GenesisHearts;
import com.genesishearts.HeartManager;
import com.genesishearts.Vitality;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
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

/** Eating a Heart Vessel unlocks its Vitality age (raising max hearts). */
public class VesselItem extends Item {
	private final Vitality vitality;

	public VesselItem(Vitality vitality, Properties properties) {
		super(properties);
		this.vitality = vitality;
	}

	/** Returns a reason the vessel can't be used, or null if it can. */
	private Component blockReason(ServerPlayer player) {
		int unlocked = HeartManager.unlockedTiers(player);
		if (unlocked >= vitality.tier) {
			return Component.translatable("message.genesis_hearts.vessel_already", vitality.displayName());
		}
		if (unlocked < vitality.tier - 1) {
			return Component.translatable("message.genesis_hearts.vessel_previous", Vitality.byTier(vitality.tier - 1).displayName());
		}
		if (!HeartManager.hasAdvancement(player, vitality.prerequisiteAge)) {
			return Component.translatable("message.genesis_hearts.vessel_requires", vitality.prerequisiteName);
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
			AdvancementHolder age = player.level().getServer().getAdvancements().get(vitality.ageId());
			if (age == null) {
				GenesisHearts.LOGGER.error("Vitality age {} is missing; is Genesis Framework installed?", vitality.ageId());
				return stack;
			}
			player.getAdvancements().award(age, "unlocked");
			if (!player.getAdvancements().getOrStartProgress(age).isDone()) {
				// Genesis Framework can veto awards (e.g. parent age missing); keep the vessel.
				player.sendSystemMessage(Component.translatable("message.genesis_hearts.vessel_blocked", vitality.displayName())
					.withStyle(ChatFormatting.YELLOW), true);
				return stack;
			}
			HeartManager.addUnfilled(player, Vitality.BASE_HEARTS); // 5 new hearts, empty until crystals fill them
			HeartManager.refresh(player);
			player.sendSystemMessage(Component.translatable("message.genesis_hearts.vessel_used", vitality.displayName(),
					Component.translatable("item.genesis_hearts.crystal_" + vitality.name))
				.withStyle(ChatFormatting.GOLD));
		}
		return super.finishUsingItem(stack, level, entity);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("tooltip.genesis_hearts.vessel", vitality.minHearts() + 1, vitality.maxHearts).withStyle(ChatFormatting.GRAY));
		builder.accept(Component.translatable("tooltip.genesis_hearts.requires", vitality.prerequisiteName).withStyle(ChatFormatting.DARK_GRAY));
	}
}
