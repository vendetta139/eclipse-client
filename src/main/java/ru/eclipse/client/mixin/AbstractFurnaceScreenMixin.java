package ru.eclipse.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.AbstractFurnaceScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.AbstractFurnaceScreenHandler;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ru.example.donorprefix.visual.CustomInventoryRenderer;

@Mixin(AbstractFurnaceScreen.class)
public abstract class AbstractFurnaceScreenMixin extends HandledScreen<AbstractFurnaceScreenHandler> {

    protected AbstractFurnaceScreenMixin(AbstractFurnaceScreenHandler handler, net.minecraft.entity.player.PlayerInventory inv, Text title) {
        super(handler, inv, title);
    }

    @Redirect(
            method = "drawBackground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V"
            )
    )
    private void onEclipseFurnaceTexture(
            DrawContext context, RenderPipeline pipeline, Identifier sprite,
            int dx, int dy, float u, float v, int w, int h, int texW, int texH
    ) {
        if (!CustomInventoryRenderer.isContainersEnabled()) {
            context.drawTexture(pipeline, sprite, dx, dy, u, v, w, h, texW, texH);
            return;
        }
        CustomInventoryRenderer.drawFurnaceBackground(
                context, this, this.x, this.y, this.backgroundWidth, this.backgroundHeight,
                CustomInventoryRenderer.getAlpha(this)
        );
    }

    @Redirect(
            method = "drawBackground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIIIIIII)V"
            )
    )
    private void onEclipseFurnaceProgress(
            DrawContext context, RenderPipeline pipeline, Identifier sprite,
            int tw, int th, int u, int v, int dx, int dy, int w, int h
    ) {
        if (!CustomInventoryRenderer.isContainersEnabled()) {
            context.drawGuiTexture(pipeline, sprite, tw, th, u, v, dx, dy, w, h);
        }
    }
}
