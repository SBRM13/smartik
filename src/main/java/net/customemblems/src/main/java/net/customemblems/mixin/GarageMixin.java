package net.customemblems.mixin;

import net.customemblems.CustomEmblems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pico.Garage;
import pico.Pico;

@Mixin(value = Garage.class, remap = false)
public abstract class GarageMixin {
    @Mutable
    @Shadow
    static String[] EMBLEMS;

    @Shadow
    private static int part;

    @Shadow
    private static int row;

    @Unique
    private static int panto$lastRevision = -1;

    @Unique
    private static void panto$syncEmblems() {
        CustomEmblems.init();
        int rev = CustomEmblems.getRevision();
        if (rev != panto$lastRevision) {
            EMBLEMS = CustomEmblems.buildMergedNames(EMBLEMS);
            panto$lastRevision = rev;
        }
    }

    @Inject(method = "count", at = @At("HEAD"))
    private static void panto$beforeCount(CallbackInfoReturnable<Integer> cir) {
        if (part == 16) {
            panto$syncEmblems();
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private static void panto$beforeRender(DrawContext ctx, Pico car, CallbackInfo ci) {
        if (part == 16) {
            panto$syncEmblems();
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private static void panto$afterRender(DrawContext ctx, Pico car, CallbackInfo ci) {
        if (part != 16) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.textRenderer == null) return;
        String hint = CustomEmblems.getStatusHint();
        ctx.drawTextWithShadow(mc.textRenderer, hint, 12, ctx.getScaledWindowHeight() - 20, 0xFFE5C07B);
    }

    @Inject(method = "key", at = @At("HEAD"), cancellable = true)
    private static void panto$onKey(long window, int key, int action, CallbackInfoReturnable<Boolean> cir) {
        if (part != 16 || action != GLFW.GLFW_PRESS) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.currentScreen != null || mc.player == null || !(mc.player.getVehicle() instanceof Pico)) {
            return;
        }

        if (key == GLFW.GLFW_KEY_F) {
            CustomEmblems.chooseFolderDialog();
            panto$syncEmblems();
            row = Math.min(row, Math.max(0, EMBLEMS.length - 1));
            cir.setReturnValue(true);
        } else if (key == GLFW.GLFW_KEY_R) {
            CustomEmblems.reload();
            panto$syncEmblems();
            row = Math.min(row, Math.max(0, EMBLEMS.length - 1));
            cir.setReturnValue(true);
        } else if (key == GLFW.GLFW_KEY_O) {
            CustomEmblems.openFolder();
            cir.setReturnValue(true);
        }
    }
}
