package com.celestial.hud;

import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;

/** Menú de Celestial: encender cosas, color, tamaño y teclas. */
public class CelestialScreen extends Screen {
	private static final int[] COLORS = {
			0x00D9FF, 0x70E5FF, 0xFFFFFF, 0xB388FF, 0xFF66C4, 0xFF5555, 0xFFC83D, 0x55FF88};

	private final Screen parent;
	private EditBox hex;

	public CelestialScreen(Screen parent) {
		super(Component.literal("Celestial Client"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		HudConfig c = CelestialHud.config();
		toggle(0, "hud", () -> c.visible, () -> c.visible = !c.visible);
		toggle(1, "fps", () -> c.fps, () -> c.fps = !c.fps);
		toggle(2, "cps", () -> c.cps, () -> c.cps = !c.cps);
		toggle(3, "coords", () -> c.coords, () -> c.coords = !c.coords);
		toggle(4, "facing", () -> c.facing, () -> c.facing = !c.facing);
		toggle(5, "ping", () -> c.ping, () -> c.ping = !c.ping);
		toggle(6, "clock", () -> c.clock, () -> c.clock = !c.clock);
		toggle(7, "keystrokes", () -> c.keystrokes, () -> c.keystrokes = !c.keystrokes);
		toggle(8, "armor", () -> c.armor, () -> c.armor = !c.armor);
		toggle(9, "effects", () -> c.effects, () -> c.effects = !c.effects);
		toggle(10, "sprint", () -> c.toggleSprint, () -> c.toggleSprint = !c.toggleSprint);
		toggle(11, "menus", () -> c.styledMenus, () -> c.styledMenus = !c.styledMenus);

		button(0, 4, 1, Component.translatable("menu.celestialhud.color"), () -> {
			int next = 0;
			for (int i = 0; i < COLORS.length; i++) {
				if (COLORS[i] == c.accent) {
					next = (i + 1) % COLORS.length;
				}
			}
			c.accent = COLORS[next];
			c.save();
			hex.setValue(String.format("%06X", c.accent));
		});

		hex = new EditBox(font, column(1), row(4), columnWidth(), 20, Component.literal("HEX"));
		hex.setMaxLength(6);
		hex.setValue(String.format("%06X", c.accent));
		hex.setResponder(text -> {
			if (text.matches("[0-9a-fA-F]{6}")) {
				int color = Integer.parseInt(text, 16);
				if (color != c.accent) {
					c.accent = color;
					c.save();
				}
			}
		});
		addRenderableWidget(hex);

		button(2, 4, 1, Component.translatable("menu.celestialhud.opacity", c.opacity), () -> {
			c.opacity = c.opacity >= 100 ? 0 : c.opacity + 20;
			saveAndRefresh();
		});
		button(0, 5, 1, Component.translatable("menu.celestialhud.scale", c.scale), () -> {
			c.scale = c.scale >= 150 ? 75 : c.scale + 25;
			saveAndRefresh();
		});
		button(1, 5, 1, Component.translatable("menu.celestialhud.zoom", c.zoom), () -> {
			c.zoom = c.zoom >= 8 ? 2 : c.zoom + 1;
			saveAndRefresh();
		});
		Button hitboxes = button(2, 5, 1, Component.translatable("menu.celestialhud.hitboxes"),
				CelestialHud::toggleHitboxes);
		hitboxes.active = minecraft.level != null;

		button(0, 6, 1, Component.translatable("menu.celestialhud.positions"),
				() -> minecraft.setScreen(new HudEditorScreen(this)));
		button(1, 6, 1, Component.translatable("menu.celestialhud.keys"),
				() -> minecraft.setScreen(new KeyBindsScreen(this, minecraft.options)));
		button(2, 6, 1, Component.translatable("menu.celestialhud.done"), this::onClose);
	}

	private void toggle(int index, String name, BooleanSupplier value, Runnable change) {
		Component label = Component.translatable("menu.celestialhud." + name).append(": ")
				.append(Component.translatable(value.getAsBoolean() ? "options.on" : "options.off"));
		button(index % 3, index / 3, 1, label, () -> {
			change.run();
			saveAndRefresh();
		});
	}

	private int columnWidth() {
		return Math.min(130, (width - 16) / 3);
	}

	private int column(int column) {
		return width / 2 - (columnWidth() * 3 + 4) / 2 + column * (columnWidth() + 2);
	}

	private int row(int row) {
		return 32 + row * 24;
	}

	private Button button(int column, int row, int span, Component label, Runnable action) {
		return addRenderableWidget(Button.builder(label, b -> action.run())
				.bounds(column(column), row(row), columnWidth() * span, 20).build());
	}

	private void saveAndRefresh() {
		CelestialHud.config().save();
		rebuildWidgets();
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(font, title, width / 2, 14, Theme.accent(CelestialHud.config()));
		graphics.fill(column(0), 27, column(2) + columnWidth(), 28, Theme.accent(CelestialHud.config()));
	}

	@Override
	public void onClose() {
		CelestialHud.config().save();
		minecraft.setScreen(parent);
	}
}
