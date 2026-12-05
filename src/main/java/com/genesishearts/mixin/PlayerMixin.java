package com.genesishearts.mixin;

import com.genesishearts.backpack.Backpacks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Without keep_inventory, the worn backpack drops on death (with its items still inside), like the rest of the inventory. */
@Mixin(Player.class)
public abstract class PlayerMixin extends LivingEntity {
	private PlayerMixin(EntityType<? extends LivingEntity> type, Level level) {
		super(type, level);
	}

	@Inject(method = "dropEquipment", at = @At("TAIL"))
	private void genesisHearts$dropBackpack(ServerLevel level, CallbackInfo ci) {
		Player self = (Player) (Object) this;
		ItemStack worn = Backpacks.worn(self);
		if (worn.isEmpty() || level.getGameRules().get(GameRules.KEEP_INVENTORY)) {
			return;
		}
		Backpacks.setWorn(self, ItemStack.EMPTY);
		ItemEntity drop = self.createItemStackToDrop(worn, true, false);
		if (drop != null) {
			level.addFreshEntity(drop);
		}
	}
}
