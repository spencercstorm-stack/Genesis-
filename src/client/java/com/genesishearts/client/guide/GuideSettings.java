package com.genesishearts.client.guide;

import com.genesishearts.GenesisHearts;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** Client-side guide preferences, saved to {@code config/genesis_hearts_client.properties}. */
public final class GuideSettings {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("genesis_hearts_client.properties");
	private static boolean loaded;
	private static boolean cleanFont;

	private GuideSettings() {}

	public static boolean cleanFont() {
		load();
		return cleanFont;
	}

	public static void setCleanFont(boolean value) {
		load();
		cleanFont = value;
		save();
	}

	private static void load() {
		if (loaded) {
			return;
		}
		loaded = true;
		if (!Files.exists(FILE)) {
			return;
		}
		Properties props = new Properties();
		try (Reader reader = Files.newBufferedReader(FILE)) {
			props.load(reader);
			cleanFont = Boolean.parseBoolean(props.getProperty("guide.clean_font", "false"));
		} catch (IOException e) {
			GenesisHearts.LOGGER.warn("Couldn't read {}: {}", FILE, e.getMessage());
		}
	}

	private static void save() {
		Properties props = new Properties();
		props.setProperty("guide.clean_font", Boolean.toString(cleanFont));
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(FILE)) {
				props.store(writer, "Genesis Hearts+ client settings");
			}
		} catch (IOException e) {
			GenesisHearts.LOGGER.warn("Couldn't save {}: {}", FILE, e.getMessage());
		}
	}
}
