package com.genesishearts.backpack;

import net.minecraft.world.entity.player.Inventory;

/**
 * Added to every menu by a mixin. Any menu that shows the player's inventory (crafting, furnaces, chests, anvils,
 * villagers, ...) gets the worn backpack's 54 slots appended at the end; only as many as the pack holds are switched on.
 */
public interface BackpackMenuHolder {
	/** Index of the first backpack slot, or -1 when this menu has none. */
	int genesisHearts$backpackStart();

	/** Size of the backpack worn right now (0 if none). */
	int genesisHearts$backpackCapacity();

	/** Size of the window the panels sit beside (set by the screen; defaults to a standard 176x166 window). */
	int genesisHearts$windowWidth();

	int genesisHearts$windowHeight();

	void genesisHearts$setWindowSize(int width, int height);

	/** True for storage (chests, shulker boxes, hoppers, dispensers, pack animals): its slots can be unpacked into. */
	boolean genesisHearts$hasContainer();

	/** True for screens with a recipe book, which opens where the left panel sits. */
	boolean genesisHearts$besideRecipeBook();

	/**
	 * Adds the backpack slots if this menu showed the player's inventory and doesn't have them yet. Called once the menu
	 * is fully built: on the server just before it's sent to the player, on the client when its screen is made.
	 */
	void genesisHearts$attachPending();

	/**
	 * Appends the backpack slots now. Only for menus that need them before {@link #genesisHearts$attachPending()} would
	 * run (the survival inventory, which is never opened like other menus).
	 *
	 * @param inventoryFrom first of the 36 player inventory slots
	 */
	void genesisHearts$attachBackpack(Inventory inventory, int inventoryFrom, boolean hasContainer, boolean besideRecipeBook);

	/** Moves the backpack slots to fit the pack worn right now. Client only; positions don't matter on the server. */
	void genesisHearts$layoutBackpack();

	/** Moves everything out of the backpack, into the open container or the player's inventory. */
	void genesisHearts$unpack(boolean intoContainer);
}
