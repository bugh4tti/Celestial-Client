package com.celestial.hud.mixin;

import com.celestial.hud.CelestialHud;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LogoRenderer.class)
public class LogoRendererMixin {
	@Inject(method = "renderLogo(Lnet/minecraft/client/gui/GuiGraphics;IFI)V", at = @At("HEAD"), cancellable = true)
	private void celestial$logo(GuiGraphics graphics, int screenWidth, float alpha, int y, CallbackInfo info) {
		if (CelestialHud.config().styledMenus) {
			int width = 180;
			int height = 68;
			int color = (Math.clamp((int) (alpha * 255), 0, 255) << 24) | 0xFFFFFF;
			graphics.blit(RenderPipelines.GUI_TEXTURED, CelestialHud.id("textures/gui/title.png"),
					screenWidth / 2 - width / 2, y - 22, 0, 0, width, height, 900, 340, 900, 340, color);
			info.cancel();
		}
	}
}
