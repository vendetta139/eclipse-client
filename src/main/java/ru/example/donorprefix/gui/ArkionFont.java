package ru.example.donorprefix.gui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Единый шрифт ARKION (Segoe UI Semibold — donor-prefix-client:modern)
 * с кэшированием строк и запасным откатом на системные/ванильные глифы для иконок.
 */
public final class ArkionFont {

    public static final Identifier FONT_ID = Identifier.of("donor-prefix-client", "modern");
    public static final StyleSpriteSource FONT_SOURCE = new StyleSpriteSource.Font(FONT_ID);
    public static final Style FONT_STYLE = Style.EMPTY.withFont(FONT_SOURCE);

    private static final int MAX_STRING_CACHE = 1024;
    private static final ConcurrentHashMap<String, Text> STRING_CACHE = new ConcurrentHashMap<>(256);

    private ArkionFont() {}

    public static Text styled(String s) {
        if (s == null || s.isEmpty()) return Text.empty();
        Text cached = STRING_CACHE.get(s);
        if (cached != null) return cached;
        Text created = Text.literal(s).setStyle(FONT_STYLE);
        if (STRING_CACHE.size() < MAX_STRING_CACHE) {
            STRING_CACHE.putIfAbsent(s, created);
        }
        return created;
    }

    public static Text styled(Text t) {
        if (t == null) return Text.empty();
        if (isFullyStyled(t)) return t;
        return applyFont(t);
    }

    private static boolean isFullyStyled(Text t) {
        if (!FONT_SOURCE.equals(t.getStyle().getFont())) return false;
        List<Text> siblings = t.getSiblings();
        for (int i = 0, len = siblings.size(); i < len; i++) {
            if (!isFullyStyled(siblings.get(i))) return false;
        }
        return true;
    }

    private static MutableText applyFont(Text src) {
        Style st = src.getStyle();
        Style next = FONT_SOURCE.equals(st.getFont()) ? st : st.withFont(FONT_SOURCE);
        MutableText out = MutableText.of(src.getContent()).setStyle(next);
        List<Text> siblings = src.getSiblings();
        for (int i = 0, len = siblings.size(); i < len; i++) {
            out.append(applyFont(siblings.get(i)));
        }
        return out;
    }

    public static int width(TextRenderer tr, String s) {
        if (tr == null || s == null || s.isEmpty()) return 0;
        return tr.getWidth(styled(s));
    }

    public static int width(TextRenderer tr, Text t) {
        if (tr == null || t == null) return 0;
        return tr.getWidth(styled(t));
    }

    public static String trimToWidth(TextRenderer tr, String text, int maxWidth) {
        if (text == null || tr == null || maxWidth <= 8) return "";
        if (width(tr, text) <= maxWidth) return text;
        int dotsW = width(tr, "...");
        int budget = Math.max(4, maxWidth - dotsW);
        int lo = 0;
        int hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (width(tr, text.substring(0, mid)) <= budget) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo > 0 ? text.substring(0, lo) + "..." : "...";
    }

    public static void draw(DrawContext context, TextRenderer tr, String text, int x, int y, int color, boolean shadow) {
        if (context == null || tr == null || text == null || text.isEmpty()) return;
        context.drawText(tr, styled(text), x, y, color, shadow);
    }

    public static void draw(DrawContext context, TextRenderer tr, Text text, int x, int y, int color, boolean shadow) {
        if (context == null || tr == null || text == null) return;
        context.drawText(tr, styled(text), x, y, color, shadow);
    }
}
