package ru.eclipse.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ru.example.donorprefix.visual.CustomInventoryRenderer;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin extends HandledScreen<PlayerScreenHandler> {

    protected InventoryScreenMixin(PlayerScreenHandler handler, net.minecraft.entity.player.PlayerInventory inv, Text title) {
        super(handler, inv, title);
    }

    @Redirect(
            method = "drawBackground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V"
            )
    )
    private void onEclipseInventoryTexture(
            DrawContext context, RenderPipeline pipeline, Identifier sprite,
            int dx, int dy, float u, float v, int w, int h, int texW, int texH
    ) {
        if (!CustomInventoryRenderer.isPlayerInventoryEnabled()) {
            context.drawTexture(pipeline, sprite, dx, dy, u, v, w, h, texW, texH);
            return;
        }
        CustomInventoryRenderer.drawInventoryBackground(
                context, this, this.x, this.y, this.backgroundWidth, this.backgroundHeight,
                CustomInventoryRenderer.getAlpha(this)
        );
    }

    @Redirect(
            method = "drawForeground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;IIIZ)V"
            )
    )
    private void onEclipseInventoryTitle(DrawContext context, TextRenderer tr, Text text, int tx, int ty, int color, boolean shadow) {
        if (!CustomInventoryRenderer.isPlayerInventoryEnabled()) {
            context.drawText(tr, text, tx, ty, color, shadow);
            return;
        }
        CustomInventoryRenderer.drawForegroundText(context, tr, text, tx, ty, color, CustomInventoryRenderer.getAlpha(this));
    }
}
