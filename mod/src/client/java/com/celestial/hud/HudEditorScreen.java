package com.celestial.hud;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Arrastra cada bloque del HUD con el dedo o el mouse. */
public class HudEditorScreen extends Screen {
	private final Screen parent;
	private final Map<HudRenderer.Block, HudRenderer.Bounds> bounds = new EnumMap<>(HudRenderer.Block.class);
	private HudRenderer.Block dragging;
	private double grabX;
	private double grabY;

	public HudEditorScreen(Screen parent) {
		super(Component.translatable("menu.celestialhud.positions"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.translatable("menu.celestialhud.done"), b -> onClose())
				.bounds(width / 2 - 102, height - 28, 100, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("menu.celestialhud.reset"), b -> {
			HudConfig c = CelestialHud.config();
			HudConfig d = new HudConfig();
			c.infoX = d.infoX;
			c.infoY = d.infoY;
			c.keysX = d.keysX;
			c.keysY = d.keysY;
			c.armorX = d.armorX;
			c.armorY = d.armorY;
			c.effectsX = d.effectsX;
			c.effectsY = d.effectsY;
			c.save();
		}).bounds(width / 2 + 2, height - 28, 100, 20).build());
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(font, Component.translatable("menu.celestialhud.drag"),
				width / 2, height / 2 - 4, 0xFFFFFFFF);
		bounds.clear();
		for (HudRenderer.Block block : HudRenderer.Block.values()) {
			HudRenderer.Bounds b = HudRenderer.render(graphics, block, true);
			if (b != null) {
				bounds.put(block, b);
				int color = Theme.accent(CelestialHud.config());
				int left = b.x() - 1;
				int top = b.y() - 1;
				int right = b.x() + b.width() + 1;
				int bottom = b.y() + b.height() + 1;
				graphics.fill(left, top, right, top + 1, color);
				graphics.fill(left, bottom - 1, right, bottom, color);
				graphics.fill(left, top, left + 1, bottom, color);
				graphics.fill(right - 1, top, right, bottom, color);
			}
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		for (Map.Entry<HudRenderer.Block, HudRenderer.Bounds> entry : bounds.entrySet()) {
			if (entry.getValue().contains(event.x(), event.y())) {
				dragging = entry.getKey();
				grabX = event.x() - entry.getValue().x();
				grabY = event.y() - entry.getValue().y();
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging == null) {
			return super.mouseDragged(event, dx, dy);
		}
		HudRenderer.Bounds b = bounds.get(dragging);
		if (b == null) {
			return true;
		}
		float x = fraction(event.x() - grabX - 4, width - b.width() - 8);
		float y = fraction(event.y() - grabY - 4, height - b.height() - 8);
		HudConfig c = CelestialHud.config();
		switch (dragging) {
			case INFO -> {
				c.infoX = x;
				c.infoY = y;
			}
			case KEYS -> {
				c.keysX = x;
				c.keysY = y;
			}
			case ARMOR -> {
				c.armorX = x;
				c.armorY = y;
			}
			case EFFECTS -> {
				c.effectsX = x;
				c.effectsY = y;
			}
		}
		return true;
	}

	private static float fraction(double position, int space) {
		return space <= 0 ? 0 : (float) Math.clamp(position / space, 0.0, 1.0);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging != null) {
			dragging = null;
			CelestialHud.config().save();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public void onClose() {
		CelestialHud.config().save();
		minecraft.setScreen(parent);
	}
}
