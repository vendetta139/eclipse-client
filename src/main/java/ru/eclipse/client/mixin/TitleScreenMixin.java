package ru.eclipse.client.mixin;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.LogoDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.SplashTextRenderer;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.realms.gui.screen.RealmsNotificationsScreen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.eclipse.client.ui.clickgui.EclipseClickGui;
import ru.example.donorprefix.gui.ArkionFont;
import ru.example.donorprefix.gui.EclipseColors;
import ru.example.donorprefix.gui.EclipseTheme;
import ru.example.donorprefix.gui.RenderUtils;
import ru.example.donorprefix.gui.UpdateNoticeOverlay;

import java.util.ArrayList;
import java.util.List;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen implements UpdateNoticeOverlay.Host {

    @Shadow private SplashTextRenderer splashText;
    @Shadow @Final private LogoDrawer logoDrawer;

    @Unique
    private final UpdateNoticeOverlay eclipseUpdateOverlay = new UpdateNoticeOverlay();

    protected TitleScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void onRenderHead(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (context == null) return;
        // Матовый грифельный фон «Морозный чертёж» без градиентов и звездопада
        context.fill(0, 0, this.width, this.height, EclipseColors.BG_WINDOW);
        RenderUtils.drawCornerTicks(context, 14, 14, this.width - 28, this.height - 28, 12, 0x44B8C4D4);
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/TitleScreen;renderPanoramaBackground(Lnet/minecraft/client/gui/DrawContext;F)V"))
    private void onRedirectPanorama(TitleScreen instance, DrawContext context, float delta) {
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/LogoDrawer;draw(Lnet/minecraft/client/gui/DrawContext;IF)V"))
    private void onHideVanillaLogo(LogoDrawer instance, DrawContext context, int width, float alpha) {
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/realms/gui/screen/RealmsNotificationsScreen;render(Lnet/minecraft/client/gui/DrawContext;IIF)V"))
    private void onHideRealmsNotifications(RealmsNotificationsScreen instance, DrawContext context, int mouseX, int mouseY, float delta) {
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;III)V"))
    private void onRedirectVersionText(DrawContext context, TextRenderer textRenderer, String text, int x, int y, int color) {
        if (textRenderer != null && context != null) {
            String verPrefix = "ARKION 1.21.11 | ";
            RenderUtils.drawTextWithShadow(context, textRenderer, verPrefix, 12, this.height - 26, EclipseColors.TEXT_SECONDARY);
            RenderUtils.drawTextWithShadow(context, textRenderer, "by alone.vendetta", 12 + ArkionFont.width(textRenderer, verPrefix), this.height - 26, EclipseColors.TEXT_MUTED_HUD);
        }
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void onInitCustomLayout(CallbackInfo ci) {
        this.splashText = null;

        int colW = 180;
        int colH = 22;
        int gap = 6;
        int colX = (this.width - colW) / 2;
        int startY = (int) (this.height * 0.38f);

        ClickableWidget singleBtn = null;
        ClickableWidget multiBtn = null;
        ClickableWidget realmsBtn = null;
        ClickableWidget optionsBtn = null;
        ClickableWidget quitBtn = null;
        ClickableWidget langBtn = null;
        ClickableWidget accessBtn = null;
        ClickableWidget existingEclipseBtn = null;

        for (Element child : this.children()) {
            if (child instanceof ClickableWidget widget) {
                String str = widget.getMessage().getString().toLowerCase();

                boolean isCopyright = str.contains("mojang") || str.contains("copyright") || str.contains("credits") || widget.getClass().getSimpleName().contains("PressableTextWidget");
                if (isCopyright) {
                    widget.visible = false;
                    widget.active = false;
                    widget.setX(-1000);
                    widget.setY(-1000);
                    continue;
                }

                if (str.contains("arkion") || str.contains("eclipse")) {
                    existingEclipseBtn = widget;
                } else if (str.contains("одиноч") || str.contains("single") || str.contains("solo")) {
                    singleBtn = widget;
                } else if (str.contains("сетев") || str.contains("multi")) {
                    multiBtn = widget;
                } else if (str.contains("realms")) {
                    realmsBtn = widget;
                } else if (str.contains("настройк") || str.contains("option")) {
                    optionsBtn = widget;
                } else if (str.contains("выйти") || str.contains("выход") || str.contains("quit")) {
                    quitBtn = widget;
                } else if (str.contains("язык") || str.contains("lang")) {
                    langBtn = widget;
                } else if (str.contains("доступ") || str.contains("access")) {
                    accessBtn = widget;
                } else if (widget.getWidth() <= 24 && widget.getHeight() <= 24) {
                    if (langBtn == null) {
                        langBtn = widget;
                    } else if (accessBtn == null) {
                        accessBtn = widget;
                    }
                }
            }
        }

        ClickableWidget eclipseBtn = existingEclipseBtn;
        if (eclipseBtn == null) {
            eclipseBtn = ButtonWidget.builder(
                    Text.literal("ARKION"),
                    b -> {
                        if (this.client != null) {
                            this.client.setScreen(new EclipseClickGui());
                        }
                    }
            ).dimensions(colX, startY, colW, colH).build();
            this.addDrawableChild(eclipseBtn);
        }

        List<ClickableWidget> column = new ArrayList<>();
        if (singleBtn != null) column.add(singleBtn);
        if (multiBtn != null) column.add(multiBtn);
        column.add(eclipseBtn);
        if (realmsBtn != null) column.add(realmsBtn);
        if (optionsBtn != null) column.add(optionsBtn);
        if (quitBtn != null) column.add(quitBtn);

        int curY = startY;
        for (ClickableWidget widget : column) {
            widget.setX(colX);
            widget.setY(curY);
            widget.setWidth(colW);
            widget.setHeight(colH);
            curY += colH + gap;
        }

        int bottomY = this.height - 28;
        int smallH = 18;
        TextRenderer tr = this.client != null ? this.client.textRenderer : null;

        if (langBtn != null && accessBtn != null) {
            int langW = tr != null ? Math.max(76, ArkionFont.width(tr, langBtn.getMessage()) + 16) : 84;
            int accessW = tr != null ? Math.max(76, ArkionFont.width(tr, accessBtn.getMessage()) + 16) : 130;
            int totalW = langW + 8 + accessW;
            int startX = (this.width - totalW) / 2;

            langBtn.setX(startX);
            langBtn.setY(bottomY);
            langBtn.setWidth(langW);
            langBtn.setHeight(smallH);

            accessBtn.setX(startX + langW + 8);
            accessBtn.setY(bottomY);
            accessBtn.setWidth(accessW);
            accessBtn.setHeight(smallH);
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void onRenderCustomTitleScreen(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (context == null || this.client == null) return;

        try {
            int centerX = this.width / 2;
            int headerY = (int) (this.height * 0.15f);

            int iconSize = 28;
            EclipseTheme.drawEclipseBadge(context, centerX - iconSize / 2, headerY, iconSize, 1.0f);

            int titleY = headerY + iconSize + 8;
            TextRenderer tr = this.client.textRenderer;
            if (tr != null) {
                RenderUtils.drawCenteredTextWithShadow(context, tr, Text.literal("A  R  K  I  O  N"), centerX, titleY, EclipseTheme.TEXT_PRIMARY);
                int subY = titleY + 13;
                RenderUtils.drawCenteredTextWithShadow(context, tr, Text.literal("C L I E N T   1 . 2 1 . 1 1"), centerX, subY, EclipseTheme.TEXT_MUTED);

                String copyPrefix = "© Mojang AB | ";
                String copyAuthor = "by alone.vendetta";
                int prefixW = ArkionFont.width(tr, copyPrefix);
                int totalCopyW = prefixW + ArkionFont.width(tr, copyAuthor);
                int copyX = this.width - totalCopyW - 10;
                RenderUtils.drawTextWithShadow(context, tr, copyPrefix, copyX, this.height - 14, EclipseColors.TEXT_SECONDARY);
                RenderUtils.drawTextWithShadow(context, tr, copyAuthor, copyX + prefixW, this.height - 14, EclipseColors.TEXT_MUTED_HUD);

                int badgeW = eclipseUpdateOverlay.getBadgeWidth(tr);
                if (badgeW > 0) {
                    eclipseUpdateOverlay.renderBadge(context, tr, this.width - badgeW - 12, 12, badgeW, 20, mouseX, mouseY);
                }
                eclipseUpdateOverlay.renderModal(context, tr, this.width, this.height, mouseX, mouseY);
            }
        } catch (Throwable ignored) {}
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void onEclipseMouseClicked(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        if (click == null || this.client == null || this.client.textRenderer == null) return;
        TextRenderer tr = this.client.textRenderer;
        if (eclipseUpdateOverlay.handleModalClick(click.x(), click.y(), click.button(), this.width, this.height, tr)) {
            cir.setReturnValue(true);
            return;
        }
        int badgeW = eclipseUpdateOverlay.getBadgeWidth(tr);
        if (badgeW > 0 && eclipseUpdateOverlay.handleBadgeClick(click.x(), click.y(), click.button(), this.width - badgeW - 12, 12, badgeW, 20)) {
            cir.setReturnValue(true);
        }
    }

    @Override
    public boolean eclipseHandleUpdateEscape() {
        return eclipseUpdateOverlay.handleKeyPressed(GLFW.GLFW_KEY_ESCAPE);
    }
}
