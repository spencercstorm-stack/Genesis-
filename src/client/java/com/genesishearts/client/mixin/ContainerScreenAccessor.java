package com.genesishearts.client.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Window position and size, for drawing the backpack panels next to it. */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Accessor("leftPos")
	int genesisHearts$leftPos();

	@Accessor("topPos")
	int genesisHearts$topPos();

	@Accessor("imageWidth")
	int genesisHearts$imageWidth();

	@Accessor("imageHeight")
	int genesisHearts$imageHeight();
}
