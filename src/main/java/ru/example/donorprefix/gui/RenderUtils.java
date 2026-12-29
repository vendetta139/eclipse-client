package ru.example.donorprefix.gui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;

/**
 * Высокопроизводительный графический модуль для отрисовки сглаженных элементов интерфейса
 * в стиле modern dark glassmorphism: скругленные прямоугольники с антиалиасингом,
 * неоновые рамки, градиенты и мягкое внешнее свечение (glow / drop shadow).
 * Использует нативный API Minecraft 1.21.11 (Matrix3x2fStack, DrawContext.fill, DrawContext.drawText).
 */
public class RenderUtils {

    private static final String[] ASCII_CHAR_CACHE = new String[128];
    static {
        for (int i = 0; i < ASCII_CHAR_CACHE.length; i++) {
            ASCII_CHAR_CACHE[i] = String.valueOf((char) i);
        }
    }

    private static String charToString(char c) {
        return c < 128 ? ASCII_CHAR_CACHE[c] : String.valueOf(c);
    }

    public static void push(DrawContext context) {
        if (context == null) return;
        Matrix3x2fStack matrices = context.getMatrices();
        if (matrices != null) {
            matrices.pushMatrix();
        }
    }

    public static void pop(DrawContext context) {
        if (context == null) return;
        Matrix3x2fStack matrices = context.getMatrices();
        if (matrices != null) {
            matrices.popMatrix();
        }
    }

    public static void translate(DrawContext context, float x, float y, float z) {
        if (context == null) return;
        Matrix3x2fStack matrices = context.getMatrices();
        if (matrices != null) {
            matrices.translate(x, y);
        }
    }

    public static void scale(DrawContext context, float x, float y, float z) {
        if (context == null) return;
        Matrix3x2fStack matrices = context.getMatrices();
        if (matrices != null) {
            matrices.scale(x, y);
        }
    }

    private static boolean shouldDrawShadow(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        // Тёмный текст на светлом фоне (#09090B и т.п.) без тени выглядит чётко и не расплывается
        return (r * 299 + g * 587 + b * 114) / 1000 >= 72;
    }

    public static void drawTextWithShadow(DrawContext context, TextRenderer tr, Text text, int x, int y, int color) {
        if (context == null || tr == null || text == null) return;
        ArkionFont.draw(context, tr, text, x, y, color, shouldDrawShadow(color));
    }

    public static void drawTextWithShadow(DrawContext context, TextRenderer tr, String text, int x, int y, int color) {
        if (context == null || tr == null || text == null) return;
        ArkionFont.draw(context, tr, text, x, y, color, shouldDrawShadow(color));
    }

    public static void drawText(DrawContext context, TextRenderer tr, Text text, int x, int y, int color) {
        if (context == null || tr == null || text == null) return;
        ArkionFont.draw(context, tr, text, x, y, color, false);
    }

    public static void drawText(DrawContext context, TextRenderer tr, String text, int x, int y, int color) {
        if (context == null || tr == null || text == null) return;
        ArkionFont.draw(context, tr, text, x, y, color, false);
    }

    public static void drawCenteredTextWithShadow(DrawContext context, TextRenderer tr, Text text, int centerX, int y, int color) {
        if (context == null || tr == null || text == null) return;
        try {
            int w = ArkionFont.width(tr, text);
            drawTextWithShadow(context, tr, text, centerX - w / 2, y, color);
        } catch (Throwable ignored) {}
    }

    public static void drawCenteredTextWithShadow(DrawContext context, TextRenderer tr, String text, int centerX, int y, int color) {
        if (context == null || tr == null || text == null) return;
        try {
            int w = ArkionFont.width(tr, text);
            drawTextWithShadow(context, tr, text, centerX - w / 2, y, color);
        } catch (Throwable ignored) {}
    }

    /**
     * Процедурная отрисовка градиентного текста (Eclipse Wave) посимвольно.
     * Не создает сложных объектов Text, использует кэш символов и сохраняет кернинг шрифта.
     */
    public static void drawGradientText(DrawContext context, TextRenderer textRenderer, String fullText, int startX, int y, int colorStart, int colorEnd, boolean animated, float alpha) {
        if (context == null || fullText == null || fullText.isEmpty()) return;
        if (textRenderer == null) {
            try {
                drawTextWithShadow(context, textRenderer, fullText, startX, y, colorStart);
            } catch (Throwable ignored) {}
            return;
        }

        int textX = startX;
        long time = System.currentTimeMillis();
        for (int i = 0; i < fullText.length(); i++) {
            char c = fullText.charAt(i);
            String charStr = charToString(c);

            // Плавная волна между colorStart и colorEnd слева направо
            float factor = animated
                    ? (float) (Math.sin((time / 350.0) - (i * 0.30)) * 0.5 + 0.5)
                    : (fullText.length() > 1 ? (float) i / (float) (fullText.length() - 1) : 0.0f);

            int r1 = (colorStart >> 16) & 0xFF;
            int g1 = (colorStart >> 8) & 0xFF;
            int b1 = colorStart & 0xFF;

            int r2 = (colorEnd >> 16) & 0xFF;
            int g2 = (colorEnd >> 8) & 0xFF;
            int b2 = colorEnd & 0xFF;

            int r = (int) (r1 + factor * (r2 - r1));
            int g = (int) (g1 + factor * (g2 - g1));
            int b = (int) (b1 + factor * (b2 - b1));

            int color = (0xFF << 24) | (r << 16) | (g << 8) | b;
            if (alpha < 0.999f) {
                color = multiplyAlpha(color, alpha);
            }

            drawTextWithShadow(context, textRenderer, charStr, textX, y, color);
            textX += ArkionFont.width(textRenderer, charStr);
        }
    }

    public static void drawGradientText(DrawContext context, TextRenderer textRenderer, String fullText, int startX, int y, int colorStart, int colorEnd, boolean animated) {
        drawGradientText(context, textRenderer, fullText, startX, y, colorStart, colorEnd, animated, 1.0f);
    }

    /**
     * Чёрно-белое переливание текста (тёмно-графитовый #52525B -> белый #F4F4F5).
     */
    public static void drawMonochromeShimmer(DrawContext context, TextRenderer textRenderer, String text, int x, int y, float alpha) {
        drawGradientText(context, textRenderer, text, x, y, EclipseColors.TEXT_DISABLED, EclipseColors.TEXT_PRIMARY, true, alpha);
    }

    /**
     * Кросс-версионная безопасная отрисовка рамки прямоугольника (замена удаленного context.drawBorder).
     */
    public static void drawBorder(DrawContext context, int x, int y, int width, int height, int color) {
        if (context == null || width <= 0 || height <= 0) return;
        context.fill(x, y, x + width, y + 1, color); // Верх
        context.fill(x, y + height - 1, x + width, y + height, color); // Низ
        context.fill(x, y + 1, x + 1, y + height - 1, color); // Лево
        context.fill(x + width - 1, y + 1, x + width, y + height - 1, color); // Право
    }

    /**
     * Отрисовка скругленного прямоугольника с антиалиасингом (smooth rounded corners).
     */
    public static void drawRoundedRect(DrawContext context, int x, int y, int width, int height, int radius, int color) {
        if (width <= 0 || height <= 0) return;
        radius = Math.max(0, Math.min(radius, Math.min(width / 2, height / 2)));
        if (radius <= 1) {
            context.fill(x, y, x + width, y + height, color);
            return;
        }

        // Основное тело по центру
        context.fill(x, y + radius, x + width, y + height - radius, color);

        // Верхние и нижние горизонтальные полосы скругления
        for (int i = 0; i < radius; i++) {
            int dy = radius - i;
            int inset = (int) Math.round(radius - Math.sqrt(Math.max(0, radius * radius - dy * dy)));
            context.fill(x + inset, y + i, x + width - inset, y + i + 1, color);
            context.fill(x + inset, y + height - 1 - i, x + width - inset, y + height - i, color);
        }
    }

    /**
     * Отрисовка скругленной рамки (border).
     */
    public static void drawRoundedOutline(DrawContext context, int x, int y, int width, int height, int radius, int color) {
        if (width <= 0 || height <= 0) return;
        radius = Math.max(0, Math.min(radius, Math.min(width / 2, height / 2)));
        if (radius <= 1) {
            drawBorder(context, x, y, width, height, color);
            return;
        }

        // Прямые сегменты рамок
        context.fill(x + radius, y, x + width - radius, y + 1, color); // Верх
        context.fill(x + radius, y + height - 1, x + width - radius, y + height, color); // Низ
        context.fill(x, y + radius, x + 1, y + height - radius, color); // Лево
        context.fill(x + width - 1, y + radius, x + width, y + height - radius, color); // Право

        // Угловые точки по строкам
        for (int i = 0; i < radius; i++) {
            int dy = radius - i;
            int inset = (int) Math.round(radius - Math.sqrt(Math.max(0, radius * radius - dy * dy)));
            // Верх
            context.fill(x + inset, y + i, x + inset + 1, y + i + 1, color);
            context.fill(x + width - 1 - inset, y + i, x + width - inset, y + i + 1, color);
            // Низ
            context.fill(x + inset, y + height - 1 - i, x + inset + 1, y + height - i, color);
            context.fill(x + width - 1 - inset, y + height - 1 - i, x + width - inset, y + height - i, color);
        }
    }

    /**
     * Отрисовка скругленной рамки с горизонтальным градиентом от color1 к color2.
     */
    public static void drawGradientRoundedOutline(DrawContext context, int x, int y, int width, int height, int radius, int color1, int color2) {
        if (width <= 0 || height <= 0 || context == null) return;
        radius = Math.max(0, Math.min(radius, Math.min(width / 2, height / 2)));
        if (radius <= 1) {
            drawGradientLineH(context, x, y, width, 1, color1, color2);
            drawGradientLineH(context, x, y + height - 1, width, 1, color1, color2);
            context.fill(x, y + 1, x + 1, y + height - 1, color1);
            context.fill(x + width - 1, y + 1, x + width, y + height - 1, color2);
            return;
        }

        // Верхний и нижний край
        drawGradientLineH(context, x + radius, y, width - radius * 2, 1, color1, color2);
        drawGradientLineH(context, x + radius, y + height - 1, width - radius * 2, 1, color1, color2);

        // Левый и правый прямой край
        context.fill(x, y + radius, x + 1, y + height - radius, color1);
        context.fill(x + width - 1, y + radius, x + width, y + height - radius, color2);

        // Скругления углов
        for (int i = 0; i < radius; i++) {
            int dy = radius - i;
            int inset = (int) Math.round(radius - Math.sqrt(Math.max(0, radius * radius - dy * dy)));
            // Левый верх и левый низ: color1
            context.fill(x + inset, y + i, x + inset + 1, y + i + 1, color1);
            context.fill(x + inset, y + height - 1 - i, x + inset + 1, y + height - i, color1);
            // Правый верх и правый низ: color2
            context.fill(x + width - 1 - inset, y + i, x + width - inset, y + i + 1, color2);
            context.fill(x + width - 1 - inset, y + height - 1 - i, x + width - inset, y + height - i, color2);
        }
    }

    /**
     * Отрисовка скругленного прямоугольника с вертикальным градиентом.
     */
    public static void drawGradientRoundedRect(DrawContext context, int x, int y, int width, int height, int radius, int topColor, int bottomColor) {
        if (width <= 0 || height <= 0) return;
        radius = Math.max(0, Math.min(radius, Math.min(width / 2, height / 2)));
        if (radius <= 1) {
            context.fillGradient(x, y, x + width, y + height, topColor, bottomColor);
            return;
        }

        // Верхняя часть со скруглением
        for (int i = 0; i < radius; i++) {
            float t = (float) i / (float) Math.max(1, height - 1);
            int col = lerpColor(topColor, bottomColor, t);
            int dy = radius - i;
            int inset = (int) Math.round(radius - Math.sqrt(Math.max(0, radius * radius - dy * dy)));
            context.fill(x + inset, y + i, x + width - inset, y + i + 1, col);
        }

        // Основное тело (один быстрый градиентный прямоугольник)
        int midTopCol = lerpColor(topColor, bottomColor, (float) radius / (float) Math.max(1, height - 1));
        int midBotCol = lerpColor(topColor, bottomColor, (float) (height - radius) / (float) Math.max(1, height - 1));
        context.fillGradient(x, y + radius, x + width, y + height - radius, midTopCol, midBotCol);

        // Нижняя часть со скруглением
        for (int i = height - radius; i < height; i++) {
            float t = (float) i / (float) Math.max(1, height - 1);
            int col = lerpColor(topColor, bottomColor, t);
            int dy = i - (height - radius);
            int inset = (int) Math.round(radius - Math.sqrt(Math.max(0, radius * radius - dy * dy)));
            context.fill(x + inset, y + i, x + width - inset, y + i + 1, col);
        }
    }

    /**
     * Цветные внешние свечения отключены для строгого плоского монохромного стиля.
     */
    public static void drawSoftGlow(DrawContext context, int x, int y, int width, int height, int radius, int glowRadius, int glowColor) {
        // No-op in monochrome flat UI
    }

    /**
     * Плоская карточка с чёткой 1px рамкой через 4 context.fill.
     */
    public static void drawFlatCard(DrawContext context, int x, int y, int width, int height, int bgColor, int borderColor) {
        if (context == null || width <= 0 || height <= 0) return;
        context.fill(x, y, x + width, y + height, bgColor);
        if ((borderColor & 0xFF000000) != 0) {
            drawBorder(context, x, y, width, height, borderColor);
        }
    }

    /**
     * Отрисовка закругленной капсулы (Pill / Badge).
     */
    public static void drawPill(DrawContext context, int x, int y, int width, int height, int bgColor, int borderColor) {
        int radius = height / 2;
        drawRoundedRect(context, x, y, width, height, radius, bgColor);
        if ((borderColor & 0xFF000000) != 0) {
            drawRoundedOutline(context, x, y, width, height, radius, borderColor);
        }
    }

    public static int multiplyAlpha(int color, float factor) {
        int a = Math.round(((color >> 24) & 0xFF) * factor);
        a = MathHelper.clamp(a, 0, 255);
        return (a << 24) | (color & 0x00FFFFFF);
    }

    public static int lerpColor(int c1, int c2, float t) {
        t = MathHelper.clamp(t, 0f, 1f);
        int a1 = (c1 >> 24) & 0xFF, r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int a2 = (c2 >> 24) & 0xFF, r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int a = (int) (a1 + (a2 - a1) * t);
        int r = (int) (r1 + (r2 - r1) * t);
        int g = (int) (g1 + (g2 - g1) * t);
        int b = (int) (b1 + (b2 - b1) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static float easeOutCubic(float x) {
        return 1.0f - (float) Math.pow(1.0f - MathHelper.clamp(x, 0f, 1f), 3);
    }

    public static float easeInOutQuad(float x) {
        x = MathHelper.clamp(x, 0f, 1f);
        return x < 0.5f ? 2f * x * x : 1f - (float) Math.pow(-2f * x + 2f, 2) / 2f;
    }

    public static int hsvToRgb(float h, float s, float v) {
        h = ((h % 360f) + 360f) % 360f;
        s = MathHelper.clamp(s, 0f, 1f);
        v = MathHelper.clamp(v, 0f, 1f);

        float c = v * s;
        float x = c * (1f - Math.abs((h / 60f) % 2f - 1f));
        float m = v - c;

        float r = 0, g = 0, b = 0;
        int sextant = (int) (h / 60f);
        switch (sextant) {
            case 0 -> { r = c; g = x; b = 0; }
            case 1 -> { r = x; g = c; b = 0; }
            case 2 -> { r = 0; g = c; b = x; }
            case 3 -> { r = 0; g = x; b = c; }
            case 4 -> { r = x; g = 0; b = c; }
            default -> { r = c; g = 0; b = x; }
        }

        int ir = MathHelper.clamp((int) ((r + m) * 255f), 0, 255);
        int ig = MathHelper.clamp((int) ((g + m) * 255f), 0, 255);
        int ib = MathHelper.clamp((int) ((b + m) * 255f), 0, 255);

        return 0xFF000000 | (ir << 16) | (ig << 8) | ib;
    }

    public static void rgbToHsv(int rgb, float[] hsv) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        float rf = r / 255f;
        float gf = g / 255f;
        float bf = b / 255f;

        float max = Math.max(rf, Math.max(gf, bf));
        float min = Math.min(rf, Math.min(gf, bf));
        float delta = max - min;

        float h = 0f;
        if (delta != 0f) {
            if (max == rf) {
                h = ((gf - bf) / delta) % 6f;
            } else if (max == gf) {
                h = ((bf - rf) / delta) + 2f;
            } else {
                h = ((rf - gf) / delta) + 4f;
            }
            h *= 60f;
            if (h < 0f) h += 360f;
        }

        float s = (max == 0f) ? 0f : (delta / max);
        float v = max;

        hsv[0] = h;
        hsv[1] = s;
        hsv[2] = v;
    }

    public static void drawHueBar(DrawContext context, int x, int y, int width, int height) {
        for (int i = 0; i < width; i++) {
            float hue = (float) i / (float) Math.max(1, width - 1) * 360f;
            int col = hsvToRgb(hue, 1f, 1f);
            context.fill(x + i, y, x + i + 1, y + height, col);
        }
        drawRoundedOutline(context, x, y, width, height, 2, 0x44FFFFFF);
    }

    public static void drawSaturationValueBox(DrawContext context, int x, int y, int width, int height, float hue) {
        for (int i = 0; i < width; i++) {
            float s = (float) i / (float) Math.max(1, width - 1);
            int topColor = hsvToRgb(hue, s, 1.0f);
            context.fillGradient(x + i, y, x + i + 1, y + height, topColor, 0xFF000000);
        }
        drawRoundedOutline(context, x, y, width, height, 2, 0x44FFFFFF);
    }

    public static void drawGradientLineH(DrawContext context, int x, int y, int width, int height, int startColor, int endColor) {
        if (width <= 0 || height <= 0) return;
        for (int i = 0; i < width; i++) {
            float t = (float) i / (float) Math.max(1, width - 1);
            int col = lerpColor(startColor, endColor, t);
            context.fill(x + i, y, x + i + 1, y + height, col);
        }
    }

    public static void drawCyberCard(DrawContext context, int x, int y, int width, int height, int radius, int bgColor, int borderColor, int glowColor) {
        drawFlatCard(context, x, y, width, height, bgColor, borderColor);
    }

    public static void drawSlider(DrawContext context, int x, int y, int width, int height, float value, int trackColor, int activeStart, int activeEnd, int knobBorder) {
        value = MathHelper.clamp(value, 0f, 1f);
        int trackHeight = Math.max(4, height / 3);
        int trackY = y + (height - trackHeight) / 2;

        // Тёмная направляющая (#1E1E24) + тонкая рамка (#24242A)
        context.fill(x, trackY, x + width, trackY + trackHeight, EclipseColors.TRACK_BG);
        drawBorder(context, x, trackY, width, trackHeight, EclipseColors.BORDER);

        // Заполненная часть — чистый белый (#F4F4F5)
        int fillWidth = (int) (width * value);
        if (fillWidth > 0) {
            context.fill(x, trackY, x + fillWidth, trackY + trackHeight, EclipseColors.ACCENT_WHITE);
        }

        // Ползунок — чистый белый (#F4F4F5) с тёмной рамкой (#09090B)
        int knobSize = height;
        int knobX = (int) (x + (width - knobSize) * value);
        context.fill(knobX, y, knobX + knobSize, y + knobSize, EclipseColors.ACCENT_WHITE);
        drawBorder(context, knobX, y, knobSize, knobSize, EclipseColors.BG_WINDOW);
    }

    public static void drawToggleSwitch(DrawContext context, int x, int y, int width, int height, boolean active, float animProgress) {
        animProgress = MathHelper.clamp(animProgress, 0f, 1f);

        int trackColor = lerpColor(EclipseColors.TRACK_BG, EclipseColors.ACCENT_WHITE, animProgress);
        int borderColor = lerpColor(EclipseColors.BORDER, EclipseColors.BORDER_ACTIVE, animProgress);

        context.fill(x, y, x + width, y + height, trackColor);
        drawBorder(context, x, y, width, height, borderColor);

        float easedProgress = AnimationUtil.easeOutQuart(animProgress);
        int knobDiameter = height - 4;
        int minKnobX = x + 2;
        int maxKnobX = x + width - knobDiameter - 2;
        int knobX = Math.round(minKnobX + (maxKnobX - minKnobX) * easedProgress);
        int knobY = y + 2;

        // Выключен — серый ползунок; включён — графит #0E1014
        int knobColor = lerpColor(EclipseColors.TEXT_SECONDARY, EclipseColors.TEXT_ON_ACCENT, animProgress);
        context.fill(knobX, knobY, knobX + knobDiameter, knobY + knobDiameter, knobColor);
    }

    /**
     * Четыре угловые риски в стиле технического чертежа (┌ ┐ └ ┘).
     */
    public static void drawCornerTicks(DrawContext context, int x, int y, int width, int height, int len, int color) {
        if (context == null || width < 4 || height < 4 || len <= 0) return;
        int l = Math.min(len, Math.min(width / 2, height / 2));
        // Верх-лево
        context.fill(x, y, x + l, y + 1, color);
        context.fill(x, y + 1, x + 1, y + l, color);
        // Верх-право
        context.fill(x + width - l, y, x + width, y + 1, color);
        context.fill(x + width - 1, y + 1, x + width, y + l, color);
        // Низ-лево
        context.fill(x, y + height - 1, x + l, y + height, color);
        context.fill(x, y + height - l, x + 1, y + height - 1, color);
        // Низ-право
        context.fill(x + width - l, y + height - 1, x + width, y + height, color);
        context.fill(x + width - 1, y + height - l, x + width, y + height - 1, color);
    }

    /**
     * Сплошная мягкая шапка снега сверху окна или карточки (без разрывов и пунктира).
     */
    public static void drawFrostRim(DrawContext context, int x, int y, int width, int color) {
        drawFrostRim(context, x, y, width, color, false);
    }

    public static void drawFrostRim(DrawContext context, int x, int y, int width, int color, boolean compact) {
        if (context == null || width < 14) return;
        int pad = compact ? 3 : 5;
        int usableW = width - pad * 2;
        if (usableW <= 4) return;

        float baseAlpha = ((color >>> 24) & 0xFF) / 255.0f;
        float maxH = compact ? 2.4f : 4.2f;
        float seed = ((x * 31 + width * 17) & 255) * 0.11f;

        for (int i = 0; i < usableW; i++) {
            float t = (float) i / (float) (usableW - 1);
            // Плавный спад к левому и правому краям рамки
            float edge = Math.min(Math.min(t / 0.10f, (1.0f - t) / 0.10f), 1.0f);
            float env = edge * edge * (3.0f - 2.0f * edge);

            // Органичные плавные сугробы
            float wave = 0.56f
                    + 0.24f * MathHelper.sin(i * 0.085f + seed)
                    + 0.13f * MathHelper.cos(i * 0.21f + seed * 1.7f)
                    + 0.07f * MathHelper.sin(i * 0.43f - seed * 0.6f);
            float h = maxH * env * MathHelper.clamp(wave, 0.25f, 1.0f);
            if (h <= 0.15f) continue;

            int px = x + pad + i;
            int fullRows = (int) Math.floor(h);
            float frac = h - fullRows;

            // Нижний слой на самой рамке — чуть прохладнее для объёма
            for (int r = 0; r < fullRows; r++) {
                float v = fullRows > 1 ? (float) r / (float) (fullRows - 1) : 1.0f;
                int rgb = lerpColor(0xFF9EB2C8, 0xFFEAF2FA, v) & 0x00FFFFFF;
                int a = MathHelper.clamp(Math.round((0.78f + 0.18f * v) * baseAlpha * 255.0f), 0, 255);
                context.fill(px, y - r, px + 1, y - r + 1, (a << 24) | rgb);
            }
            // Мягкая верхняя кромка для сглаживания
            if (frac > 0.08f) {
                int aTop = MathHelper.clamp(Math.round(frac * 0.92f * baseAlpha * 255.0f), 0, 255);
                context.fill(px, y - fullRows, px + 1, y - fullRows + 1, (aTop << 24) | 0x00EEF5FC);
            }
        }
    }

    /**
     * Лёгкий иней и снежная пыль по боковым краям карточки/шапки (как на референсе).
     */
    public static void drawFrostEdgeDust(DrawContext context, int x, int y, int width, int height, float alpha) {
        if (context == null || width < 40 || height < 14 || alpha <= 0.02f) return;
        int zoneW = Math.min(46, width / 4);
        int innerH = height - 2;
        if (zoneW < 6 || innerH < 6) return;

        // Левая и правая припорошенные зоны
        for (int i = 0; i < 28; i++) {
            int h = (i * 1103515245 + 12345 + width * 7) & 0x7FFFFFFF;
            boolean right = (i & 1) == 1;
            float dist = ((h & 255) / 255.0f);
            float bias = dist * dist; // плотнее у края, мягко сходит на нет к центру
            int dx = Math.round(bias * zoneW);
            int dy = 1 + ((h >> 8) % innerH);
            int px = right ? (x + width - 2 - dx) : (x + 1 + dx);
            float speckAlpha = (1.0f - bias) * (0.20f + ((h >> 16) & 3) * 0.08f) * alpha;
            int col = multiplyAlpha(EclipseColors.FROST_FLAKE, speckAlpha);
            context.fill(px, y + dy, px + 1, y + dy + 1, col);
        }

        // Пара едва заметных диагональных кристалликов инея в углах
        int scratchCol = multiplyAlpha(EclipseColors.FROST_TICK, 0.16f * alpha);
        int hMax = Math.min(12, innerH - 2);
        for (int s = 0; s < hMax; s++) {
            int sxL = x + 3 + s;
            int syL = y + height - 3 - s;
            context.fill(sxL, syL, sxL + 1, syL + 1, scratchCol);

            int sxR = x + width - 4 - s;
            int syR = y + 2 + s;
            context.fill(sxR, syR, sxR + 1, syR + 1, scratchCol);
        }
    }

    /**
     * Миниатюрная пиксельная снежинка 5×5 (плюс + угловые пиксели).
     */
    public static void drawTinySnowflake(DrawContext context, int cx, int cy, int color) {
        if (context == null) return;
        context.fill(cx - 2, cy, cx + 3, cy + 1, color);
        context.fill(cx, cy - 2, cx + 1, cy + 3, color);
        int soft = multiplyAlpha(color, 0.55f);
        context.fill(cx - 1, cy - 1, cx, cy, soft);
        context.fill(cx + 1, cy - 1, cx + 2, cy, soft);
        context.fill(cx - 1, cy + 1, cx, cy + 2, soft);
        context.fill(cx + 1, cy + 1, cx + 2, cy + 2, soft);
    }

    /**
     * Компактная пиксельная новогодняя шапка (9×6), приглушённый зимний кармин и белый мех.
     */
    public static void drawTinySantaHat(DrawContext context, int x, int y, float alpha) {
        if (context == null || alpha <= 0.01f) return;
        int red = multiplyAlpha(EclipseColors.NY_CRIMSON, alpha);
        int redDark = multiplyAlpha(EclipseColors.NY_CRIMSON_DARK, alpha);
        int brim = multiplyAlpha(EclipseColors.NY_BRIM, alpha);

        // Загнутый кончик вправо + помпон
        context.fill(x + 4, y, x + 7, y + 1, red);
        context.fill(x + 7, y + 1, x + 8, y + 2, redDark);
        context.fill(x + 8, y + 1, x + 10, y + 3, brim);
        // Основной колпак
        context.fill(x + 2, y + 1, x + 7, y + 2, red);
        context.fill(x + 1, y + 2, x + 7, y + 4, red);
        context.fill(x + 5, y + 3, x + 7, y + 4, redDark);
        // Белая опушка снизу
        context.fill(x, y + 4, x + 7, y + 6, brim);
    }

    /**
     * Лёгкий ненавязчивый снегопад строго по краям/шапке внутри рамки меню (10 точек + 2 снежинки).
     */
    public static void drawMenuFrostParticles(DrawContext context, int x, int y, int width, int height, float alpha) {
        if (context == null || width < 100 || height < 80 || alpha <= 0.05f) return;
        float t = (System.currentTimeMillis() % 600000L) / 1000.0f;

        // Мелкие точки-снежинки в верхней полосе и по бокам
        for (int i = 0; i < 12; i++) {
            float seedX = ((i * 89 + 23) % 100) / 100.0f;
            float speed = 9.0f + (i % 4) * 3.5f;
            float drift = MathHelper.sin(t * (0.7f + (i % 3) * 0.25f) + i * 1.9f) * 6.0f;
            float fx = x + 10 + seedX * (width - 20) + drift;
            float fy = y + 6 + ((t * speed + i * 47.0f) % Math.max(1.0f, height - 12));

            // Сильнее видны в верхней части, к низу мягко гаснут
            float vFade = 1.0f - MathHelper.clamp((fy - y) / (float) height, 0.0f, 1.0f) * 0.65f;
            int col = multiplyAlpha(EclipseColors.FROST_FLAKE, alpha * (0.18f + (i % 3) * 0.07f) * vFade);
            int sz = (i % 5 == 0) ? 2 : 1;
            context.fill(Math.round(fx), Math.round(fy), Math.round(fx) + sz, Math.round(fy) + sz, col);
        }

        // Две аккуратные пиксельные снежинки в верхних углах (за пределами основного текста)
        int flakeAlpha = multiplyAlpha(EclipseColors.FROST_TICK, alpha * 0.48f);
        drawTinySnowflake(context, x + width - 16, y + 48 + Math.round(MathHelper.sin(t * 0.8f) * 2.0f), flakeAlpha);
        drawTinySnowflake(context, x + 16, y + height - 22 + Math.round(MathHelper.cos(t * 0.7f) * 1.5f), flakeAlpha);
    }
}

