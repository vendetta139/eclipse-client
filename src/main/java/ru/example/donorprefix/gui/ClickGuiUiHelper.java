package ru.example.donorprefix.gui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import ru.eclipse.client.module.setting.NumberSetting;
import ru.example.donorprefix.visual.VisualConfig;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Общая палитра тем, кэш чистого форматирования значений и компактные элементы
 * аккордеона/2-колоночной сетки для ClickGUI и PrefixMenuScreen.
 */
public final class ClickGuiUiHelper {

    public static final class Palette {
        public int windowBg;
        public int headerBarBg;
        public int sidebarBg;
        public int cardHeaderBg;
        public int cardHeaderHoverBg;
        public int cardBodyBg;
        public int border;
        public int borderActive;
        public int innerDivider;
        public int textPrimary;
        public int textSecondary;
        public int textMuted;
        public int accentBg;
        public int textOnAccent;
        public int trackBg;
        public int segBg;
        public boolean darkTheme;
    }

    private static final class CachedValue {
        double value = Double.NaN;
        Text text = Text.empty();
    }

    private static final Palette PALETTE = new Palette();
    private static final Map<Object, CachedValue> SLIDER_TEXT_CACHE = new IdentityHashMap<>();

    private ClickGuiUiHelper() {}

    public static Palette resolvePalette() {
        VisualConfig cfg = VisualConfig.getCurrentOrNull();
        int preset = cfg != null ? cfg.themePreset : 0;

        if (preset == 2) { // Inverted (светлая бумага чертежа, тёмный текст без тени)
            PALETTE.darkTheme = false;
            PALETTE.windowBg = 0xEEF0F3F7;
            PALETTE.headerBarBg = 0xFFE5EAF0;
            PALETTE.sidebarBg = 0xFFE8EDF3;
            PALETTE.cardHeaderBg = 0xFFDEE4EC;
            PALETTE.cardHeaderHoverBg = 0xFFD4DCE6;
            PALETTE.cardBodyBg = 0xFFD0D8E2;
            PALETTE.border = 0xFFB2BCC9;
            PALETTE.borderActive = 0xFF0E1014;
            PALETTE.innerDivider = 0xFFBCC6D3;
            PALETTE.textPrimary = 0xFF0E1014;
            PALETTE.textSecondary = 0xFF4C5563;
            PALETTE.textMuted = 0xFF6B7585;
            PALETTE.accentBg = 0xFF0E1014;
            PALETTE.textOnAccent = 0xFFE8EDF4;
            PALETTE.trackBg = 0xFFB5BFCB;
            PALETTE.segBg = 0xFFC7D0DC;
        } else if (preset == 1) { // Ghost (прозрачный морозный грифель)
            PALETTE.darkTheme = true;
            PALETTE.windowBg = 0xB00E1014;
            PALETTE.headerBarBg = 0xC2141820;
            PALETTE.sidebarBg = 0xA00E1014;
            PALETTE.cardHeaderBg = 0xBE15181E;
            PALETTE.cardHeaderHoverBg = 0xD01E232C;
            PALETTE.cardBodyBg = 0xCC0B0D11;
            PALETTE.border = 0xAA323A47;
            PALETTE.borderActive = 0xFFB8C4D4;
            PALETTE.innerDivider = 0x992A303C;
            PALETTE.textPrimary = 0xFFE8EDF4;
            PALETTE.textSecondary = 0xFF8C97A7;
            PALETTE.textMuted = 0xFF616B7A;
            PALETTE.accentBg = 0xFFB8C4D4;
            PALETTE.textOnAccent = 0xFF0E1014;
            PALETTE.trackBg = 0xB8212630;
            PALETTE.segBg = 0xB8151921;
        } else { // Frost Blueprint (матовый грифель #0E1014, карточки #15181E, тело #0B0D11)
            PALETTE.darkTheme = true;
            PALETTE.windowBg = 0xF20E1014;
            PALETTE.headerBarBg = 0xFF13161C;
            PALETTE.sidebarBg = 0xFF0E1014;
            PALETTE.cardHeaderBg = 0xFF15181E;
            PALETTE.cardHeaderHoverBg = 0xFF1D222B;
            PALETTE.cardBodyBg = 0xFF0B0D11;
            PALETTE.border = 0xFF2A303C;
            PALETTE.borderActive = 0xFFB8C4D4;
            PALETTE.innerDivider = 0xFF232934;
            PALETTE.textPrimary = 0xFFE8EDF4;
            PALETTE.textSecondary = 0xFF8590A0;
            PALETTE.textMuted = 0xFF5A6370;
            PALETTE.accentBg = 0xFFB8C4D4;
            PALETTE.textOnAccent = 0xFF0E1014;
            PALETTE.trackBg = 0xFF212630;
            PALETTE.segBg = 0xFF13171E;
        }
        return PALETTE;
    }

    public static void drawText(DrawContext context, TextRenderer tr, String text, int x, int y, int color) {
        if (context == null || tr == null || text == null) return;
        ArkionFont.draw(context, tr, text, x, y, color, shouldDrawShadow(color));
    }

    public static void drawText(DrawContext context, TextRenderer tr, Text text, int x, int y, int color) {
        if (context == null || tr == null || text == null) return;
        ArkionFont.draw(context, tr, text, x, y, color, shouldDrawShadow(color));
    }

    public static void drawCenteredText(DrawContext context, TextRenderer tr, String text, int centerX, int y, int color) {
        if (context == null || tr == null || text == null) return;
        int w = ArkionFont.width(tr, text);
        ArkionFont.draw(context, tr, text, centerX - w / 2, y, color, shouldDrawShadow(color));
    }

    public static void drawCenteredText(DrawContext context, TextRenderer tr, Text text, int centerX, int y, int color) {
        if (context == null || tr == null || text == null) return;
        int w = ArkionFont.width(tr, text);
        ArkionFont.draw(context, tr, text, centerX - w / 2, y, color, shouldDrawShadow(color));
    }

    private static boolean shouldDrawShadow(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        return (r * 299 + g * 587 + b * 114) / 1000 >= 72;
    }

    public static int lerpBetween(int colorA, int colorB, float t) {
        return AnimationUtil.lerpColor(colorA, colorB, MathHelper.clamp(t, 0.0f, 1.0f));
    }

    public static String trimToWidth(TextRenderer tr, String text, int maxWidth) {
        return ArkionFont.trimToWidth(tr, text, maxWidth);
    }

    /**
     * Возвращает кэшированный Text для NumberSetting без String.format на каждом кадре.
     */
    public static Text getCachedFormattedValue(NumberSetting ns) {
        double val = ns.getValue();
        CachedValue entry = SLIDER_TEXT_CACHE.get(ns);
        if (entry != null && Double.compare(entry.value, val) == 0) {
            return entry.text;
        }
        if (entry == null) {
            entry = new CachedValue();
            SLIDER_TEXT_CACHE.put(ns, entry);
        }
        entry.value = val;
        entry.text = Text.literal(formatSettingValue(ns.getName(), val, ns.getMin(), ns.getMax(), ns.getStep(), ns.getSuffix()));
        return entry.text;
    }

    public static String formatSettingValue(String name, double val, double min, double max, double step, String suffix) {
        String lowName = name != null ? name.toLowerCase() : "";
        String cleanSuffix = suffix != null ? suffix : "";

        // Плавность: целое число, при 0 -> "Сразу"
        if (lowName.contains("плавност")) {
            int iv = (int) Math.round(val);
            return iv == 0 ? "Сразу" : Integer.toString(iv);
        }

        // Прозрачность (0.10..1.00) -> проценты 25%, 85%
        if (lowName.contains("прозрач")) {
            return Math.round(val * 100.0) + "%";
        }

        // Пиксели -> "1 px", "6 px"
        if ("px".equalsIgnoreCase(cleanSuffix) || "пикс".equalsIgnoreCase(cleanSuffix)) {
            return Math.round(val) + " px";
        }

        // Целочисленный шаг (размер, зазор, толщина, интервал, тики)
        if (step >= 0.999) {
            return Math.round(val) + cleanSuffix;
        }

        // Дробные шаги (без хвостовых .00)
        int scaled = (int) Math.round(val * 100.0);
        if (scaled == 0) {
            return "0" + cleanSuffix;
        }
        StringBuilder sb = new StringBuilder(12);
        if (scaled < 0) {
            sb.append('-');
            scaled = -scaled;
        }
        int whole = scaled / 100;
        int frac = scaled % 100;
        sb.append(whole);
        if (frac != 0) {
            sb.append('.');
            if (frac < 10) {
                sb.append('0').append(frac);
            } else if (frac % 10 == 0) {
                sb.append(frac / 10);
            } else {
                sb.append(frac);
            }
        }
        sb.append(cleanSuffix);
        return sb.toString();
    }

    public static void drawMainToggle(DrawContext context, Palette p, int x, int y, float anim) {
        int w = 28;
        int h = 15;
        int bg = lerpBetween(p.trackBg, p.accentBg, anim);
        int border = lerpBetween(p.border, p.borderActive, anim);
        RenderUtils.drawFlatCard(context, x, y, w, h, bg, border);
        int knobSize = 11;
        int knobX = Math.round(x + 2 + anim * (w - knobSize - 4));
        int knobCol = lerpBetween(p.textSecondary, p.textOnAccent, anim);
        context.fill(knobX, y + 2, knobX + knobSize, y + 2 + knobSize, knobCol);
    }

    public static void drawMiniToggle(DrawContext context, Palette p, int x, int y, boolean on, boolean dimmed) {
        drawMiniToggle(context, p, x, y, on ? 1.0f : 0.0f, dimmed);
    }

    public static void drawMiniToggle(DrawContext context, Palette p, int x, int y, float anim, boolean dimmed) {
        int w = 22;
        int h = 11;
        float t = MathHelper.clamp(anim, 0.0f, 1.0f);
        int offBg = p.trackBg;
        int onBg = dimmed ? lerpBetween(p.cardBodyBg, p.accentBg, 0.45f) : p.accentBg;
        int bg = lerpBetween(offBg, onBg, t);
        int border = lerpBetween(p.border, dimmed ? p.border : p.borderActive, t);
        RenderUtils.drawFlatCard(context, x, y, w, h, bg, border);
        int knobSize = 7;
        int knobX = Math.round(x + 2 + t * (w - knobSize - 4));
        int offKnob = dimmed ? p.textMuted : p.textSecondary;
        int knobCol = lerpBetween(offKnob, p.textOnAccent, t);
        context.fill(knobX, y + 2, knobX + knobSize, y + 2 + knobSize, knobCol);
    }

    public static void drawCompactSliderCell(
            DrawContext context, TextRenderer tr, Palette p,
            int x, int y, int w, String label, Text valueText, float pct, boolean dimmed, boolean hovered
    ) {
        drawCompactSliderCell(context, tr, p, x, y, w, label, valueText, pct, dimmed, hovered ? 1.0f : 0.0f);
    }

    public static void drawCompactSliderCell(
            DrawContext context, TextRenderer tr, Palette p,
            int x, int y, int w, String label, Text valueText, float pct, boolean dimmed, float hoverAnim
    ) {
        float h = MathHelper.clamp(hoverAnim, 0.0f, 1.0f);
        int baseLabel = lerpBetween(p.textSecondary, p.textPrimary, 0.72f);
        int labelCol = dimmed ? p.textMuted : lerpBetween(baseLabel, p.textPrimary, h);
        int valCol = dimmed ? p.textMuted : p.textPrimary;

        drawText(context, tr, label, x, y + 2, labelCol);
        int vw = tr.getWidth(valueText);
        drawText(context, tr, valueText, x + w - vw, y + 2, valCol);

        int trackY = y + 15;
        int trackH = 2;
        context.fill(x, trackY, x + w, trackY + trackH, p.trackBg);

        float clamped = MathHelper.clamp(pct, 0.0f, 1.0f);
        int fillW = Math.round(w * clamped);
        int activeFill = dimmed ? lerpBetween(p.trackBg, p.accentBg, 0.42f) : p.accentBg;
        if (fillW > 0) {
            context.fill(x, trackY, x + fillW, trackY + trackH, activeFill);
        }

        int knobX = MathHelper.clamp(x + fillW - 2, x, x + w - 4);
        int knobH = h > 0.45f ? 8 : 6;
        int knobTop = trackY + 1 - knobH / 2;
        context.fill(knobX, knobTop, knobX + 4, knobTop + knobH, activeFill);
    }

    public static void drawSegmentedBar(
            DrawContext context, TextRenderer tr, Palette p,
            int x, int y, int w, String label, String[] options, int selectedIndex, boolean dimmed, int mouseX, int mouseY
    ) {
        int labelCol = dimmed ? p.textMuted : lerpBetween(p.textSecondary, p.textPrimary, 0.72f);
        int barW;
        int barX;

        if (label != null && !label.isEmpty()) {
            drawText(context, tr, label, x, y + 5, labelCol);
            int labelW = ArkionFont.width(tr, label) + 10;
            int minBarW = Math.min(w - labelW, Math.max(120, options.length * 56));
            barW = Math.max(96, Math.min(w - labelW, Math.max(minBarW, (int) (w * 0.56f))));
            barX = x + w - barW;
        } else {
            barX = x;
            barW = w;
        }

        int barY = y + 1;
        int barH = 16;
        RenderUtils.drawFlatCard(context, barX, barY, barW, barH, p.segBg, p.border);

        int count = options.length;
        int innerW = barW - 2;
        for (int i = 0; i < count; i++) {
            int segX = barX + 1 + (innerW * i) / count;
            int segNextX = barX + 1 + (innerW * (i + 1)) / count;
            int segW = segNextX - segX;
            boolean sel = (i == selectedIndex);
            boolean hov = mouseX >= segX && mouseX < segNextX && mouseY >= barY && mouseY <= barY + barH;

            if (sel) {
                int selBg = dimmed ? lerpBetween(p.segBg, p.accentBg, 0.45f) : p.accentBg;
                int selTxt = dimmed ? p.textPrimary : p.textOnAccent;
                context.fill(segX, barY + 1, segNextX, barY + barH - 1, selBg);
                ArkionFont.draw(context, tr, options[i], segX + (segW - ArkionFont.width(tr, options[i])) / 2, barY + 4, selTxt, false);
            } else {
                if (hov) {
                    context.fill(segX, barY + 1, segNextX, barY + barH - 1, p.cardHeaderHoverBg);
                }
                int txtCol = dimmed ? p.textMuted : (hov ? p.textPrimary : p.textSecondary);
                drawCenteredText(context, tr, options[i], segX + segW / 2, barY + 4, txtCol);
            }

            if (i < count - 1) {
                context.fill(segNextX, barY + 2, segNextX + 1, barY + barH - 2, p.border);
            }
        }
    }
}
