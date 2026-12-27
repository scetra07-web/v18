package de.carve.mixin;

import de.carve.Visual;
import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Custom Time: only changes the time of day you see. Adapted from Astolfo Visuals (GPL-3.0). */
@Mixin(ClientClockManager.class)
abstract class TimeMixin {
    @Inject(method = "getTotalTicks", at = @At("HEAD"), cancellable = true, require = 0)
    private void snow$time(Holder<WorldClock> clock, CallbackInfoReturnable<Long> cir) {
        if (clock.is(WorldClocks.OVERWORLD) && Visual.on("Custom Time")) cir.setReturnValue(Visual.dayTicks());
    }
}
