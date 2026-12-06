package com.genesishearts.client.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The boss bar overlay, so the Tool Age tracker can sit below any boss bars. */
@Mixin(Hud.class)
public interface HudAccessor {
	@Accessor("bossOverlay")
	BossHealthOverlay genesisHearts$bossOverlay();
}
