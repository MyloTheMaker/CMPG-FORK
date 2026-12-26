package net.cpgs.mixin;

import net.cpgs.ui.SkinCycleController;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Minecraft.class})
public abstract class MinecraftSkinCycleMixin {
   @Inject(
      method = {"runTick"},
      at = {@At("TAIL")},
      remap = true
   )
   private void cpgsrandom$tickCycle(CallbackInfo var1) {
      SkinCycleController.tick();
   }
}
