package ru.eclipse.client.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.TooltipBackgroundRenderer;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.example.donorprefix.visual.CustomInventoryRenderer;

@Mixin(TooltipBackgroundRenderer.class)
public abstract class TooltipBackgroundRendererMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private static void onRenderTooltipBackground(
            DrawContext context, int x, int y, int width, int height, Identifier texture, CallbackInfo ci
    ) {
        if (!CustomInventoryRenderer.isTooltipsEnabled()) return;
        CustomInventoryRenderer.drawTooltipBackground(context, x, y, width, height);
        ci.cancel();
    }
}
