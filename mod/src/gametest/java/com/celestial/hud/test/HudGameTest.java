package com.celestial.hud.test;

import com.celestial.hud.CelestialHud;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.lwjgl.glfw.GLFW;

/** Abre un mundo de verdad y usa el HUD: tecla, comando, F3, F1 y escala grande. */
@SuppressWarnings("UnstableApiUsage")
public class HudGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			context.waitTicks(40);
			check(CelestialHud.isVisible(), "el HUD empieza visible");
			context.takeScreenshot("1-hud-visible");

			context.getInput().pressKey(CelestialHud.toggleKey());
			context.waitTicks(10);
			check(!CelestialHud.isVisible(), "la tecla H lo oculta");
			context.takeScreenshot("2-hud-oculto");

			context.runOnClient(client -> client.player.connection.sendCommand("celestial"));
			context.waitTicks(10);
			check(CelestialHud.isVisible(), "el comando /celestial lo vuelve a mostrar");

			context.getInput().pressKey(GLFW.GLFW_KEY_F3);
			context.waitTicks(10);
			check(context.computeOnClient(client -> client.getDebugOverlay().showDebugScreen()), "F3 se abre");
			context.takeScreenshot("3-con-f3");
			context.getInput().pressKey(GLFW.GLFW_KEY_F3);
			context.runOnClient(client -> client.options.hideGui = true);
			context.waitTicks(10);
			context.takeScreenshot("4-con-f1");
			context.runOnClient(client -> {
				client.options.hideGui = false;
				client.options.guiScale().set(4);
				client.resizeDisplay();
			});
			context.waitTicks(10);
			context.takeScreenshot("5-escala-grande");
		}
	}

	private static void check(boolean condition, String what) {
		if (!condition) {
			throw new AssertionError("Fallo: " + what);
		}
	}
}
