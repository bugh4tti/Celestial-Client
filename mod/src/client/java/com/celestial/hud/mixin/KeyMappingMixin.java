package com.celestial.hud.mixin;

import com.celestial.hud.ClickCounter;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
public class KeyMappingMixin {
	@Inject(method = "click", at = @At("HEAD"))
	private static void celestial$countClicks(InputConstants.Key key, CallbackInfo info) {
		Minecraft client = Minecraft.getInstance();
		if (key.equals(KeyBindingHelper.getBoundKeyOf(client.options.keyAttack))) {
			ClickCounter.LEFT.click();
		}
		if (key.equals(KeyBindingHelper.getBoundKeyOf(client.options.keyUse))) {
			ClickCounter.RIGHT.click();
		}
	}
}
