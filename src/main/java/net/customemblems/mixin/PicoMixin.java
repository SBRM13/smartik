package net.customemblems.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pico.Pico;

@Mixin(Pico.class)
public abstract class PicoMixin extends Entity {
    @Shadow(remap = false)
    static TrackedData<Integer> EMBLEM;

    protected PicoMixin(EntityType<?> type, World world) {
        super(type, world);
    }

    @Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
    private void panto$preserveCustomEmblemId(NbtCompound nbt, CallbackInfo ci) {
        int emblem = nbt.getInt("PantoEmblem");
        if (emblem > 15 && emblem <= 1024) {
            this.dataTracker.set(EMBLEM, emblem);
        }
    }
}
