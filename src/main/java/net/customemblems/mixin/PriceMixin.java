package net.customemblems.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pico.Price;

@Mixin(value = Price.class, remap = false)
public abstract class PriceMixin {
    @Inject(method = "of", at = @At("HEAD"), cancellable = true)
    private static void panto$allowCustomEmblemIds(int part, int level, CallbackInfoReturnable<Price> cir) {
        if (part == 12 && level >= 0 && level <= 1024) {
            cir.setReturnValue(new Price(false, level == 0 ? 0 : 10));
        }
    }
}
