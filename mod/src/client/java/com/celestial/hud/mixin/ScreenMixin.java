package com.celestial.hud.mixin;

import com.celestial.hud.CelestialHud;
import com.celestial.hud.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public class ScreenMixin {
	@Shadow
	public int width;
	@Shadow
	public int height;

	@Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
	private void celestial$background(GuiGraphics graphics, float partialTick, CallbackInfo info) {
		if (CelestialHud.config().styledMenus) {
			Theme.menuBackground(graphics, width, height);
			info.cancel();
		}
	}
}
