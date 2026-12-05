package com.genesishearts.mixin;

import com.genesishearts.agelock.AgeLocks;
import com.genesishearts.backpack.Backpacks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin extends LivingEntity {
	private PlayerMixin(EntityType<? extends LivingEntity> type, Level level) {
		super(type, level);
	}

	/** Without keep_inventory, the worn backpack drops on death (with its items still inside), like the rest of the inventory. */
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

	/** A tool from a locked age mines like a bare hand. Runs on both sides, so the client's mining matches the server's. */
	@WrapOperation(method = "getDestroySpeed",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getDestroySpeed(Lnet/minecraft/world/level/block/state/BlockState;)F"))
	private float genesisHearts$lockedToolSpeed(ItemStack stack, BlockState state, Operation<Float> original) {
		float speed = original.call(stack, state);
		Player self = (Player) (Object) this;
		if (speed > 1.0F && AgeLocks.isLocked(self, stack)) {
			AgeLocks.notifyLocked(self, stack);
			return 1.0F;
		}
		return speed;
	}

	/** ...and can't harvest blocks that need the right tool (a locked iron pickaxe won't get diamonds). */
	@WrapOperation(method = "hasCorrectToolForDrops",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isCorrectToolForDrops(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
	private boolean genesisHearts$lockedToolDrops(ItemStack stack, BlockState state, Operation<Boolean> original) {
		return original.call(stack, state) && !AgeLocks.isLocked((Player) (Object) this, stack);
	}

	/** A weapon (or tool) from a locked age can't be swung at anything. */
	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void genesisHearts$lockedWeapon(Entity target, CallbackInfo ci) {
		Player self = (Player) (Object) this;
		ItemStack weapon = self.getMainHandItem();
		if (AgeLocks.isLocked(self, weapon)) {
			AgeLocks.notifyLocked(self, weapon);
			ci.cancel();
		}
	}

	/** Same for spear stabs and lunges. */
	@Inject(method = "stabAttack", at = @At("HEAD"), cancellable = true)
	private void genesisHearts$lockedStab(EquipmentSlot slot, Entity target, float damage, boolean dealsDamage, boolean dealsKnockback,
		boolean dismounts, CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;
		ItemStack weapon = self.getItemBySlot(slot);
		if (AgeLocks.isLocked(self, weapon)) {
			AgeLocks.notifyLocked(self, weapon);
			cir.setReturnValue(false);
		}
	}
}
