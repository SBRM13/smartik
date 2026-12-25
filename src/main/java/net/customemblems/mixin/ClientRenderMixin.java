package net.customemblems.mixin;

import net.customemblems.CustomEmblems;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "pico.Client$Render", remap = false)
public abstract class ClientRenderMixin {
    @Inject(method = "doors", at = @At("HEAD"), cancellable = true)
    private static void panto$drawCustomPixelEmblem(
            int emblem,
            MatrixStack.Entry entry,
            VertexConsumerProvider provider,
            int light,
            CallbackInfo ci
    ) {
        if (CustomEmblems.isCustom(emblem)) {
            CustomEmblems.drawPixelArt(emblem, entry, provider, light);
            ci.cancel();
        }
    }
}
