package com.genesishearts.mixin;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Backpack slots move when a different-sized pack is worn, so their position has to be settable. */
@Mixin(Slot.class)
public interface SlotAccessor {
	@Mutable
	@Accessor("x")
	void genesisHearts$setX(int x);

	@Mutable
	@Accessor("y")
	void genesisHearts$setY(int y);
}
