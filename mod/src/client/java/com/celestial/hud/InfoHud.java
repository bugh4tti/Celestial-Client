package com.celestial.hud;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Caja arriba a la izquierda con FPS, coordenadas y dirección. */
final class InfoHud implements HudElement {
	// Colores ARGB de Celestial
	private static final int BACKGROUND = 0xA0061629;
	private static final int ACCENT = 0xFF00D9FF;
	private static final int LABEL = 0xFF70E5FF;
	private static final int VALUE = 0xFFFFFFFF;

	@Override
	public void render(GuiGraphics graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (!CelestialHud.isVisible() || client.player == null || client.options.hideGui
				|| client.getDebugOverlay().showDebugScreen()) {
			return;
		}

		BlockPos pos = client.player.blockPosition();
		Component[] labels = {
				Component.literal("FPS"),
				Component.literal("XYZ"),
				Component.translatable("hud.celestialhud.facing")
		};
		Component[] values = {
				Component.literal(Integer.toString(client.getFps())),
				Component.literal(pos.getX() + " " + pos.getY() + " " + pos.getZ()),
				Component.translatable("hud.celestialhud." + client.player.getDirection().getName())
		};

		Font font = client.font;
		int labelWidth = 0;
		int valueWidth = 0;
		for (int i = 0; i < labels.length; i++) {
			labelWidth = Math.max(labelWidth, font.width(labels[i]));
			valueWidth = Math.max(valueWidth, font.width(values[i]));
		}

		int x = 4;
		int y = 4;
		int line = font.lineHeight + 2;
		int width = labelWidth + valueWidth + 16;
		graphics.fill(x, y, x + width, y + labels.length * line + 6, BACKGROUND);
		graphics.fill(x, y, x + 2, y + labels.length * line + 6, ACCENT);
		for (int i = 0; i < labels.length; i++) {
			int textY = y + 4 + i * line;
			graphics.drawString(font, labels[i], x + 6, textY, LABEL, true);
			graphics.drawString(font, values[i], x + 12 + labelWidth, textY, VALUE, true);
		}
	}
}
