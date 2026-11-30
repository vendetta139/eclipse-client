package ru.eclipse.client.mixin;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.*;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.example.donorprefix.visual.CustomInventoryRenderer;

@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin extends Screen implements CustomInventoryRenderer.AnimHost {

    @Shadow protected int x;
    @Shadow protected int y;
    @Shadow protected int backgroundWidth;
    @Shadow protected int backgroundHeight;
    @Shadow protected Slot focusedSlot;

    @Shadow
    protected abstract void drawBackground(DrawContext context, float delta, int mouseX, int mouseY);

    @Unique
    private long eclipseInvOpenNanos = 0L;
    @Unique
    private boolean eclipseOpenAnimPushed = false;

    protected HandledScreenMixin(Text title) {
        super(title);
    }

    @Override
    public float eclipseGetOpenAlpha() {
        if (!CustomInventoryRenderer.isScreenHandledByMod(this)) return 1.0f;
        return CustomInventoryRenderer.computeOpenProgress(eclipseInvOpenNanos);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void onEclipseHandledInit(CallbackInfo ci) {
        if (this.eclipseInvOpenNanos == 0L) {
            this.eclipseInvOpenNanos = System.nanoTime();
        }
    }

    @Inject(
            method = "renderBackground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screen/Screen;renderBackground(Lnet/minecraft/client/gui/DrawContext;IIF)V",
                    shift = At.Shift.AFTER
            )
    )
    private void onEclipseAfterBackdrop(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!CustomInventoryRenderer.isScreenHandledByMod(this)) return;
        float progress = CustomInventoryRenderer.computeOpenProgress(this.eclipseInvOpenNanos);
        this.eclipseOpenAnimPushed = CustomInventoryRenderer.pushOpenAnimation(
                context, this.x, this.y, this.backgroundWidth, this.backgroundHeight, progress
        );
    }

    @Inject(method = "renderMain", at = @At("RETURN"))
    private void onEclipseRenderMainReturn(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (this.eclipseOpenAnimPushed) {
            this.eclipseOpenAnimPushed = false;
            if (context != null && context.getMatrices() != null) {
                context.getMatrices().popMatrix();
            }
        }
    }

    @Redirect(
            method = "renderBackground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;drawBackground(Lnet/minecraft/client/gui/DrawContext;FII)V"
            )
    )
    private void onEclipseRedirectDrawBackground(HandledScreen<?> instance, DrawContext context, float delta, int mouseX, int mouseY) {
        if (!CustomInventoryRenderer.isScreenHandledByMod(instance)) {
            ((HandledScreenMixin) (Object) instance).drawBackground(context, delta, mouseX, mouseY);
            return;
        }
        if (instance instanceof InventoryScreen
                || instance instanceof CreativeInventoryScreen
                || instance instanceof AbstractFurnaceScreen
                || instance instanceof BrewingStandScreen
                || instance instanceof ForgingScreen) {
            ((HandledScreenMixin) (Object) instance).drawBackground(context, delta, mouseX, mouseY);
            return;
        }
        CustomInventoryRenderer.drawContainerBackground(
                context, instance, this.x, this.y, this.backgroundWidth, this.backgroundHeight, eclipseGetOpenAlpha()
        );
    }

    @Inject(method = "drawSlotHighlightBack", at = @At("HEAD"), cancellable = true)
    private void onEclipseSlotHighlightBack(DrawContext context, CallbackInfo ci) {
        if (!CustomInventoryRenderer.isScreenHandledByMod(this)) return;
        CustomInventoryRenderer.drawSlotHighlightBack(context, this.focusedSlot, eclipseGetOpenAlpha());
        ci.cancel();
    }

    @Inject(method = "drawSlotHighlightFront", at = @At("HEAD"), cancellable = true)
    private void onEclipseSlotHighlightFront(DrawContext context, CallbackInfo ci) {
        if (!CustomInventoryRenderer.isScreenHandledByMod(this)) return;
        CustomInventoryRenderer.drawSlotHighlightFront(context, this.focusedSlot, eclipseGetOpenAlpha());
        ci.cancel();
    }

    @Redirect(
            method = "drawForeground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;IIIZ)V"
            )
    )
    private void onEclipseForegroundText(DrawContext context, TextRenderer tr, Text text, int tx, int ty, int color, boolean shadow) {
        if (!CustomInventoryRenderer.isScreenHandledByMod(this)) {
            context.drawText(tr, text, tx, ty, color, shadow);
            return;
        }
        CustomInventoryRenderer.drawForegroundText(context, tr, text, tx, ty, color, eclipseGetOpenAlpha());
    }
}
