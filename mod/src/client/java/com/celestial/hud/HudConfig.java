package com.celestial.hud;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Recuerda si el HUD está visible. Un archivo roto o ilegible nunca cierra el juego. */
final class HudConfig {
	private static final Logger LOG = LoggerFactory.getLogger("Celestial HUD");

	boolean visible = true;

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("celestialhud.properties");
	}

	static HudConfig load() {
		HudConfig config = new HudConfig();
		if (Files.exists(file())) {
			try (Reader reader = Files.newBufferedReader(file())) {
				Properties properties = new Properties();
				properties.load(reader);
				config.visible = !"false".equals(properties.getProperty("visible"));
			} catch (IOException | IllegalArgumentException e) {
				LOG.warn("No se pudo leer la configuracion, se usan los valores por defecto", e);
			}
		}
		return config;
	}

	void save() {
		Properties properties = new Properties();
		properties.setProperty("visible", Boolean.toString(visible));
		try (Writer writer = Files.newBufferedWriter(file())) {
			properties.store(writer, "Celestial HUD");
		} catch (IOException e) {
			LOG.warn("No se pudo guardar la configuracion", e);
		}
	}
}
