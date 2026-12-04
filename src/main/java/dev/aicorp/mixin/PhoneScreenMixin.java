package dev.aicorp.mixin;

import dev.aicorp.client.PhoneCompat;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Pseudo
@Mixin(targets = "com.nathan.mobilenetworks.client.PhoneScreen", remap = false)
public abstract class PhoneScreenMixin {
    @Inject(method = "homeApps", at = @At("RETURN"), require = 0)
    private void aicorp$apps(CallbackInfoReturnable<List<Object>> cir) {
        PhoneCompat.addApp(cir.getReturnValue());
    }

    @Inject(method = "openHomeApp", at = @At("HEAD"), cancellable = true, require = 0)
    private void aicorp$open(@Coerce Object app, CallbackInfo ci) {
        if (PhoneCompat.open(app, this)) ci.cancel();
    }

    @Inject(method = "drawAppTile", at = @At("TAIL"), require = 0)
    private void aicorp$icon(GuiGraphics g, int x, int y, int size, @Coerce Object icon, String label, int color, CallbackInfo ci) {
        PhoneCompat.icon(g, x, y, size, label);
    }
}
