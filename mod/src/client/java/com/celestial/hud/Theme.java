package com.celestial.hud;

import net.minecraft.client.gui.GuiGraphics;

/** Colores de Celestial, a partir del color elegido por la persona. */
public final class Theme {
	private static final int NIGHT = 0x061629;

	private Theme() {
	}

	static int accent(HudConfig config) {
		return 0xFF000000 | config.accent;
	}

	static int background(HudConfig config) {
		return (config.opacity * 255 / 100) << 24 | NIGHT;
	}

	/** Fondo de los menús fuera de partida, en lugar del panorama. */
	public static void menuBackground(GuiGraphics graphics, int width, int height) {
		int accent = CelestialHud.config().accent;
		// un tercio del color elegido mezclado con el azul noche
		int r = ((accent >> 16 & 0xFF) + 2 * 0x06) / 3;
		int g = ((accent >> 8 & 0xFF) + 2 * 0x16) / 3;
		int b = ((accent & 0xFF) + 2 * 0x29) / 3;
		graphics.fillGradient(0, 0, width, height, 0xFF000000 | NIGHT, 0xFF000000 | r << 16 | g << 8 | b);
	}
}
