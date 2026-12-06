package com.genesishearts.mixin;

import com.genesishearts.enchanting.EnchantLoot;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.TradeSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Villagers and wandering traders: no enchanted books or lapis for sale (see EnchantLoot.fixOffers). */
@Mixin(AbstractVillager.class)
public abstract class AbstractVillagerMixin {
	@Inject(method = "addOffersFromTradeSet", at = @At("TAIL"))
	private void genesisHearts$noBooks(ServerLevel level, MerchantOffers offers, ResourceKey<TradeSet> trades, CallbackInfo ci) {
		EnchantLoot.fixOffers(offers, level.getRandom());
	}
}
