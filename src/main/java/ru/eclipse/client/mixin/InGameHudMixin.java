package ru.eclipse.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.hud.bar.Bar;
import net.minecraft.client.gui.hud.bar.JumpBar;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.eclipse.client.module.ModuleManager;
import ru.eclipse.client.module.impl.CustomHotbarModule;
import ru.eclipse.client.module.impl.NoOverlayModule;
import ru.example.donorprefix.hud.HudManager;
import ru.example.donorprefix.visual.CustomHotbarRenderer;
import ru.example.donorprefix.visual.VisualConfig;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {

    @Unique
    private boolean eclipseShiftedMainHud = false;
    @Unique
    private boolean eclipseShiftedOverlayMsg = false;

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void onRenderCrosshairHead(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        VisualConfig cfg = VisualConfig.getCurrentOrNull();
        if (cfg != null && cfg.customCrosshair) {
            ci.cancel();
        }
    }

    @Inject(method = "renderOverlay", at = @At("HEAD"), cancellable = true)
    private void onRenderOverlay(DrawContext context, Identifier texture, float opacity, CallbackInfo ci) {
        NoOverlayModule noOverlay = ModuleManager.NO_OVERLAY;
        if (noOverlay == null || !noOverlay.isEnabled() || !noOverlay.getPumpkin().isEnabled()) return;
        if (texture != null && texture.getPath().contains("pumpkin")) {
            ci.cancel();
        }
    }

    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void onRenderHotbarHead(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        CustomHotbarModule mod = ModuleManager.CUSTOM_HOTBAR;
        if (mod == null || !mod.isEnabled()) return;

        CustomHotbarRenderer.renderHotbar(context, tickCounter, MinecraftClient.getInstance());
        ci.cancel();
    }

    @Inject(method = "renderStatusBars", at = @At("HEAD"), cancellable = true)
    private void onRenderStatusBarsHead(DrawContext context, CallbackInfo ci) {
        CustomHotbarModule mod = ModuleManager.CUSTOM_HOTBAR;
        if (mod == null || !mod.isEnabled()) return;

        if (CustomHotbarRenderer.isCustomStatusBarsActive(MinecraftClient.getInstance())) {
            ci.cancel();
        }
    }

    @Inject(method = "renderMountHealth", at = @At("HEAD"), cancellable = true)
    private void onRenderMountHealthHead(DrawContext context, CallbackInfo ci) {
        CustomHotbarModule mod = ModuleManager.CUSTOM_HOTBAR;
        if (mod == null || !mod.isEnabled()) return;

        if (CustomHotbarRenderer.isCustomStatusBarsActive(MinecraftClient.getInstance())) {
            ci.cancel();
        }
    }

    @Redirect(
            method = "renderMainHud",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/bar/Bar;renderBar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V")
    )
    private void onRedirectMainBar(Bar bar, DrawContext context, RenderTickCounter tickCounter) {
        CustomHotbarModule mod = ModuleManager.CUSTOM_HOTBAR;
        if (mod != null && mod.isEnabled()
                && CustomHotbarRenderer.isCustomStatusBarsActive(MinecraftClient.getInstance())
                && !(bar instanceof JumpBar)) {
            return;
        }
        bar.renderBar(context, tickCounter);
    }

    @Redirect(
            method = "renderMainHud",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/bar/Bar;renderAddons(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V")
    )
    private void onRedirectMainBarAddons(Bar bar, DrawContext context, RenderTickCounter tickCounter) {
        CustomHotbarModule mod = ModuleManager.CUSTOM_HOTBAR;
        if (mod != null && mod.isEnabled()
                && CustomHotbarRenderer.isCustomStatusBarsActive(MinecraftClient.getInstance())
                && !(bar instanceof JumpBar)) {
            return;
        }
        bar.renderAddons(context, tickCounter);
    }

    @Redirect(
            method = "renderMainHud",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/bar/Bar;drawExperienceLevel(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;I)V")
    )
    private void onRedirectExperienceLevel(DrawContext context, TextRenderer textRenderer, int level) {
        CustomHotbarModule mod = ModuleManager.CUSTOM_HOTBAR;
        if (mod != null && mod.isEnabled()
                && CustomHotbarRenderer.isCustomStatusBarsActive(MinecraftClient.getInstance())) {
            return;
        }
        Bar.drawExperienceLevel(context, textRenderer, level);
    }

    @Inject(
            method = "renderMainHud",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/hud/InGameHud;renderHotbar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void onAfterMainHudHotbar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        CustomHotbarModule mod = ModuleManager.CUSTOM_HOTBAR;
        if (mod == null || !mod.isEnabled()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (CustomHotbarRenderer.isCustomStatusBarsActive(client)) {
            CustomHotbarRenderer.renderStatusBars(context, client);
        }

        int shiftY = CustomHotbarRenderer.getVanillaBarShiftY(client);
        if (shiftY > 0 && context != null) {
            Matrix3x2fStack matrices = context.getMatrices();
            if (matrices != null) {
                matrices.pushMatrix();
                matrices.translate(0.0f, (float) (-shiftY));
                eclipseShiftedMainHud = true;
            }
        }
    }

    @Inject(method = "renderMainHud", at = @At("RETURN"))
    private void onRenderMainHudReturn(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (eclipseShiftedMainHud) {
            eclipseShiftedMainHud = false;
            if (context != null && context.getMatrices() != null) {
                context.getMatrices().popMatrix();
            }
        }
    }

    @Inject(method = "renderOverlayMessage", at = @At("HEAD"))
    private void onRenderOverlayMessageHead(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        CustomHotbarModule mod = ModuleManager.CUSTOM_HOTBAR;
        if (mod == null || !mod.isEnabled()) return;

        int shiftY = CustomHotbarRenderer.getVanillaBarShiftY(MinecraftClient.getInstance());
        if (shiftY > 0 && context != null) {
            Matrix3x2fStack matrices = context.getMatrices();
            if (matrices != null) {
                matrices.pushMatrix();
                matrices.translate(0.0f, (float) (-shiftY));
                eclipseShiftedOverlayMsg = true;
            }
        }
    }

    @Inject(method = "renderOverlayMessage", at = @At("RETURN"))
    private void onRenderOverlayMessageReturn(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (eclipseShiftedOverlayMsg) {
            eclipseShiftedOverlayMsg = false;
            if (context != null && context.getMatrices() != null) {
                context.getMatrices().popMatrix();
            }
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void onRenderHudTail(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.options.hudHidden) return;
        HudManager.getInstance().renderInGame(context);
    }
}
