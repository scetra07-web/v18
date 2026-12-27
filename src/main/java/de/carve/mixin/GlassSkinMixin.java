package de.carve.mixin;

import de.carve.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Swaps your own skin for a plain white, translucent texture: the real model, so it moves with you. */
@Mixin(LivingEntityRenderer.class)
abstract class GlassSkinMixin {
    private static boolean snow$glass(LivingEntityRenderState state) {
        Minecraft mc = Minecraft.getInstance();
        return Settings.on("Glass Body") && !state.isInvisible && mc.player != null
                && state instanceof AvatarRenderState avatar && avatar.id == mc.player.getId();
    }

    @Inject(method = "getRenderType", at = @At("HEAD"), cancellable = true, require = 0)
    private void snow$type(LivingEntityRenderState state, boolean visible, boolean translucent, boolean glowing,
                           CallbackInfoReturnable<RenderType> cir) {
        if (snow$glass(state)) {
            cir.setReturnValue(RenderTypes.entityTranslucentEmissive(
                    Identifier.fromNamespaceAndPath("snowvisuals", "textures/entity/glass.png")));
        }
    }

    @Inject(method = "getModelTint", at = @At("HEAD"), cancellable = true, require = 0)
    private void snow$tint(LivingEntityRenderState state, CallbackInfoReturnable<Integer> cir) {
        if (snow$glass(state)) cir.setReturnValue(Settings.glass());
    }
}
