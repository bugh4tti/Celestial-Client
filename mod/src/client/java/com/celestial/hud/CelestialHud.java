package com.celestial.hud;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

public class CelestialHud implements ClientModInitializer {
	public static final String ID = "celestialhud";
	private static HudConfig config;
	private static KeyMapping toggleKey;

	@Override
	public void onInitializeClient() {
		config = HudConfig.load();

		KeyMapping.Category category = KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath(ID, "main"));
		toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.celestialhud.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, category));

		HudElementRegistry.addLast(ResourceLocation.fromNamespaceAndPath(ID, "info"), new InfoHud());

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (toggleKey.consumeClick()) {
				toggle();
			}
		});

		// Para celulares sin teclado: escribir /celestial en el chat
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) ->
				dispatcher.register(ClientCommandManager.literal("celestial").executes(context -> {
					toggle();
					context.getSource().sendFeedback(Component.translatable(
							isVisible() ? "message.celestialhud.on" : "message.celestialhud.off"));
					return 1;
				})));
	}

	private static void toggle() {
		config.visible = !config.visible;
		config.save();
	}

	public static boolean isVisible() {
		return config.visible;
	}

	public static KeyMapping toggleKey() {
		return toggleKey;
	}
}
