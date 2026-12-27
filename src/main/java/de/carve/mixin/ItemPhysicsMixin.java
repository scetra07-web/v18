package de.carve.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.carve.Visual;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.WeakHashMap;

/** Item Physics: dropped items tumble and lie flat. Adapted from Astolfo Visuals (GPL-3.0). */
@Mixin(ItemEntityRenderer.class)
abstract class ItemPhysicsMixin {
    private static final Map<ItemEntityRenderState, ItemEntity> snow$items = new WeakHashMap<>();

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",
            at = @At("TAIL"), require = 0)
    private void snow$remember(ItemEntity item, ItemEntityRenderState state, float partial, CallbackInfo ci) {
        snow$items.put(state, item);
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void snow$physics(ItemEntityRenderState state, PoseStack pose, SubmitNodeCollector collector,
                              CameraRenderState camera, CallbackInfo ci) {
        ItemEntity item = snow$items.get(state);
        if (!Visual.on("Item Physics") || item == null || item.getItem().isEmpty()) return;
        boolean block = item.getItem().getItem() instanceof BlockItem;
        float scale = Visual.option("Item Physics", "Size");
        float age = (item.getAge() + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true))
                * Visual.option("Item Physics", "Speed") * 10.0f;
        pose.pushPose();
        pose.scale(scale, scale, scale);
        pose.translate(0.0f, block ? 0.05f : 0.0f, 0.0f);
        if (!item.onGround()) {
            pose.mulPose(Axis.XP.rotationDegrees(age));
            pose.mulPose(Axis.YP.rotationDegrees(age));
            if (!block) pose.mulPose(Axis.ZP.rotationDegrees(age));
        } else if (block) {
            pose.mulPose(Axis.YP.rotationDegrees(item.getId() * 45.0f));
        } else {
            pose.mulPose(Axis.XP.rotationDegrees(90.0f));
            pose.mulPose(Axis.ZP.rotationDegrees(item.getId() * 73.0f));
        }
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
        ci.cancel();
    }
}
