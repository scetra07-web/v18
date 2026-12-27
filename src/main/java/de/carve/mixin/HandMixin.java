package de.carve.mixin;

import de.carve.Knife;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Takes the sword out of the first-person hand while the butterfly knife is shown, so your bare arm
 * is drawn. If that is not possible the whole hand is hidden instead.
 */
@Mixin(targets = "net.minecraft.client.renderer.ItemInHandRenderer")
abstract class HandMixin {
    @Inject(method = {"renderHandsWithItems", "submitHandsWithItems"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void snow$takeSword(CallbackInfo ci) {
        if (Knife.wanted() && !Knife.takeSword(this)) ci.cancel();
    }

    @Inject(method = {"renderHandsWithItems", "submitHandsWithItems"}, at = @At("RETURN"), require = 0)
    private void snow$giveBack(CallbackInfo ci) {
        Knife.giveBack(this);
    }
}
