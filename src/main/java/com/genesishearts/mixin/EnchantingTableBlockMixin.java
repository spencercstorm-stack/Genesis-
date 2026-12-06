package com.genesishearts.mixin;

import com.genesishearts.enchanting.Codex;
import com.genesishearts.enchanting.EnchanterMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A bigger library glows more: besides the vanilla ring, random spots in the whole library are checked each animation
 * tick, and every shelf found sends a rune to the table. More shelves, more runes.
 */
@Mixin(EnchantingTableBlock.class)
public class EnchantingTableBlockMixin {
	private static final int TRIES = 40;

	@Inject(method = "animateTick", at = @At("TAIL"))
	private void genesis_hearts$libraryParticles(BlockState state, Level level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		int r = Codex.LIBRARY_RADIUS;
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int i = 0; i < TRIES; i++) {
			int dx = random.nextInt(2 * r + 1) - r;
			int dy = random.nextInt(Codex.LIBRARY_BELOW + Codex.LIBRARY_ABOVE + 1) - Codex.LIBRARY_BELOW;
			int dz = random.nextInt(2 * r + 1) - r;
			if (EnchanterMenu.shelfValue(level.getBlockState(at.setWithOffset(pos, dx, dy, dz))) > 0) {
				level.addParticle(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5,
					dx + random.nextFloat() - 0.5, dy - random.nextFloat() - 1.0F, dz + random.nextFloat() - 0.5);
			}
		}
	}
}
