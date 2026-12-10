package dev.basefinder.mixin;

import dev.basefinder.BaseFinder;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures relevant sound packets so BaseFinder can detect storage / amethyst activity.
 */
@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {

    @Inject(method = "onPlaySound", at = @At("HEAD"))
    private void basefinder$onPlaySound(PlaySoundS2CPacket packet, CallbackInfo ci) {
        BaseFinder.onPlaySound(packet);
    }

    @Inject(method = "onPlaySoundFromEntity", at = @At("HEAD"))
    private void basefinder$onPlaySoundFromEntity(PlaySoundFromEntityS2CPacket packet, CallbackInfo ci) {
        BaseFinder.onPlaySoundFromEntity(packet);
    }
}
