package com.celestial.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Ajustes guardados en config/celestialhud.json. Un archivo roto nunca cierra el juego. */
public final class HudConfig {
	private static final Logger LOG = LoggerFactory.getLogger("Celestial HUD");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public boolean visible = true;
	public boolean fps = true;
	public boolean coords = true;
	public boolean facing = true;
	public boolean ping = true;
	public boolean clock = false;
	public boolean cps = true;
	public boolean keystrokes = true;
	public boolean armor = true;
	public boolean effects = true;
	public boolean toggleSprint = false;
	public boolean styledMenus = true;

	public int accent = 0x00D9FF;
	public int opacity = 60;
	public int scale = 100;
	public int zoom = 4;

	// Posición de cada bloque: 0 = izquierda/arriba, 1 = derecha/abajo
	public float infoX = 0, infoY = 0;
	public float keysX = 0, keysY = 0.55F;
	public float armorX = 1, armorY = 0.65F;
	public float effectsX = 1, effectsY = 0.1F;

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("celestialhud.json");
	}

	static HudConfig load() {
		if (Files.exists(file())) {
			try (Reader reader = Files.newBufferedReader(file())) {
				HudConfig loaded = GSON.fromJson(reader, HudConfig.class);
				if (loaded != null) {
					loaded.sanitize();
					return loaded;
				}
			} catch (IOException | JsonParseException e) {
				LOG.warn("No se pudo leer la configuracion, se usan los valores por defecto", e);
			}
		}
		return new HudConfig();
	}

	private void sanitize() {
		accent &= 0xFFFFFF;
		opacity = Math.clamp(opacity, 0, 100);
		scale = Math.clamp(scale, 50, 200);
		zoom = Math.clamp(zoom, 2, 8);
		infoX = unit(infoX);
		infoY = unit(infoY);
		keysX = unit(keysX);
		keysY = unit(keysY);
		armorX = unit(armorX);
		armorY = unit(armorY);
		effectsX = unit(effectsX);
		effectsY = unit(effectsY);
	}

	private static float unit(float value) {
		return Float.isFinite(value) ? Math.clamp(value, 0.0F, 1.0F) : 0.0F;
	}

	void save() {
		try (Writer writer = Files.newBufferedWriter(file())) {
			GSON.toJson(this, writer);
		} catch (IOException e) {
			LOG.warn("No se pudo guardar la configuracion", e);
		}
	}
}
