package com.genesishearts.agelock;

import com.genesishearts.GenesisHearts;
import com.genesishearts.HeartManager;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tracks progress toward the Tools ages (see {@link ToolAge}) and grants them. Counts live on the player and sync to
 * its client for the guide, under keys like {@code "iron.blocks"}; {@code "iron.done"} is 1 once the age is unlocked.
 */
public final class ToolAges {
	public static final String BLOCKS = "blocks";
	public static final String KILLS = "kills";
	public static final String RESOURCES = "resources";
	public static final String DONE = "done";

	public static final AttachmentType<Map<String, Integer>> PROGRESS = AttachmentRegistry.create(GenesisHearts.id("tool_age_progress"), builder -> builder
		.initializer(Map::of)
		.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT))
		.copyOnDeath()
		.syncWith(ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), AttachmentSyncPredicate.targetOnly()));

	private ToolAges() {
	}

	public static void init() {
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (player instanceof ServerPlayer serverPlayer && state.getDestroySpeed(level, pos) > 0.0F) {
				onBlockMined(serverPlayer, state);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Enemy && source.getEntity() instanceof ServerPlayer player) {
				ItemStack weapon = source.getWeaponItem();
				onKill(player, weapon != null ? weapon : player.getMainHandItem());
			}
		});
	}

	public static int get(Player player, ToolAge age, String counter) {
		Map<String, Integer> progress = player.getAttachedOrElse(PROGRESS, Map.of());
		Integer value = progress == null ? null : progress.get(age.key(counter));
		return value == null ? 0 : value;
	}

	public static boolean isDone(Player player, ToolAge age) {
		return get(player, age, DONE) > 0;
	}

	/** Mined with the right tool (a pickaxe on stone, an axe on wood, ...); instant-break blocks never get here. */
	private static void onBlockMined(ServerPlayer player, BlockState state) {
		ItemStack tool = player.getMainHandItem();
		if (tool.isEmpty() || tool.getDestroySpeed(state) <= 1.0F || AgeLocks.isLocked(player, tool)) {
			return;
		}
		for (ToolAge age : ToolAge.values()) {
			if (tool.is(age.previousTools)) {
				add(player, age, BLOCKS, age.blocks, "message.genesis_hearts.tool_age.blocks");
			}
		}
	}

	private static void onKill(ServerPlayer player, ItemStack weapon) {
		if (weapon.isEmpty() || !(weapon.is(ItemTags.SWORDS) || weapon.is(ItemTags.AXES) || weapon.is(ItemTags.SPEARS))
			|| AgeLocks.isLocked(player, weapon)) {
			return;
		}
		for (ToolAge age : ToolAge.values()) {
			if (weapon.is(age.previousTools)) {
				add(player, age, KILLS, age.kills, "message.genesis_hearts.tool_age.kills");
			}
		}
	}

	/** Adds one to a counter (until it reaches its goal), with an action-bar note at each quarter. */
	private static void add(ServerPlayer player, ToolAge age, String counter, int goal, String messageKey) {
		if (isDone(player, age)) {
			return;
		}
		int before = get(player, age, counter);
		if (before >= goal) {
			return;
		}
		int after = before + 1;
		set(player, age, counter, after);
		if (after * 4 / goal > before * 4 / goal) {
			player.sendSystemMessage(Component.translatable(messageKey, Component.translatable(age.translationKey()), after, goal)
				.withStyle(ChatFormatting.YELLOW), true);
		}
	}

	private static void set(ServerPlayer player, ToolAge age, String counter, int value) {
		Map<String, Integer> progress = new HashMap<>(player.getAttachedOrElse(PROGRESS, Map.of()));
		progress.put(age.key(counter), value);
		player.setAttached(PROGRESS, Map.copyOf(progress));
	}

	/**
	 * Once a second: updates the picked-up resource counts (the vanilla "picked up" statistic, so only items you
	 * collected from the world count) and grants every age whose three goals are met.
	 */
	public static void refresh(ServerPlayer player) {
		for (ToolAge age : ToolAge.values()) {
			boolean done = HeartManager.hasAdvancement(player, age.ageId());
			if (done != isDone(player, age)) {
				set(player, age, DONE, done ? 1 : 0);
			}
			if (done) {
				continue;
			}
			int resources = Math.min(age.resources, player.getStats().getValue(Stats.ITEM_PICKED_UP, age.resource()));
			if (resources != get(player, age, RESOURCES)) {
				set(player, age, RESOURCES, resources);
			}
			if (get(player, age, BLOCKS) >= age.blocks && get(player, age, KILLS) >= age.kills && resources >= age.resources) {
				award(player, age);
			}
		}
	}

	private static void award(ServerPlayer player, ToolAge age) {
		AdvancementHolder holder = player.level().getServer().getAdvancements().get(age.ageId());
		if (holder == null) {
			return;
		}
		// Genesis may hold this back until the previous age is done; it's retried every second.
		player.getAdvancements().award(holder, "mastered");
		if (player.getAdvancements().getOrStartProgress(holder).isDone()) {
			set(player, age, DONE, 1);
			player.sendSystemMessage(Component.translatable("message.genesis_hearts.tool_age.unlocked",
				Component.translatable(age.translationKey())).withStyle(ChatFormatting.GOLD));
		}
	}
}
