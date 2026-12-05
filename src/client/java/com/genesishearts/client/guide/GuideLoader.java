package com.genesishearts.client.guide;

import com.genesishearts.GenesisHearts;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

/**
 * Reads every {@code assets/<namespace>/guide/*.json} file from the active resource packs.
 * Done each time the guide opens, so edits show up after F3+T without restarting.
 */
public final class GuideLoader {
	private GuideLoader() {}

	public static List<GuideTab> load() {
		Map<Identifier, Resource> files = Minecraft.getInstance().getResourceManager()
			.listResources("guide", id -> id.getPath().endsWith(".json"));
		List<GuideTab> tabs = new ArrayList<>();
		for (Map.Entry<Identifier, Resource> file : files.entrySet()) {
			try (Reader reader = file.getValue().openAsReader()) {
				tabs.add(GuideTab.parse(file.getKey(), JsonParser.parseReader(reader).getAsJsonObject()));
			} catch (Exception e) {
				GenesisHearts.LOGGER.warn("Skipping guide tab {}: {}", file.getKey(), e.getMessage());
			}
		}
		tabs.sort(Comparator.comparingInt(GuideTab::order).thenComparing(tab -> tab.id().toString()));
		return tabs;
	}
}
