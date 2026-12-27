package net.cpgs.mixin;

import net.cpgs.anim.GunStateTracker;
import net.minecraft.client.network.play.ClientPlayNetHandler;
import net.minecraft.network.play.server.SPlaySoundEffectPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Listens for PortalMod's sounds, the only sign of other players shooting. Works with the volume off, too. */
@Mixin({ClientPlayNetHandler.class})
public abstract class PlayedSoundMixin {
   @Inject(method = {"handleSoundEvent"}, at = {@At("RETURN")})
   private void cpgs$onSound(SPlaySoundEffectPacket packet, CallbackInfo info) {
      GunStateTracker.onSound(packet.getSound(), packet.getX(), packet.getY(), packet.getZ());
   }
}
