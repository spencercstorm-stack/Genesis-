package com.genesishearts.mixin;

import com.genesishearts.enchanting.EnchantLoot;
import net.minecraft.advancements.triggers.LootTableTrigger;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla fires this once, when a player is the first to open a loot chest: that's when exploring pays Arcane Points. */
@Mixin(LootTableTrigger.class)
public abstract class LootTableTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void genesisHearts$explorePoints(ServerPlayer player, ResourceKey<LootTable> table, CallbackInfo ci) {
		EnchantLoot.onLootGenerated(player, table);
	}
}
