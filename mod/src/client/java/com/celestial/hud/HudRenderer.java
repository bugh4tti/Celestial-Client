package com.celestial.hud;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Dibuja los bloques del HUD, tanto en partida como en el editor de posiciones. */
final class HudRenderer {
	enum Block { INFO, KEYS, ARMOR, EFFECTS }

	record Bounds(int x, int y, int width, int height) {
		boolean contains(double px, double py) {
			return px >= x && px < x + width && py >= y && py < y + height;
		}
	}

	private static final int WHITE = 0xFFFFFFFF;
	private static final EquipmentSlot[] ARMOR = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

	private HudRenderer() {
	}

	static void renderInGame(GuiGraphics graphics) {
		Minecraft client = Minecraft.getInstance();
		if (!CelestialHud.config().visible || client.player == null || client.options.hideGui
				|| client.getDebugOverlay().showDebugScreen() || client.screen instanceof HudEditorScreen) {
			return;
		}
		for (Block block : Block.values()) {
			render(graphics, block, false);
		}
	}

	/** Devuelve el lugar que ocupa el bloque, o null si no hay nada que mostrar. */
	static Bounds render(GuiGraphics graphics, Block block, boolean editing) {
		HudConfig config = CelestialHud.config();
		Minecraft client = Minecraft.getInstance();
		Font font = client.font;

		List<Component> lines = new ArrayList<>();
		List<ItemStack> armor = new ArrayList<>();
		int width;
		int height;

		switch (block) {
			case INFO -> infoLines(client, config, lines);
			case EFFECTS -> {
				if (config.effects && client.player != null && client.level != null) {
					for (MobEffectInstance effect : client.player.getActiveEffects()) {
						Component name = effect.getEffect().value().getDisplayName().copy()
								.append(effect.getAmplifier() > 0 ? " " + (effect.getAmplifier() + 1) : "");
						lines.add(name.copy().append("  ").append(MobEffectUtil.formatDuration(
								effect, 1.0F, client.level.tickRateManager().tickrate())));
					}
				}
				if (lines.isEmpty() && editing && config.effects) {
					lines.add(Component.translatable("hud.celestialhud.sample_effects"));
				}
			}
			case ARMOR -> {
				if (config.armor && client.player != null) {
					for (EquipmentSlot slot : ARMOR) {
						ItemStack stack = client.player.getItemBySlot(slot);
						if (!stack.isEmpty()) {
							armor.add(stack);
						}
					}
				}
				if (armor.isEmpty() && editing && config.armor) {
					lines.add(Component.translatable("hud.celestialhud.sample_armor"));
				}
			}
			case KEYS -> {
			}
		}

		if (block == Block.KEYS) {
			if (!config.keystrokes) {
				return null;
			}
			width = 62;
			height = 74;
		} else if (!armor.isEmpty()) {
			width = 50;
			height = armor.size() * 18 + 4;
		} else {
			if (lines.isEmpty()) {
				return null;
			}
			width = 0;
			for (Component line : lines) {
				width = Math.max(width, font.width(line));
			}
			width += 12;
			height = lines.size() * (font.lineHeight + 2) + 6;
		}

		float scale = config.scale / 100.0F;
		int scaledWidth = Math.round(width * scale);
		int scaledHeight = Math.round(height * scale);
		float fx = switch (block) {
			case INFO -> config.infoX;
			case KEYS -> config.keysX;
			case ARMOR -> config.armorX;
			case EFFECTS -> config.effectsX;
		};
		float fy = switch (block) {
			case INFO -> config.infoY;
			case KEYS -> config.keysY;
			case ARMOR -> config.armorY;
			case EFFECTS -> config.effectsY;
		};
		int x = 4 + Math.round(fx * Math.max(0, graphics.guiWidth() - scaledWidth - 8));
		int y = 4 + Math.round(fy * Math.max(0, graphics.guiHeight() - scaledHeight - 8));

		graphics.pose().pushMatrix();
		graphics.pose().translate((float) x, (float) y);
		graphics.pose().scale(scale, scale);
		if (block == Block.KEYS) {
			keystrokes(graphics, client, config);
		} else {
			graphics.fill(0, 0, width, height, Theme.background(config));
			graphics.fill(0, 0, 2, height, Theme.accent(config));
			if (!armor.isEmpty()) {
				for (int i = 0; i < armor.size(); i++) {
					ItemStack stack = armor.get(i);
					graphics.renderItem(stack, 5, 3 + i * 18);
					if (stack.isDamageableItem()) {
						String left = Integer.toString(stack.getMaxDamage() - stack.getDamageValue());
						graphics.drawString(font, left, 24, 7 + i * 18, WHITE, true);
					}
				}
			} else {
				for (int i = 0; i < lines.size(); i++) {
					graphics.drawString(font, lines.get(i), 7, 4 + i * (font.lineHeight + 2), WHITE, true);
				}
			}
		}
		graphics.pose().popMatrix();
		return new Bounds(x, y, scaledWidth, scaledHeight);
	}

	private static void infoLines(Minecraft client, HudConfig config, List<Component> lines) {
		if (config.fps) {
			lines.add(line(config, "FPS", Integer.toString(client.getFps())));
		}
		if (config.cps) {
			lines.add(line(config, "CPS", ClickCounter.LEFT.perSecond() + " | " + ClickCounter.RIGHT.perSecond()));
		}
		if (config.coords) {
			BlockPos pos = client.player == null ? BlockPos.ZERO : client.player.blockPosition();
			lines.add(line(config, "XYZ", pos.getX() + " " + pos.getY() + " " + pos.getZ()));
		}
		if (config.facing) {
			String direction = client.player == null ? "north" : client.player.getDirection().getName();
			lines.add(Component.translatable("hud.celestialhud.facing").withColor(config.accent)
					.append(" ").append(Component.translatable("hud.celestialhud." + direction).withColor(0xFFFFFF)));
		}
		if (config.ping) {
			PlayerInfo info = client.player == null || client.getConnection() == null
					? null : client.getConnection().getPlayerInfo(client.player.getUUID());
			lines.add(line(config, "Ping", (info == null ? 0 : info.getLatency()) + " ms"));
		}
		if (config.clock) {
			lines.add(Component.translatable("hud.celestialhud.time").withColor(config.accent)
					.append(" ").append(Component.literal(LocalTime.now().format(CLOCK)).withColor(0xFFFFFF)));
		}
	}

	private static Component line(HudConfig config, String label, String value) {
		return Component.literal(label).withColor(config.accent)
				.append(Component.literal(" " + value).withColor(0xFFFFFF));
	}

	private static void keystrokes(GuiGraphics graphics, Minecraft client, HudConfig config) {
		cell(graphics, client, config, "W", client.options.keyUp.isDown(), 21, 0, 20, 18);
		cell(graphics, client, config, "A", client.options.keyLeft.isDown(), 0, 19, 20, 18);
		cell(graphics, client, config, "S", client.options.keyDown.isDown(), 21, 19, 20, 18);
		cell(graphics, client, config, "D", client.options.keyRight.isDown(), 42, 19, 20, 18);
		cell(graphics, client, config, "LMB", client.options.keyAttack.isDown(), 0, 38, 30, 18);
		cell(graphics, client, config, "RMB", client.options.keyUse.isDown(), 32, 38, 30, 18);
		cell(graphics, client, config, "___", client.options.keyJump.isDown(), 0, 57, 62, 17);
	}

	private static void cell(GuiGraphics graphics, Minecraft client, HudConfig config, String text,
			boolean pressed, int x, int y, int width, int height) {
		graphics.fill(x, y, x + width, y + height, pressed ? Theme.accent(config) : Theme.background(config));
		graphics.drawString(client.font, text, x + (width - client.font.width(text)) / 2,
				y + (height - 8) / 2, pressed ? 0xFF061629 : WHITE, false);
	}
}
