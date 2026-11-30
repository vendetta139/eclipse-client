package ru.eclipse.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.ForgingScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.SmithingScreen;
import net.minecraft.screen.ForgingScreenHandler;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ru.example.donorprefix.visual.CustomInventoryRenderer;

@Mixin(ForgingScreen.class)
public abstract class ForgingScreenMixin extends HandledScreen<ForgingScreenHandler> {

    @Shadow
    protected abstract void drawInvalidRecipeArrow(DrawContext context, int x, int y);

    protected ForgingScreenMixin(ForgingScreenHandler handler, net.minecraft.entity.player.PlayerInventory inv, Text title) {
        super(handler, inv, title);
    }

    @Redirect(
            method = "drawBackground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V"
            )
    )
    private void onEclipseForgingTexture(
            DrawContext context, RenderPipeline pipeline, Identifier sprite,
            int dx, int dy, float u, float v, int w, int h, int texW, int texH
    ) {
        if (!CustomInventoryRenderer.isContainersEnabled()) {
            context.drawTexture(pipeline, sprite, dx, dy, u, v, w, h, texW, texH);
            return;
        }
        CustomInventoryRenderer.drawForgingBackground(
                context, this, this.x, this.y, this.backgroundWidth, this.backgroundHeight,
                CustomInventoryRenderer.getAlpha(this)
        );
    }

    @Redirect(
            method = "drawBackground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screen/ingame/ForgingScreen;drawInvalidRecipeArrow(Lnet/minecraft/client/gui/DrawContext;II)V"
            )
    )
    private void onEclipseForgingArrow(ForgingScreen<?> instance, DrawContext context, int ax, int ay) {
        if (!CustomInventoryRenderer.isContainersEnabled()) {
            ((ForgingScreenMixin) (Object) instance).drawInvalidRecipeArrow(context, ax, ay);
            return;
        }
        boolean invalid = (this.handler.getSlot(0).hasStack() || this.handler.getSlot(1).hasStack())
                && !this.handler.getSlot(2).hasStack();
        CustomInventoryRenderer.drawForgingArrow(
                context, this.x, this.y, invalid, (Object) instance instanceof SmithingScreen,
                CustomInventoryRenderer.getAlpha(this)
        );
    }
}
