package de.carve.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.carve.Visual;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hand Position: moves, resizes and optionally spins the first-person hand. Idea from Astolfo Visuals. */
@Mixin(targets = "net.minecraft.client.renderer.ItemInHandRenderer")
abstract class HandPositionMixin {
    private boolean snow$moved;

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), require = 0)
    private void snow$move(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand, float swing,
                           ItemStack item, float equip, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        snow$moved = Visual.on("Hand Position");
        if (!snow$moved) return;
        boolean main = hand == InteractionHand.MAIN_HAND;
        int side = (player.getMainArm() == HumanoidArm.RIGHT) == main ? 1 : -1;
        float size = Visual.option("Hand Position", "Size");
        // the spot where the item sits, so size and spin happen around it
        float px = side * 0.56f, py = -0.52f, pz = -0.72f;
        pose.pushPose();
        pose.translate(px + side * Visual.option("Hand Position", "X") / 10, py + Visual.option("Hand Position", "Y") / 10,
                pz + Visual.option("Hand Position", "Z") / 10);
        if (Visual.option("Hand Position", "Spin") == 1 && swing > 0) pose.mulPose(Axis.XP.rotationDegrees(-360 * swing));
        pose.scale(size, size, size);
        pose.translate(-px, -py, -pz);
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"), require = 0)
    private void snow$restore(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand, float swing,
                              ItemStack item, float equip, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        if (snow$moved) pose.popPose();
        snow$moved = false;
    }
}
