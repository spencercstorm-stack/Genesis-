package com.genesishearts;

import net.minecraft.resources.Identifier;

/**
 * The five Vitality tiers, 5 hearts each. Hearts 1-5 are base hearts (tier 0) and can never crack.
 */
public enum Vitality {
	BURNISHED(1, "burnished", 10, Identifier.fromNamespaceAndPath("genesis", "age/tools/copper"), "Copper Tools"),
	KINDLED(2, "kindled", 15, Identifier.fromNamespaceAndPath("genesis", "age/tools/iron"), "Iron Tools"),
	GEMMED(3, "gemmed", 20, Identifier.fromNamespaceAndPath("genesis", "age/tools/diamond"), "Diamond Tools"),
	BLAZING(4, "blazing", 25, Identifier.fromNamespaceAndPath("genesis", "age/story/wither"), "Wither"),
	ECHOING(5, "echoing", 30, Identifier.fromNamespaceAndPath("genesis", "age/story/end"), "End");

	public static final int BASE_HEARTS = 5;

	public final int tier;
	public final String name;
	/** Total max hearts once this tier is unlocked. */
	public final int maxHearts;
	/** Genesis age that must be earned before this tier's Heart Vessel works. */
	public final Identifier prerequisiteAge;
	public final String prerequisiteName;

	Vitality(int tier, String name, int maxHearts, Identifier prerequisiteAge, String prerequisiteName) {
		this.tier = tier;
		this.name = name;
		this.maxHearts = maxHearts;
		this.prerequisiteAge = prerequisiteAge;
		this.prerequisiteName = prerequisiteName;
	}

	/** Advancement created by Genesis Framework for this Vitality age. */
	public Identifier ageId() {
		return GenesisHearts.id("age/vitality/" + name);
	}

	public int minHearts() {
		return this.tier == 1 ? BASE_HEARTS : values()[this.tier - 2].maxHearts;
	}

	public static Vitality byTier(int tier) {
		return values()[tier - 1];
	}

	/** Max hearts for a number of unlocked tiers (0-5). */
	public static int maxHeartsFor(int unlockedTiers) {
		return unlockedTiers == 0 ? BASE_HEARTS : byTier(unlockedTiers).maxHearts;
	}

	/** Which tier a heart (1-based position in the health bar) belongs to; 0 for base hearts. */
	public static int tierOfHeart(int heart) {
		if (heart <= BASE_HEARTS) {
			return 0;
		}
		for (Vitality v : values()) {
			if (heart <= v.maxHearts) {
				return v.tier;
			}
		}
		return ECHOING.tier;
	}

	public String displayName() {
		return Character.toUpperCase(name.charAt(0)) + name.substring(1);
	}
}
