package com.genesishearts.mixin;

import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The campfire's per-slot cooking arrays (the arrays themselves, so writes go straight through). */
@Mixin(CampfireBlockEntity.class)
public interface CampfireBlockEntityAccessor {
	@Accessor("cookingProgress")
	int[] genesisHearts$getCookingProgress();

	@Accessor("cookingTime")
	int[] genesisHearts$getCookingTime();
}
