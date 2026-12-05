package com.genesishearts.client.guide;

import com.genesishearts.Vitality;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;

/** A client-side check used for tab checkmarks and spoiler locks. */
public sealed interface GuideCondition {
	boolean test(LocalPlayer player);

	/** True once the player has unlocked at least this many Vitality ages. */
	record VitalityTier(int tier) implements GuideCondition {
		@Override
		public boolean test(LocalPlayer player) {
			return unlockedTiers(player) >= this.tier;
		}
	}

	/**
	 * True once the player has completed an advancement (Genesis ages are advancements).
	 * Only works for advancements the server sends to the client, i.e. ones with a display.
	 */
	record Advancement(Identifier id) implements GuideCondition {
		@Override
		public boolean test(LocalPlayer player) {
			var advancements = player.connection.getAdvancements();
			AdvancementHolder holder = advancements.get(this.id);
			if (holder == null) {
				return false;
			}
			AdvancementProgress progress = advancements.progress().get(holder);
			return progress != null && progress.isDone();
		}
	}

	static GuideCondition parse(JsonObject json) {
		if (json.has("vitality_tier")) {
			return new VitalityTier(json.get("vitality_tier").getAsInt());
		}
		if (json.has("advancement")) {
			return new Advancement(Identifier.parse(json.get("advancement").getAsString()));
		}
		throw new JsonParseException("Condition needs 'vitality_tier' or 'advancement'");
	}

	/** Unlocked Vitality ages, worked out from the (server-synced) max health. */
	static int unlockedTiers(LocalPlayer player) {
		int hearts = Math.round(player.getMaxHealth() / 2.0F);
		int unlocked = 0;
		for (Vitality v : Vitality.values()) {
			if (hearts >= v.maxHearts) {
				unlocked = v.tier;
			}
		}
		return unlocked;
	}
}
