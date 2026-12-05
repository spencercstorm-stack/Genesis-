package com.genesishearts.backpack;

import com.genesishearts.GenesisHearts;
import net.minecraft.resources.Identifier;

/** The five Storage ages, one backpack each. A tier is worn only once its age is unlocked. */
public enum BackpackTier {
	POUCH(1, "pouch", 9),
	SATCHEL(2, "satchel", 18),
	BACKPACK(3, "backpack", 27),
	EXPLORER(4, "explorer", 36),
	VOIDPACK(5, "voidpack", 54);

	/** Biggest pack size; every storage menu reserves this many backpack slots. */
	public static final int MAX_SLOTS = 54;

	public final int tier;
	public final String name;
	public final int slots;

	BackpackTier(int tier, String name, int slots) {
		this.tier = tier;
		this.name = name;
		this.slots = slots;
	}

	/** Advancement created by Genesis Framework for this Storage age. */
	public Identifier ageId() {
		return GenesisHearts.id("age/storage/" + name);
	}

	/** Chest-style rows for the B-key screen. */
	public int rows() {
		return slots / 9;
	}

	public static BackpackTier byTier(int tier) {
		return values()[tier - 1];
	}
}
