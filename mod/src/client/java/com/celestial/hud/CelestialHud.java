package com.celestial.hud;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

public class CelestialHud implements ClientModInitializer {
	public static final String ID = "celestialhud";
	private static HudConfig config;
	private static KeyMapping menuKey;
	private static KeyMapping toggleKey;
	private static KeyMapping zoomKey;
	private static KeyMapping hitboxKey;
	private static KeyMapping sprintKey;
	private static boolean sprinting;
	private static boolean openMenuNextTick;

	@Override
	public void onInitializeClient() {
		config = HudConfig.load();

		KeyMapping.Category category = KeyMapping.Category.register(id("main"));
		menuKey = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT, category);
		toggleKey = key("toggle", GLFW.GLFW_KEY_H, category);
		zoomKey = key("zoom", GLFW.GLFW_KEY_C, category);
		hitboxKey = key("hitboxes", GLFW.GLFW_KEY_B, category);
		sprintKey = key("sprint", GLFW.GLFW_KEY_N, category);

		HudElementRegistry.addLast(id("hud"), (graphics, delta) -> HudRenderer.renderInGame(graphics));

		FabricLoader.getInstance().getModContainer(ID).ifPresent(mod -> ResourceManagerHelper.registerBuiltinResourcePack(
				id("celestial_ui"), mod, Component.translatable("pack.celestialhud.ui"),
				ResourcePackActivationType.DEFAULT_ENABLED));

		ClientTickEvents.END_CLIENT_TICK.register(CelestialHud::tick);

		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof TitleScreen || screen instanceof OptionsScreen) {
				Screens.getButtons(screen).add(Button.builder(Component.literal("Celestial"),
						button -> client.setScreen(new CelestialScreen(screen)))
						.bounds(width - 76, 4, 72, 20).build());
			}
		});

		// Para celulares sin teclado: /celestial abre el menú
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) ->
				dispatcher.register(ClientCommandManager.literal("celestial").executes(context -> {
					openMenuNextTick = true; // el chat se cierra después del comando
					return 1;
				})));
	}

	private static void tick(Minecraft client) {
		while (menuKey.consumeClick()) {
			openMenuNextTick = true;
		}
		while (toggleKey.consumeClick()) {
			config.visible = !config.visible;
			config.save();
		}
		while (hitboxKey.consumeClick()) {
			toggleHitboxes();
		}
		while (sprintKey.consumeClick()) {
			config.toggleSprint = !config.toggleSprint;
			config.save();
			message(client, config.toggleSprint ? "message.celestialhud.sprint_on" : "message.celestialhud.sprint_off");
		}

		if (client.player != null && config.toggleSprint && client.options.keyUp.isDown()) {
			client.options.keySprint.setDown(true);
			sprinting = true;
		} else if (sprinting) {
			client.options.keySprint.setDown(false);
			sprinting = false;
		}

		if (openMenuNextTick && client.screen == null) {
			openMenuNextTick = false;
			client.setScreen(new CelestialScreen(null));
		}
	}

	private static void message(Minecraft client, String translation) {
		if (client.player != null) {
			client.player.displayClientMessage(Component.translatable(translation), true);
		}
	}

	static void toggleHitboxes() {
		Minecraft.getInstance().debugEntries.toggleStatus(DebugScreenEntries.ENTITY_HITBOXES);
	}

	private static KeyMapping key(String name, int code, KeyMapping.Category category) {
		return KeyBindingHelper.registerKeyBinding(
				new KeyMapping("key.celestialhud." + name, InputConstants.Type.KEYSYM, code, category));
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(ID, path);
	}

	public static HudConfig config() {
		return config;
	}

	/** Cuánto se divide el campo de visión mientras se mantiene la tecla de zoom. */
	public static float zoomDivisor() {
		return zoomKey != null && zoomKey.isDown() ? config.zoom : 1.0F;
	}

	public static KeyMapping menuKey() {
		return menuKey;
	}

	public static KeyMapping toggleKey() {
		return toggleKey;
	}

	public static KeyMapping zoomKey() {
		return zoomKey;
	}

	public static KeyMapping sprintKey() {
		return sprintKey;
	}

	public static KeyMapping hitboxKey() {
		return hitboxKey;
	}
}
