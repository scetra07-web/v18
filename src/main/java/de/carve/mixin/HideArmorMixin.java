package de.carve.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.carve.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hides the armor of your own player, only on your screen. */
@Mixin(HumanoidArmorLayer.class)
abstract class HideArmorMixin {
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void snow$hideArmor(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidRenderState state,
                                float yRot, float xRot, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (Settings.on("Hide Armor") && mc.player != null
                && state instanceof AvatarRenderState avatar && avatar.id == mc.player.getId()) ci.cancel();
    }
}
