package com.genesishearts.backpack;

import com.genesishearts.GenesisHearts;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Client-to-server request for the two unpack buttons on the backpack panel. */
public final class BackpackNetwork {
	private BackpackNetwork() {
	}

	/** intoContainer: true = the open chest (or other storage), false = the player's inventory. */
	public record Unpack(boolean intoContainer) implements CustomPacketPayload {
		public static final Type<Unpack> TYPE = new Type<>(GenesisHearts.id("unpack_backpack"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Unpack> CODEC = ByteBufCodecs.BOOL.map(Unpack::new, Unpack::intoContainer).cast();

		@Override
		public Type<Unpack> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(Unpack.TYPE, Unpack.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Unpack.TYPE, (payload, context) -> unpack(context.player(), payload.intoContainer()));
	}

	private static void unpack(ServerPlayer player, boolean intoContainer) {
		if (player.containerMenu instanceof BackpackMenuHolder holder && holder.genesisHearts$backpackStart() >= 0) {
			holder.genesisHearts$unpack(intoContainer);
			player.containerMenu.broadcastChanges();
		}
	}
}
