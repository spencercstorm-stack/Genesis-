package com.genesishearts.mixin;

import com.genesishearts.backpack.BackpackMenuHolder;
import com.genesishearts.backpack.BackpackSlots;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The backpack slot (slot 46, just above the offhand slot), then the worn backpack's own slots (47 onwards). */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuMixin extends AbstractCraftingMenu {
	private InventoryMenuMixin(MenuType<?> type, int id, int width, int height) {
		super(type, id, width, height);
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void genesisHearts$addBackpackSlot(Inventory inventory, boolean active, Player owner, CallbackInfo ci) {
		this.addSlot(new BackpackSlots.WornSlot(owner, 77, 44));
		// The backpack's own slots, shown as a panel beside the inventory. Added right away: the client's inventory
		// menu is never "opened" like other menus, and the server may sync it at any time.
		((BackpackMenuHolder) this).genesisHearts$attachBackpack(inventory, 9, false, true);
	}
}
