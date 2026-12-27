package de.carve.mixin;

import de.carve.Visual;
import net.minecraft.client.renderer.Projection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Aspect Ratio: stretches the world picture. Adapted from Astolfo Visuals (GPL-3.0). */
@Mixin(Projection.class)
abstract class AspectMixin {
    // the fourth float argument is the width
    @ModifyVariable(method = "setupPerspective", at = @At("HEAD"), argsOnly = true, ordinal = 3, require = 0)
    private float snow$width(float width, float near, float far, float fov, float original, float height) {
        return Visual.on("Aspect Ratio") && height > 0 ? height * Visual.aspect() : width;
    }
}
