package ru.eclipse.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.AnvilScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.AnvilScreenHandler;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ru.example.donorprefix.visual.CustomInventoryRenderer;

@Mixin(AnvilScreen.class)
public abstract class AnvilScreenMixin extends HandledScreen<AnvilScreenHandler> {

    protected AnvilScreenMixin(AnvilScreenHandler handler, net.minecraft.entity.player.PlayerInventory inv, Text title) {
        super(handler, inv, title);
    }

    @Redirect(
            method = "drawBackground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"
            )
    )
    private void onEclipseAnvilNameBox(
            DrawContext context, RenderPipeline pipeline, Identifier sprite, int dx, int dy, int w, int h
    ) {
        if (!CustomInventoryRenderer.isContainersEnabled()) {
            context.drawGuiTexture(pipeline, sprite, dx, dy, w, h);
            return;
        }
        boolean hasInput = this.handler != null && this.handler.getSlot(0).hasStack();
        CustomInventoryRenderer.drawAnvilNameFieldBox(
                context, this.x, this.y, hasInput, CustomInventoryRenderer.getAlpha(this)
        );
    }
}
