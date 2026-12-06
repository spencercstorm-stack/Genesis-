package com.genesishearts.client;

import com.genesishearts.GenesisHearts;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;

public class GenesisHeartsClient implements ClientModInitializer {
	static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(GenesisHearts.id("main"));

	/** Opens the guide. Rebindable in Options > Controls. */
	public static final KeyMapping GUIDE_KEY = new KeyMapping("key.genesis_hearts.guide", InputConstants.KEY_G, CATEGORY);

	@Override
	public void onInitializeClient() {
		// Cracked-heart rendering is done in HudMixin; the cracked count is synced via the CRACKED attachment.
		MenuScreens.register(GenesisHearts.CAMPFIRE_MENU, CampfireScreen::new);
		MenuScreens.register(GenesisHearts.ENCHANTER_MENU, EnchanterScreen::new);
		KeyMappingHelper.registerKeyMapping(GUIDE_KEY);
		KeyMappingHelper.registerKeyMapping(ToolTracker.PIN_KEY);
		ToolTracker.init();
		BackpackClient.init();
		// Genesis syncs which items are still age-locked for this player; locked gear uses the same check on both sides.
		com.genesishearts.agelock.AgeLocks.clientUnlocked =
			stack -> {
				var ages = dev.mariany.genesisframework.client.GenesisFrameworkClient.getAgeManager();
				return ages == null || ages.isUnlocked(stack);
			};
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (GUIDE_KEY.consumeClick()) {
				if (client.player != null && client.gui.screen() == null) {
					client.gui.setScreen(new GuideScreen(false));
				}
			}
		});
	}
}
