package ru.example.donorprefix.gui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * ECLIPSE THEME — Монохромная дизайн-система клиента ECLIPSE.
 */
public final class EclipseTheme {

    public static final int BG_DEEP = EclipseColors.BG_WINDOW;
    public static final int PANEL_BG = EclipseColors.BG_WINDOW_TRANSLUCENT;
    public static final int PANEL_BG_OPAQUE = EclipseColors.BG_CARD;
    public static final int PANEL_BG_CARD = EclipseColors.BG_CARD;

    public static final int PANEL_BORDER = EclipseColors.BORDER;
    public static final int PANEL_BORDER_HOVER = EclipseColors.BORDER_ACTIVE;

    public static final int ACCENT_WHITE = EclipseColors.ACCENT_WHITE;
    public static final int TEXT_PRIMARY = EclipseColors.TEXT_PRIMARY;
    public static final int TEXT_MUTED = EclipseColors.TEXT_SECONDARY;
    public static final int TRACK_BG = EclipseColors.TRACK_BG;

    public static final Identifier ECLIPSE_ICON = Identifier.of("donor-prefix-client", "textures/gui/eclipse_icon.png");

    private EclipseTheme() {}

    public static int lerpColor(int c1, int c2, float t) {
        return RenderUtils.lerpColor(c1, c2, t);
    }

    public static int withAlpha(int color, float alpha) {
        int a = Math.max(0, Math.min(255, (int) (alpha * 255.0f)));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    public static int multiplyAlpha(int color, float factor) {
        return RenderUtils.multiplyAlpha(color, factor);
    }

    public static void drawVerticalGradient(DrawContext context, int x, int y, int width, int height, int topColor, int bottomColor) {
        if (width <= 0 || height <= 0 || context == null) return;
        context.fillGradient(x, y, x + width, y + height, topColor, bottomColor);
    }

    public static void drawEclipseBadge(DrawContext context, int x, int y, int size, float alpha) {
        drawEclipseBadge(context, x, y, size, alpha, 0f);
    }

    public static void drawEclipseBadge(DrawContext context, int x, int y, int size, float alpha, float animationTime) {
        if (context == null || size <= 0 || alpha <= 0.001f) return;

        float centerX = x + size / 2.0f;
        float centerY = y + size / 2.0f;
        float radius = Math.max(4.0f, (size / 2.0f) - 2.0f);
        float timeSec = (System.currentTimeMillis() % 10000000L) / 1000.0f;
        drawProceduralEclipseRing(context, centerX, centerY, radius, alpha, timeSec);
    }

    /**
     * Новый знак ARKION: ромбовидный чертёжный кристалл со стилизованной буквой A и маленькой новогодней шапкой.
     */
    public static void drawProceduralEclipseRing(DrawContext context, float cx, float cy, float radius, float alpha, float timeSec) {
        if (context == null || alpha <= 0.001f) return;

        try {
            int r = Math.max(5, Math.round(radius));
            int ix = Math.round(cx);
            int iy = Math.round(cy);

            int plateBg = withAlpha(EclipseColors.BG_WINDOW, 0.94f * alpha);
            int borderCol = withAlpha(EclipseColors.BORDER_ACTIVE, 0.92f * alpha);
            int glyphCol = withAlpha(EclipseColors.TEXT_PRIMARY, 0.98f * alpha);
            int softTick = withAlpha(EclipseColors.FROST_TICK, 0.55f * alpha);

            // Матовый ромб-щит (|dx| + |dy| <= r)
            for (int dy = -r; dy <= r; dy++) {
                int span = r - Math.abs(dy);
                int y = iy + dy;
                if (span > 0) {
                    context.fill(ix - span, y, ix + span + 1, y + 1, plateBg);
                }
                context.fill(ix - span, y, ix - span + 1, y + 1, borderCol);
                context.fill(ix + span, y, ix + span + 1, y + 1, borderCol);
            }

            // Лёгкие осевые риски чертежа снаружи ромба (сверху не мешают шапке)
            if (r >= 8) {
                context.fill(ix - r - 2, iy, ix - r, iy + 1, softTick);
                context.fill(ix + r + 1, iy, ix + r + 3, iy + 1, softTick);
                context.fill(ix, iy + r + 1, ix + 1, iy + r + 3, softTick);
            }

            // Геометрическая монограмма «A» внутри ромба
            int topY = iy - Math.max(3, Math.round(r * 0.52f));
            int botY = iy + Math.max(2, Math.round(r * 0.42f));
            int h = Math.max(4, botY - topY);
            int crossY = topY + Math.round(h * 0.62f);

            for (int step = 0; step <= h; step++) {
                int py = topY + step;
                float t = (float) step / (float) h;
                int halfSpan = Math.round(t * (r * 0.46f));
                context.fill(ix - halfSpan, py, ix - halfSpan + 1, py + 1, glyphCol);
                context.fill(ix + halfSpan, py, ix + halfSpan + 1, py + 1, glyphCol);
                if (step == 0) {
                    context.fill(ix, py - 1, ix + 1, py, withAlpha(EclipseColors.FROST_FLAKE, alpha));
                }
            }
            int crossHalf = Math.max(1, Math.round(((float) (crossY - topY) / (float) h) * (r * 0.46f)));
            context.fill(ix - crossHalf, crossY, ix + crossHalf + 1, crossY + 1, borderCol);

            // Миниатюрная новогодняя шапка сверху справа на эмблеме
            int hatX = ix + Math.max(-2, Math.round(r * 0.02f)) - 3;
            int hatY = iy - r - 3;
            RenderUtils.drawTinySantaHat(context, hatX, hatY, alpha);
        } catch (Throwable ignored) {}
    }

    public static void drawProceduralSplashTypography(DrawContext context, TextRenderer textRenderer, int screenWidth, int screenHeight, float alpha, float timeSec) {
        if (context == null || textRenderer == null || alpha <= 0.001f) return;

        try {
            float pulse = 0.88f + 0.12f * (float) Math.sin(timeSec * 2.0f);
            int titleColor = withAlpha(EclipseColors.TEXT_PRIMARY, alpha * pulse);
            int titleY = screenHeight / 2 + 32;
            RenderUtils.drawCenteredTextWithShadow(context, textRenderer, Text.literal("A  R  K  I  O  N"), screenWidth / 2, titleY, titleColor);

            int subColor = withAlpha(EclipseColors.TEXT_SECONDARY, alpha * 0.9f);
            RenderUtils.drawCenteredTextWithShadow(context, textRenderer, Text.literal("C L I E N T   1 . 2 1 . 1 1"), screenWidth / 2, titleY + 14, subColor);
        } catch (Throwable ignored) {}
    }

    public static void drawSplashProgressBar(DrawContext context, TextRenderer textRenderer, int screenWidth, int screenHeight, float smoothProgress, float alpha) {
        if (context == null || alpha <= 0.001f) return;

        try {
            int barWidth = 180;
            int barHeight = 2;
            int barX = (screenWidth - barWidth) / 2;
            int barY = screenHeight - 48;

            context.fill(barX, barY, barX + barWidth, barY + barHeight, withAlpha(EclipseColors.TRACK_BG, alpha));

            int fillWidth = Math.round(barWidth * Math.max(0.0f, Math.min(1.0f, smoothProgress)));
            if (fillWidth > 0) {
                context.fill(barX, barY, barX + fillWidth, barY + barHeight, withAlpha(EclipseColors.TEXT_PRIMARY, alpha));
            }

            if (textRenderer != null) {
                int percent = Math.max(0, Math.min(100, Math.round(smoothProgress * 100.0f)));
                int pctColor = withAlpha(EclipseColors.TEXT_SECONDARY, alpha * 0.85f);
                RenderUtils.drawCenteredTextWithShadow(context, textRenderer, Text.literal(percent + "%"), screenWidth / 2, barY - 12, pctColor);
            }
        } catch (Throwable ignored) {}
    }
}
