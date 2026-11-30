package ru.eclipse.client.mixin;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.TooltipComponent;
import net.minecraft.client.gui.tooltip.TooltipPositioner;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.example.donorprefix.visual.CustomInventoryRenderer;

import java.util.List;

@Mixin(DrawContext.class)
public abstract class DrawContextMixin {

    @Inject(method = "drawTooltipImmediately", at = @At("HEAD"))
    private void onEclipseTooltipHead(
            TextRenderer textRenderer,
            List<TooltipComponent> components,
            int x,
            int y,
            TooltipPositioner positioner,
            Identifier texture,
            CallbackInfo ci
    ) {
        if (!CustomInventoryRenderer.isTooltipsEnabled()
                || components == null
                || components.size() <= 1
                || textRenderer == null) {
            CustomInventoryRenderer.setTooltipDivider(false, 0);
            return;
        }
        TooltipComponent first = components.get(0);
        int firstH = first != null ? first.getHeight(textRenderer) : 10;
        CustomInventoryRenderer.setTooltipDivider(true, firstH);
    }

    @Inject(method = "drawTooltipImmediately", at = @At("RETURN"))
    private void onEclipseTooltipReturn(
            TextRenderer textRenderer,
            List<TooltipComponent> components,
            int x,
            int y,
            TooltipPositioner positioner,
            Identifier texture,
            CallbackInfo ci
    ) {
        CustomInventoryRenderer.setTooltipDivider(false, 0);
    }
}
