package com.celestial.hud.test;

import com.celestial.hud.CelestialHud;
import com.celestial.hud.CelestialScreen;
import com.celestial.hud.ClickCounter;
import com.celestial.hud.HudEditorScreen;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

/** Abre el juego de verdad y usa los menús, las teclas y el HUD. */
@SuppressWarnings("UnstableApiUsage")
public class HudGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		context.waitTicks(40);
		context.takeScreenshot("01-inicio");
		context.setScreen(() -> new OptionsScreen(new TitleScreen(), net.minecraft.client.Minecraft.getInstance().options));
		context.waitTicks(5);
		context.takeScreenshot("02-opciones");
		context.setScreen(() -> new CelestialScreen(new TitleScreen()));
		context.waitTicks(5);
		context.takeScreenshot("03-menu-sin-mundo");
		context.setScreen(() -> new HudEditorScreen(new TitleScreen()));
		context.waitTicks(5);
		context.takeScreenshot("04-editor-sin-mundo");
		context.setScreen(TitleScreen::new);

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			world.getServer().runCommand("item replace entity @p armor.head with diamond_helmet");
			world.getServer().runCommand("item replace entity @p armor.chest with iron_chestplate");
			world.getServer().runCommand("effect give @p speed 120 1");
			world.getServer().runCommand("execute at @p run summon pig ~ ~ ~5 {NoAI:1b}");
			context.waitTicks(40);
			context.runOnClient(client -> {
				ClickCounter.LEFT.click();
				ClickCounter.RIGHT.click();
			});
			context.runOnClient(client -> client.getToastManager().clear());
			context.waitTicks(2);
			context.takeScreenshot("05-hud");

			context.getInput().pressKey(CelestialHud.toggleKey());
			context.waitTicks(5);
			check(!CelestialHud.config().visible, "la tecla H oculta el HUD");
			context.getInput().pressKey(CelestialHud.toggleKey());
			context.waitTicks(5);
			check(CelestialHud.config().visible, "la tecla H lo vuelve a mostrar");

			context.getInput().pressKey(CelestialHud.sprintKey());
			context.waitTicks(5);
			check(CelestialHud.config().toggleSprint, "la tecla N activa el autocorrer");
			context.getInput().pressKey(CelestialHud.sprintKey());
			context.getInput().pressKey(CelestialHud.hitboxKey());
			context.waitTicks(10);
			context.takeScreenshot("06-hitboxes");
			context.getInput().pressKey(CelestialHud.hitboxKey());

			context.getInput().holdKey(CelestialHud.zoomKey());
			context.waitTicks(10);
			check(CelestialHud.zoomDivisor() > 1, "el zoom se activa");
			context.takeScreenshot("07-zoom");
			context.getInput().releaseKey(CelestialHud.zoomKey());

			context.getInput().pressKey(CelestialHud.menuKey());
			context.waitTicks(10);
			check(context.computeOnClient(client -> client.screen instanceof CelestialScreen), "la tecla abre el menú");
			context.takeScreenshot("08-menu");
			context.clickScreenButton("menu.celestialhud.color");
			context.waitTicks(5);
			check(CelestialHud.config().accent != 0x00D9FF, "el color cambia");

			context.setScreen(() -> new HudEditorScreen(null));
			context.waitTicks(10);
			context.runOnClient(client -> {
				MouseButtonEvent start = new MouseButtonEvent(12, 12, new MouseButtonInfo(0, 0));
				MouseButtonEvent end = new MouseButtonEvent(200, 60, new MouseButtonInfo(0, 0));
				client.screen.mouseClicked(start, false);
				client.screen.mouseDragged(end, 188, 48);
				client.screen.mouseReleased(end);
			});
			check(CelestialHud.config().infoX > 0.3F, "se puede arrastrar el HUD");
			context.waitTicks(5);
			context.takeScreenshot("09-editor");

			context.runOnClient(client -> client.player.connection.sendCommand("celestial"));
			context.setScreen(() -> null);
			context.waitTicks(10);
			context.takeScreenshot("10-comando-abre-menu");
			check(context.computeOnClient(client -> client.screen instanceof CelestialScreen), "/celestial abre el menú");

			// El botón de configuración que usa Mod Menu
			context.setScreen(() -> FabricLoader.getInstance()
					.getEntrypoints("modmenu", ModMenuApi.class).stream()
					.filter(api -> api.getClass().getName().startsWith("com.celestial"))
					.findFirst().orElseThrow()
					.getModConfigScreenFactory().create(null));
			context.waitTicks(5);
			check(context.computeOnClient(client -> client.screen instanceof CelestialScreen), "Mod Menu abre el menú");
			context.setScreen(() -> null);
		}
	}

	private static void check(boolean condition, String what) {
		if (!condition) {
			throw new AssertionError("Fallo: " + what);
		}
	}
}
