package com.genesishearts.enchanting;

import com.genesishearts.GenesisHearts;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Client-to-server buttons of the enchanting table screen. */
public final class EnchanterNetwork {
	public static final int CONVERT = 0, LEARN = 1, UPGRADE = 2, GIFT = 3, RESEARCH = 4;

	private EnchanterNetwork() {
	}

	/** Convert, Learn (the book in the slot), Upgrade or Gift (enchantment id), or Research (the plain book in the slot). */
	public record Action(int action, String enchantment) implements CustomPacketPayload {
		public static final Type<Action> TYPE = new Type<>(GenesisHearts.id("enchanter_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Action::action, ByteBufCodecs.STRING_UTF8, Action::enchantment, Action::new);

		@Override
		public Type<Action> type() {
			return TYPE;
		}
	}

	/** Enchant: put exactly these enchantments (id -> level) on the item. */
	public record Apply(Map<String, Integer> chosen) implements CustomPacketPayload {
		public static final Type<Apply> TYPE = new Type<>(GenesisHearts.id("enchanter_apply"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Apply> CODEC = ByteBufCodecs.<RegistryFriendlyByteBuf, String, Integer, Map<String, Integer>>map(
			HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT).map(Apply::new, Apply::chosen);

		@Override
		public Type<Apply> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(Action.TYPE, Action.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Apply.TYPE, Apply.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Action.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (player.containerMenu instanceof EnchanterMenu menu) {
				switch (payload.action()) {
					case CONVERT -> menu.convert(player);
					case LEARN -> menu.learnBook(player);
					case UPGRADE -> menu.upgrade(player, payload.enchantment());
						case GIFT -> menu.takeGift(player, payload.enchantment());
						case RESEARCH -> menu.research(player);
					default -> {
					}
				}
				menu.broadcastChanges();
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(Apply.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (player.containerMenu instanceof EnchanterMenu menu && payload.chosen().size() <= 64) {
				menu.apply(player, payload.chosen());
				menu.broadcastChanges();
			}
		});
	}
}
