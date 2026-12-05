package com.genesishearts.agelock;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * The Tools ages after Wood. Each one needs, all with gear from the age before it: blocks mined with the right tool,
 * hostile mobs killed with a weapon, and raw resources of the new tier picked up.
 */
public enum ToolAge {
	STONE("stone", "wooden_tools", 150, 10, "minecraft:cobblestone", 64),
	COPPER("copper", "stone_tools", 400, 25, "minecraft:raw_copper", 32),
	IRON("iron", "copper_tools", 1000, 50, "minecraft:raw_iron", 32),
	DIAMOND("diamond", "iron_tools", 2500, 100, "genesis:raw_diamond", 12),
	NETHERITE("netherite", "diamond_tools", 5000, 150, "genesis:raw_netherite", 4);

	public final String name;
	/** Tools of the previous age (a Genesis item tag); these are what count toward this age. */
	public final TagKey<Item> previousTools;
	public final int blocks;
	public final int kills;
	public final Identifier resourceId;
	public final int resources;

	ToolAge(String name, String previousTools, int blocks, int kills, String resource, int resources) {
		this.name = name;
		this.previousTools = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("genesis", previousTools));
		this.blocks = blocks;
		this.kills = kills;
		this.resourceId = Identifier.parse(resource);
		this.resources = resources;
	}

	/** The Genesis age (advancement) this unlocks. */
	public Identifier ageId() {
		return Identifier.fromNamespaceAndPath("genesis", "age/tools/" + this.name);
	}

	public Item resource() {
		return BuiltInRegistries.ITEM.getValue(this.resourceId);
	}

	/** Keys in the synced progress map. */
	public String key(String counter) {
		return this.name + "." + counter;
	}

	public String translationKey() {
		return "age.genesis.tools." + this.name;
	}
}
