package com.celestial.hud.mixin;

import com.celestial.hud.CelestialHud;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void celestial$zoom(Camera camera, float partialTick, boolean useFovSetting,
			CallbackInfoReturnable<Float> info) {
		float divisor = CelestialHud.zoomDivisor();
		if (useFovSetting && divisor > 1.0F) {
			info.setReturnValue(info.getReturnValueF() / divisor);
		}
	}
}
