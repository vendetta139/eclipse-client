package ru.example.donorprefix.visual;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.*;
import net.minecraft.item.ItemGroup;
import net.minecraft.screen.AbstractFurnaceScreenHandler;
import net.minecraft.screen.BrewingStandScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;
import ru.eclipse.client.module.ModuleManager;
import ru.eclipse.client.module.impl.CustomInventoryModule;
import ru.example.donorprefix.gui.AnimationUtil;
import ru.example.donorprefix.gui.ArkionFont;
import ru.example.donorprefix.gui.EclipseColors;
import ru.example.donorprefix.gui.RenderUtils;

import java.util.List;

/**
 * Многослойный монохромный процедурный рендер инвентаря, контейнеров и тултипов ECLIPSE (1.21.11).
 * Поддерживает Obsidian, Ghost и Inverted; ноль аллокаций в render().
 */
public final class CustomInventoryRenderer {

    public interface AnimHost {
        float eclipseGetOpenAlpha();
    }

    private static final long OPEN_ANIM_NANOS = 120_000_000L; // 120 мс
    private static final int VANILLA_DEFAULT_GRAY = 0xFF404040;
    private static final int VANILLA_DEFAULT_GRAY_RGB = 0x00404040;

    private static final int SEAM_NONE = 0;
    private static final int SEAM_TOP = 1;
    private static final int SEAM_BOTTOM = 2;

    // Палитра текущего кадра (без аллокаций)
    private static int colWindowBg;
    private static int colWindowBorder;
    private static int colWindowInnerHighlight;
    private static int colShadow1;
    private static int colShadow2;
    private static int colShadow3;
    private static int colShadow4;
    private static int colSlotBg;
    private static int colSlotInnerShadow;
    private static int colNicheBg;
    private static int colNicheBorder;
    private static int colCornerAccent;
    private static int colDivider;
    private static int colHighlightFill;
    private static int colHighlightBorder;
    private static int colTitleText;
    private static int colTrackBg;
    private static int colIndicatorFill;
    private static int colSlimArrow;
    private static int colTabInactiveBg;
    private static int colTabHoverBg;
    private static int colTabInactiveBorder;
    private static int colActiveTabStrip;
    private static int colSearchFocusedBorder;
    private static int colScrollThumb;
    private static int colScrollThumbInactive;
    private static int colDeleteBorder;
    private static int colDeleteCross;
    private static int colTooltipBg;
    private static int colTooltipBorder;
    private static int colTooltipDivider;
    private static boolean drawShadow;

    // Контекст текущего тултипа (без аллокаций)
    private static boolean tooltipHasDivider;
    private static int tooltipFirstLineHeight;

    private CustomInventoryRenderer() {}

    public static boolean isPlayerInventoryEnabled() {
        CustomInventoryModule mod = ModuleManager.CUSTOM_INVENTORY;
        return mod != null && mod.isEnabled() && mod.getInventory().isEnabled();
    }

    public static boolean isContainersEnabled() {
        CustomInventoryModule mod = ModuleManager.CUSTOM_INVENTORY;
        return mod != null && mod.isEnabled() && mod.getContainers().isEnabled();
    }

    public static boolean isTooltipsEnabled() {
        CustomInventoryModule mod = ModuleManager.CUSTOM_INVENTORY;
        return mod != null && mod.isEnabled() && mod.getTooltips().isEnabled();
    }

    public static boolean isAnimationEnabled() {
        CustomInventoryModule mod = ModuleManager.CUSTOM_INVENTORY;
        return mod != null && mod.isEnabled() && mod.getAnimation().isEnabled();
    }

    public static boolean isInvertedTheme() {
        VisualConfig cfg = VisualConfig.getCurrentOrNull();
        return cfg != null && cfg.themePreset == 2;
    }

    public static boolean isPlayerInventoryScreen(Screen screen) {
        return screen instanceof InventoryScreen || screen instanceof CreativeInventoryScreen;
    }

    public static boolean isSupportedContainerScreen(Screen screen) {
        if (!(screen instanceof HandledScreen<?>) || isPlayerInventoryScreen(screen)) {
            return false;
        }
        return !(screen instanceof EnchantmentScreen
                || screen instanceof MerchantScreen
                || screen instanceof BeaconScreen
                || screen instanceof HorseScreen
                || screen instanceof LoomScreen
                || screen instanceof StonecutterScreen
                || screen instanceof CartographyTableScreen);
    }

    public static boolean isScreenHandledByMod(Screen screen) {
        if (isPlayerInventoryScreen(screen)) return isPlayerInventoryEnabled();
        if (isSupportedContainerScreen(screen)) return isContainersEnabled();
        return false;
    }

    public static void setTooltipDivider(boolean hasDivider, int firstLineHeight) {
        tooltipHasDivider = hasDivider;
        tooltipFirstLineHeight = firstLineHeight;
    }

    public static float getAlpha(Object screen) {
        return (screen instanceof AnimHost host) ? host.eclipseGetOpenAlpha() : 1.0f;
    }

    public static float computeOpenProgress(long openNanos) {
        if (!isAnimationEnabled() || openNanos <= 0L) return 1.0f;
        long elapsed = System.nanoTime() - openNanos;
        if (elapsed <= 0L) return 0.0f;
        if (elapsed >= OPEN_ANIM_NANOS) return 1.0f;
        return AnimationUtil.easeOutCubic((float) elapsed / (float) OPEN_ANIM_NANOS);
    }

    public static boolean pushOpenAnimation(DrawContext context, int x, int y, int w, int h, float openProgress) {
        if (context == null || openProgress >= 0.999f) return false;
        Matrix3x2fStack matrices = context.getMatrices();
        if (matrices == null) return false;
        float scale = 0.95f + 0.05f * openProgress;
        float cx = x + w * 0.5f;
        float cy = y + h * 0.5f;
        matrices.pushMatrix();
        matrices.translate(cx, cy);
        matrices.scale(scale, scale);
        matrices.translate(-cx, -cy);
        return true;
    }

    public static void drawWindowAndSlots(DrawContext context, HandledScreen<?> screen, int x, int y, int w, int h, float alpha) {
        if (context == null || screen == null) return;
        resolvePalette(alpha);
        drawLayeredWindow(context, x, y, w, h, SEAM_NONE, 0, 0);
        drawHandlerSlots(context, screen.getScreenHandler(), x, y, w, h);
    }

    public static void drawInventoryBackground(DrawContext context, HandledScreen<?> screen, int x, int y, int w, int h, float alpha) {
        if (context == null || screen == null) return;
        resolvePalette(alpha);
        drawLayeredWindow(context, x, y, w, h, SEAM_NONE, 0, 0);

        // Ниша для 3D-модели игрока с 1px рамкой и угловыми уголками
        drawFramedNicheWithCorners(context, x + 25, y + 7, 51, 72);

        drawHandlerSlots(context, screen.getScreenHandler(), x, y, w, h);

        // Тонкая стрелка между сеткой крафта 2x2 (98..132) и результатом (154, 28)
        drawSlimCraftingArrow(context, x + 135, y + 36, 15);
    }

    public static void drawContainerBackground(DrawContext context, HandledScreen<?> screen, int x, int y, int w, int h, float alpha) {
        drawWindowAndSlots(context, screen, x, y, w, h, alpha);
        if (screen instanceof CraftingScreen) {
            // Стрелка между 3x3 сеткой (30..82) и результатом (124, 35)
            drawSlimCraftingArrow(context, x + 93, y + 43, 20);
        }
    }

    public static void drawFurnaceBackground(DrawContext context, HandledScreen<?> screen, int x, int y, int w, int h, float alpha) {
        drawWindowAndSlots(context, screen, x, y, w, h, alpha);
        if (!(screen.getScreenHandler() instanceof AbstractFurnaceScreenHandler handler)) return;

        // Индикатор пламени / топлива (14x14 на x+56, y+36)
        int fx = x + 56;
        int fy = y + 36;
        RenderUtils.drawFlatCard(context, fx, fy, 14, 14, colNicheBg, colNicheBorder);
        if (handler.isBurning()) {
            float fuelPct = MathHelper.clamp(handler.getFuelProgress(), 0.0f, 1.0f);
            int flameH = MathHelper.clamp(Math.round(fuelPct * 10.0f), 1, 10);
            int bottomY = fy + 12;
            context.fill(fx + 3, bottomY - flameH, fx + 5, bottomY, colIndicatorFill);
            context.fill(fx + 6, bottomY - Math.min(10, flameH + 1), fx + 8, bottomY, colIndicatorFill);
            context.fill(fx + 9, bottomY - Math.max(1, flameH - 1), fx + 11, bottomY, colIndicatorFill);
        }

        // Стрелка прогресса плавки (x+79, y+35)
        drawArrow(context, x + 79, y + 35, 22, MathHelper.clamp(handler.getCookProgress(), 0.0f, 1.0f));
    }

    public static void drawBrewingBackground(DrawContext context, HandledScreen<?> screen, int x, int y, int w, int h, float alpha) {
        drawWindowAndSlots(context, screen, x, y, w, h, alpha);
        if (!(screen.getScreenHandler() instanceof BrewingStandScreenHandler handler)) return;

        // Полоска топлива блейза (x+60, y+44, 18x4)
        int fuelX = x + 60;
        int fuelY = y + 44;
        RenderUtils.drawFlatCard(context, fuelX, fuelY, 18, 4, colTrackBg, colNicheBorder);
        int fuel = handler.getFuel();
        if (fuel > 0) {
            int fuelW = MathHelper.clamp(Math.round((fuel / 20.0f) * 16.0f), 1, 16);
            context.fill(fuelX + 1, fuelY + 1, fuelX + 1 + fuelW, fuelY + 3, colIndicatorFill);
        }

        // Вертикальный индикатор варки (x+98, y+16, 6x28)
        int brewX = x + 98;
        int brewY = y + 16;
        RenderUtils.drawFlatCard(context, brewX, brewY, 6, 28, colTrackBg, colNicheBorder);
        int brewTime = handler.getBrewTime();
        if (brewTime > 0) {
            float prog = MathHelper.clamp(1.0f - brewTime / 400.0f, 0.0f, 1.0f);
            int brewH = MathHelper.clamp(Math.round(prog * 26.0f), 1, 26);
            context.fill(brewX + 1, brewY + 1, brewX + 5, brewY + 1 + brewH, colIndicatorFill);
        }
    }

    public static void drawForgingBackground(DrawContext context, HandledScreen<?> screen, int x, int y, int w, int h, float alpha) {
        drawWindowAndSlots(context, screen, x, y, w, h, alpha);
    }

    public static void drawAnvilNameFieldBox(DrawContext context, int x, int y, boolean enabled, float alpha) {
        if (context == null) return;
        resolvePalette(alpha);
        int boxX = x + 59;
        int boxY = y + 20;
        int border = enabled ? colHighlightBorder : colNicheBorder;
        RenderUtils.drawFlatCard(context, boxX, boxY, 110, 16, colNicheBg, border);
    }

    public static void drawForgingArrow(DrawContext context, int x, int y, boolean invalid, boolean isSmithing, float alpha) {
        if (context == null) return;
        resolvePalette(alpha);
        int ax = isSmithing ? (x + 71) : (x + 99);
        int ay = isSmithing ? (y + 49) : (y + 47);
        drawArrow(context, ax, ay, 20, invalid ? 0.0f : 1.0f);
        if (invalid) {
            int cx = ax + 7;
            int cy = ay - 2;
            for (int d = 0; d < 7; d++) {
                context.fill(cx + d, cy + d, cx + d + 2, cy + d + 1, 0xFFEF4444);
                context.fill(cx + 6 - d, cy + d, cx + 8 - d, cy + d + 1, 0xFFEF4444);
            }
        }
    }

    public static void drawCreativeBackground(
            DrawContext context, HandledScreen<?> screen, int x, int y, int w, int h,
            boolean isInventoryTab, boolean searchVisible, boolean searchFocused,
            int selectedTabRelX, boolean selectedTabIsTop,
            int deleteSlotRelX, int deleteSlotRelY, boolean deleteSlotEmpty,
            float alpha
    ) {
        if (context == null || screen == null) return;
        resolvePalette(alpha);

        int seamType = selectedTabRelX >= 0 ? (selectedTabIsTop ? SEAM_TOP : SEAM_BOTTOM) : SEAM_NONE;
        int seamStart = x + selectedTabRelX;
        int seamEnd = seamStart + 26;
        drawLayeredWindow(context, x, y, w, h, seamType, seamStart, seamEnd);

        if (isInventoryTab) {
            drawFramedNicheWithCorners(context, x + 72, y + 5, 34, 45);
        } else if (searchVisible) {
            int searchBorder = searchFocused ? colSearchFocusedBorder : colNicheBorder;
            RenderUtils.drawFlatCard(context, x + 80, y + 4, 88, 13, colNicheBg, searchBorder);
        }

        drawHandlerSlots(context, screen.getScreenHandler(), x, y, w, h);

        if (isInventoryTab && deleteSlotRelX >= 0 && deleteSlotRelY >= 0) {
            drawCreativeDeleteSlotAccent(context, x + deleteSlotRelX, y + deleteSlotRelY, deleteSlotEmpty);
        }
    }

    public static void drawCreativeScrollbar(DrawContext context, int trackX, int trackY, float alpha) {
        if (context == null) return;
        resolvePalette(alpha);
        // Узкий 6px трек по центру 12px зоны (trackX + 3)
        int rx = trackX + 3;
        context.fill(rx, trackY, rx + 6, trackY + 112, colNicheBg);
        context.fill(rx, trackY, rx + 6, trackY + 1, colSlotInnerShadow);
    }

    public static void drawCreativeScrollThumb(DrawContext context, int thumbX, int thumbY, boolean enabled, float alpha) {
        if (context == null) return;
        resolvePalette(alpha);
        int col = enabled ? colScrollThumb : colScrollThumbInactive;
        context.fill(thumbX + 3, thumbY, thumbX + 9, thumbY + 15, col);
    }

    public static void drawCreativeTab(
            DrawContext context, int tabX, int tabY, int winY, int winHeight,
            boolean selected, boolean isTopRow, boolean hovered,
            ItemGroup tab, float alpha
    ) {
        if (context == null || tab == null) return;
        resolvePalette(alpha);

        if (selected) {
            if (isTopRow) {
                int top = tabY + 2;
                int bottom = winY + 2; // заходит на 2px за край окна, убирая перегородку и верхний блик
                context.fill(tabX + 1, top, tabX + 25, bottom, colWindowBg);
                context.fill(tabX, top, tabX + 1, winY + 1, colWindowBorder);
                context.fill(tabX + 25, top, tabX + 26, winY + 1, colWindowBorder);
                // Чёткая 2px внешняя полоса-индикатор
                context.fill(tabX, tabY, tabX + 26, tabY + 2, colActiveTabStrip);
            } else {
                int winBottom = winY + winHeight;
                int top = winBottom - 1;
                int bottom = tabY + 30;
                context.fill(tabX + 1, top, tabX + 25, bottom, colWindowBg);
                context.fill(tabX, winBottom, tabX + 1, bottom, colWindowBorder);
                context.fill(tabX + 25, winBottom, tabX + 26, bottom, colWindowBorder);
                // Чёткая 2px внешняя полоса-индикатор снизу
                context.fill(tabX, tabY + 30, tabX + 26, tabY + 32, colActiveTabStrip);
            }
        } else {
            int bg = hovered ? colTabHoverBg : colTabInactiveBg;
            int border = hovered ? colWindowBorder : colTabInactiveBorder;
            if (isTopRow) {
                // Отступ 1px от верхнего края окна и боковые отступы 1px — вкладка утоплена сзади
                int top = tabY + 3;
                int height = Math.max(20, (winY - 1) - top);
                RenderUtils.drawFlatCard(context, tabX + 1, top, 24, height, bg, border);
            } else {
                int top = winY + winHeight + 1;
                int height = Math.max(20, (tabY + 29) - top);
                RenderUtils.drawFlatCard(context, tabX + 1, top, 24, height, bg, border);
            }
        }

        int iconX = tabX + 5;
        int iconY = selected
                ? (isTopRow ? tabY + 8 : tabY + 7)
                : (isTopRow ? tabY + 7 : winY + winHeight + 5);
        context.drawItem(tab.getIcon(), iconX, iconY);
    }

    public static void drawSlotHighlightBack(DrawContext context, Slot focusedSlot, float alpha) {
        if (context == null || focusedSlot == null || !focusedSlot.canBeHighlighted()) return;
        resolvePalette(alpha);
        context.fill(focusedSlot.x, focusedSlot.y, focusedSlot.x + 16, focusedSlot.y + 16, colHighlightFill);
    }

    public static void drawSlotHighlightFront(DrawContext context, Slot focusedSlot, float alpha) {
        if (context == null || focusedSlot == null || !focusedSlot.canBeHighlighted()) return;
        resolvePalette(alpha);
        RenderUtils.drawBorder(context, focusedSlot.x - 1, focusedSlot.y - 1, 18, 18, colHighlightBorder);
    }

    public static void drawForegroundText(DrawContext context, TextRenderer tr, Text text, int x, int y, int originalColor, float alpha) {
        if (context == null || tr == null || text == null) return;
        resolvePalette(alpha);
        boolean isDefaultGray = (originalColor == VANILLA_DEFAULT_GRAY || originalColor == VANILLA_DEFAULT_GRAY_RGB);
        int color = isDefaultGray ? colTitleText : originalColor;
        ArkionFont.draw(context, tr, text, x, y, color, drawShadow);
    }

    public static void drawTooltipBackground(DrawContext context, int x, int y, int width, int height) {
        if (context == null) return;
        resolvePalette(1.0f);
        int bx = x - 4;
        int by = y - 4;
        int bw = width + 8;
        int bh = height + 8;

        drawOuterShadow(context, bx, by, bw, bh, 3, SEAM_NONE, 0, 0);
        RenderUtils.drawFlatCard(context, bx, by, bw, bh, colTooltipBg, colTooltipBorder);

        if (tooltipHasDivider && tooltipFirstLineHeight > 0 && height > tooltipFirstLineHeight + 2) {
            int lineY = y + tooltipFirstLineHeight;
            context.fill(x - 1, lineY, x + width + 1, lineY + 1, colTooltipDivider);
        }
        tooltipHasDivider = false;
        tooltipFirstLineHeight = 0;
    }

    private static void drawLayeredWindow(
            DrawContext context, int x, int y, int w, int h,
            int seamType, int seamStart, int seamEnd
    ) {
        drawOuterShadow(context, x, y, w, h, 4, seamType, seamStart, seamEnd);
        context.fill(x, y, x + w, y + h, colWindowBg);

        // Внешняя 1px рамка с разрывом на стыке активной вкладки
        if (seamType == SEAM_TOP && seamEnd > seamStart + 2) {
            int sL = Math.max(x, seamStart + 1);
            int sR = Math.min(x + w, seamEnd - 1);
            if (sL > x) context.fill(x, y, sL, y + 1, colWindowBorder);
            if (sR < x + w) context.fill(sR, y, x + w, y + 1, colWindowBorder);
        } else {
            context.fill(x, y, x + w, y + 1, colWindowBorder);
        }

        if (seamType == SEAM_BOTTOM && seamEnd > seamStart + 2) {
            int sL = Math.max(x, seamStart + 1);
            int sR = Math.min(x + w, seamEnd - 1);
            if (sL > x) context.fill(x, y + h - 1, sL, y + h, colWindowBorder);
            if (sR < x + w) context.fill(sR, y + h - 1, x + w, y + h, colWindowBorder);
        } else {
            context.fill(x, y + h - 1, x + w, y + h, colWindowBorder);
        }

        context.fill(x, y + 1, x + 1, y + h - 1, colWindowBorder);
        context.fill(x + w - 1, y + 1, x + w, y + h - 1, colWindowBorder);

        // Тонкий 1px внутренний блик по верхнему краю
        if (seamType == SEAM_TOP && seamEnd > seamStart) {
            int sL = Math.max(x + 1, seamStart);
            int sR = Math.min(x + w - 1, seamEnd);
            if (sL > x + 1) context.fill(x + 1, y + 1, sL, y + 2, colWindowInnerHighlight);
            if (sR < x + w - 1) context.fill(sR, y + 1, x + w - 1, y + 2, colWindowInnerHighlight);
        } else {
            context.fill(x + 1, y + 1, x + w - 1, y + 2, colWindowInnerHighlight);
        }
    }

    private static void drawOuterShadow(
            DrawContext context, int x, int y, int w, int h, int layers,
            int seamType, int seamStart, int seamEnd
    ) {
        for (int d = 1; d <= layers; d++) {
            int col = switch (d) {
                case 1 -> colShadow1;
                case 2 -> colShadow2;
                case 3 -> colShadow3;
                default -> colShadow4;
            };
            if ((col >>> 24) == 0) continue;

            int left = x - d;
            int right = x + w + d;
            int top = y - d;
            int bottom = y + h + d;

            if (seamType == SEAM_TOP && seamEnd > seamStart) {
                int sL = Math.max(left, seamStart);
                int sR = Math.min(right, seamEnd);
                if (sL > left) context.fill(left, top, sL, top + 1, col);
                if (sR < right) context.fill(sR, top, right, top + 1, col);
            } else {
                context.fill(left, top, right, top + 1, col);
            }

            if (seamType == SEAM_BOTTOM && seamEnd > seamStart) {
                int sL = Math.max(left, seamStart);
                int sR = Math.min(right, seamEnd);
                if (sL > left) context.fill(left, bottom - 1, sL, bottom, col);
                if (sR < right) context.fill(sR, bottom - 1, right, bottom, col);
            } else {
                context.fill(left, bottom - 1, right, bottom, col);
            }

            context.fill(left, top + 1, left + 1, bottom - 1, col);
            context.fill(right - 1, top + 1, right, bottom - 1, col);
        }
    }

    private static void drawFramedNicheWithCorners(DrawContext context, int nx, int ny, int nw, int nh) {
        RenderUtils.drawFlatCard(context, nx, ny, nw, nh, colNicheBg, colNicheBorder);
        // Минималистичные 3px уголки по четырём углам
        int rx = nx + nw;
        int by = ny + nh;
        // Верх-лево
        context.fill(nx, ny, nx + 3, ny + 1, colCornerAccent);
        context.fill(nx, ny, nx + 1, ny + 3, colCornerAccent);
        // Верх-право
        context.fill(rx - 3, ny, rx, ny + 1, colCornerAccent);
        context.fill(rx - 1, ny, rx, ny + 3, colCornerAccent);
        // Низ-лево
        context.fill(nx, by - 1, nx + 3, by, colCornerAccent);
        context.fill(nx, by - 3, nx + 1, by, colCornerAccent);
        // Низ-право
        context.fill(rx - 3, by - 1, rx, by, colCornerAccent);
        context.fill(rx - 1, by - 3, rx, by, colCornerAccent);
    }

    private static void drawCreativeDeleteSlotAccent(DrawContext context, int sx, int sy, boolean isEmpty) {
        RenderUtils.drawBorder(context, sx - 1, sy - 1, 18, 18, colDeleteBorder);
        if (isEmpty) {
            int cx = sx + 4;
            int cy = sy + 4;
            for (int d = 0; d < 8; d++) {
                context.fill(cx + d, cy + d, cx + d + 1, cy + d + 1, colDeleteCross);
                context.fill(cx + 7 - d, cy + d, cx + 8 - d, cy + d + 1, colDeleteCross);
            }
        }
    }

    private static void drawHandlerSlots(DrawContext context, ScreenHandler handler, int x, int y, int w, int h) {
        if (handler == null) return;
        List<Slot> slots = handler.slots;
        for (int i = 0, len = slots.size(); i < len; i++) {
            Slot slot = slots.get(i);
            if (slot == null || !slot.isEnabled()) continue;
            if (slot.x < 0 || slot.y < 0 || slot.x + 16 > w || slot.y + 16 > h) continue;
            int sx = x + slot.x;
            int sy = y + slot.y;
            context.fill(sx, sy, sx + 16, sy + 16, colSlotBg);
            context.fill(sx, sy, sx + 16, sy + 1, colSlotInnerShadow);
        }
        drawHotbarSeparatorIfPresent(context, slots, x, y, w, h);
    }

    /**
     * Находит зазор 4 px между сеткой рюкзака (3x9) и хотбаром без выделения памяти.
     */
    private static void drawHotbarSeparatorIfPresent(DrawContext context, List<Slot> slots, int x, int y, int w, int h) {
        int len = slots.size();
        for (int i = 0; i < len; i++) {
            Slot hotFirst = slots.get(i);
            if (hotFirst == null || !hotFirst.isEnabled()) continue;
            int gx = hotFirst.x;
            int hotY = hotFirst.y;
            if (gx < 0 || hotY < 22 || gx + 160 > w || hotY + 16 > h) continue;

            // Проверяем, является ли hotFirst левым слотом горизонтальной линии из 9 слотов с шагом 18px
            int hotMask = 0;
            int backMask = 0;
            int backY = hotY - 22;
            for (int j = 0; j < len; j++) {
                Slot s = slots.get(j);
                if (s == null || !s.isEnabled()) continue;
                int sy = s.y;
                if (sy != hotY && sy != backY) continue;
                int relX = s.x - gx;
                if (relX < 0 || relX > 144 || (relX % 18) != 0) continue;
                int bit = 1 << (relX / 18);
                if (sy == hotY) hotMask |= bit;
                else backMask |= bit;
            }

            if (hotMask == 0x1FF && backMask == 0x1FF) {
                int lineY = y + backY + 19;
                context.fill(x + gx, lineY, x + gx + 160, lineY + 1, colDivider);
                return;
            }
        }
    }

    private static void drawSlimCraftingArrow(DrawContext context, int x, int centerY, int width) {
        int stemEnd = x + width - 1;
        context.fill(x, centerY, stemEnd, centerY + 1, colSlimArrow);
        context.fill(stemEnd - 1, centerY - 1, stemEnd, centerY + 2, colSlimArrow);
        context.fill(stemEnd - 2, centerY - 2, stemEnd - 1, centerY - 1, colSlimArrow);
        context.fill(stemEnd - 2, centerY + 2, stemEnd - 1, centerY + 3, colSlimArrow);
        context.fill(stemEnd, centerY, stemEnd + 1, centerY + 1, colSlimArrow);
    }

    private static void drawArrow(DrawContext context, int x, int y, int width, float progress) {
        int barH = 4;
        int arrowTipW = 4;
        int stemW = Math.max(4, width - arrowTipW);
        int stemY = y + 2;

        context.fill(x, stemY, x + stemW, stemY + barH, colTrackBg);
        context.fill(x + stemW, y, x + stemW + 2, y + 8, colTrackBg);
        context.fill(x + stemW + 2, y + 2, x + stemW + 4, y + 6, colTrackBg);

        if (progress > 0.001f) {
            int fillTotal = Math.round(MathHelper.clamp(progress, 0.0f, 1.0f) * width);
            int fillStem = Math.min(stemW, fillTotal);
            if (fillStem > 0) {
                context.fill(x, stemY, x + fillStem, stemY + barH, colIndicatorFill);
            }
            if (fillTotal > stemW) {
                context.fill(x + stemW, y, x + stemW + 2, y + 8, colIndicatorFill);
            }
            if (fillTotal > stemW + 2) {
                context.fill(x + stemW + 2, y + 2, x + stemW + 4, y + 6, colIndicatorFill);
            }
        }
    }

    private static void resolvePalette(float openAlpha) {
        VisualConfig cfg = VisualConfig.getCurrentOrNull();
        CustomInventoryModule mod = ModuleManager.CUSTOM_INVENTORY;
        int preset = cfg != null ? cfg.themePreset : 0;
        float userOpacity = mod != null ? MathHelper.clamp(mod.getOpacity().getFloatValue(), 0.15f, 1.0f) : 0.85f;
        float a = MathHelper.clamp(openAlpha, 0.05f, 1.0f);

        if (preset == 2) { // Inverted (светлый корпус #F4F4F5, утопленные слоты #E4E4E7, чёрная полоска вкладки)
            int bgA = MathHelper.clamp(Math.round(Math.max(0.80f, userOpacity) * a * 255.0f), 20, 255);
            colWindowBg = (bgA << 24) | 0xF4F4F5;
            colWindowBorder = RenderUtils.multiplyAlpha(0xFFB4B4BE, a);
            colWindowInnerHighlight = RenderUtils.multiplyAlpha(0x70FFFFFF, a);
            colShadow1 = RenderUtils.multiplyAlpha(0x36000000, a);
            colShadow2 = RenderUtils.multiplyAlpha(0x24000000, a);
            colShadow3 = RenderUtils.multiplyAlpha(0x14000000, a);
            colShadow4 = RenderUtils.multiplyAlpha(0x0A000000, a);
            colSlotBg = RenderUtils.multiplyAlpha(0xFFE4E4E7, a);
            colSlotInnerShadow = RenderUtils.multiplyAlpha(0x1C000000, a);
            colNicheBg = RenderUtils.multiplyAlpha(0xFFE4E4E7, a);
            colNicheBorder = RenderUtils.multiplyAlpha(0xFFC4C4CE, a);
            colCornerAccent = RenderUtils.multiplyAlpha(0xB009090B, a);
            colDivider = RenderUtils.multiplyAlpha(0xFFD0D0DA, a);
            colHighlightFill = RenderUtils.multiplyAlpha(0x1C09090B, a);
            colHighlightBorder = RenderUtils.multiplyAlpha(EclipseColors.BG_WINDOW, a);
            colTitleText = RenderUtils.multiplyAlpha(EclipseColors.TEXT_ON_ACCENT, a);
            colTrackBg = RenderUtils.multiplyAlpha(0xFFD4D4DC, a);
            colIndicatorFill = RenderUtils.multiplyAlpha(EclipseColors.BG_WINDOW, a);
            colSlimArrow = RenderUtils.multiplyAlpha(0xFF27272A, a);
            colTabInactiveBg = RenderUtils.multiplyAlpha(0xFFE4E4E7, a);
            colTabHoverBg = RenderUtils.multiplyAlpha(0xFFECECF0, a);
            colTabInactiveBorder = RenderUtils.multiplyAlpha(0xFFC4C4CE, a);
            colActiveTabStrip = RenderUtils.multiplyAlpha(EclipseColors.BG_WINDOW, a);
            colSearchFocusedBorder = RenderUtils.multiplyAlpha(EclipseColors.BG_WINDOW, a);
            colScrollThumb = RenderUtils.multiplyAlpha(EclipseColors.BG_WINDOW, a);
            colScrollThumbInactive = RenderUtils.multiplyAlpha(0xFFB4B4BE, a);
            colDeleteBorder = RenderUtils.multiplyAlpha(0xFF71717A, a);
            colDeleteCross = RenderUtils.multiplyAlpha(0x8852525B, a);
            colTooltipBg = 0xFA141418;
            colTooltipBorder = 0xFF3F3F46;
            colTooltipDivider = 0xFF2C2C34;
            drawShadow = false;
        } else if (preset == 1) { // Ghost (многослойный прозрачный графит)
            int bgA = MathHelper.clamp(Math.round(userOpacity * 0.74f * a * 255.0f), 16, 235);
            colWindowBg = (bgA << 24) | 0x15151A;
            colWindowBorder = RenderUtils.multiplyAlpha(0xCC383844, a);
            colWindowInnerHighlight = RenderUtils.multiplyAlpha(0x16FFFFFF, a);
            colShadow1 = RenderUtils.multiplyAlpha(0x3A000000, a);
            colShadow2 = RenderUtils.multiplyAlpha(0x28000000, a);
            colShadow3 = RenderUtils.multiplyAlpha(0x16000000, a);
            colShadow4 = RenderUtils.multiplyAlpha(0x0A000000, a);
            colSlotBg = RenderUtils.multiplyAlpha(0xCC09090C, a);
            colSlotInnerShadow = RenderUtils.multiplyAlpha(0x45000000, a);
            colNicheBg = RenderUtils.multiplyAlpha(0xCC09090C, a);
            colNicheBorder = RenderUtils.multiplyAlpha(0xBB2C2C36, a);
            colCornerAccent = RenderUtils.multiplyAlpha(0xB8E4E4E7, a);
            colDivider = RenderUtils.multiplyAlpha(0xC02C2C36, a);
            colHighlightFill = RenderUtils.multiplyAlpha(0x1FFFFFFF, a);
            colHighlightBorder = RenderUtils.multiplyAlpha(EclipseColors.ACCENT_WHITE, a);
            colTitleText = RenderUtils.multiplyAlpha(EclipseColors.TEXT_PRIMARY, a);
            colTrackBg = RenderUtils.multiplyAlpha(0xA01C1C22, a);
            colIndicatorFill = RenderUtils.multiplyAlpha(EclipseColors.BORDER_ACTIVE, a);
            colSlimArrow = RenderUtils.multiplyAlpha(EclipseColors.BORDER_ACTIVE, a);
            colTabInactiveBg = RenderUtils.multiplyAlpha(0xBA0D0D11, a);
            colTabHoverBg = RenderUtils.multiplyAlpha(0xCE18181E, a);
            colTabInactiveBorder = RenderUtils.multiplyAlpha(0xAA282832, a);
            colActiveTabStrip = RenderUtils.multiplyAlpha(EclipseColors.ACCENT_WHITE, a);
            colSearchFocusedBorder = RenderUtils.multiplyAlpha(EclipseColors.BORDER_ACTIVE, a);
            colScrollThumb = RenderUtils.multiplyAlpha(EclipseColors.BORDER_ACTIVE, a);
            colScrollThumbInactive = RenderUtils.multiplyAlpha(0x902C2C36, a);
            colDeleteBorder = RenderUtils.multiplyAlpha(0xBB71717A, a);
            colDeleteCross = RenderUtils.multiplyAlpha(0x77A1A1AA, a);
            colTooltipBg = 0xF0111115;
            colTooltipBorder = 0xFF34343E;
            colTooltipDivider = 0xFF282832;
            drawShadow = false;
        } else { // Obsidian (средний корпус #15151A, утопленные слоты #0B0B0E, рамки #2F2F38 / #26262E)
            int bgA = MathHelper.clamp(Math.round(userOpacity * a * 255.0f), 20, 255);
            colWindowBg = (bgA << 24) | 0x15151A;
            colWindowBorder = RenderUtils.multiplyAlpha(0xFF2F2F38, a);
            colWindowInnerHighlight = RenderUtils.multiplyAlpha(0x18FFFFFF, a);
            colShadow1 = RenderUtils.multiplyAlpha(0x42000000, a);
            colShadow2 = RenderUtils.multiplyAlpha(0x2C000000, a);
            colShadow3 = RenderUtils.multiplyAlpha(0x18000000, a);
            colShadow4 = RenderUtils.multiplyAlpha(0x0B000000, a);
            colSlotBg = RenderUtils.multiplyAlpha(0xF20B0B0E, a);
            colSlotInnerShadow = RenderUtils.multiplyAlpha(0x45000000, a);
            colNicheBg = RenderUtils.multiplyAlpha(0xF50B0B0E, a);
            colNicheBorder = RenderUtils.multiplyAlpha(0xFF26262E, a);
            colCornerAccent = RenderUtils.multiplyAlpha(0xB8E4E4E7, a);
            colDivider = RenderUtils.multiplyAlpha(0xFF26262E, a);
            colHighlightFill = RenderUtils.multiplyAlpha(0x1FFFFFFF, a);
            colHighlightBorder = RenderUtils.multiplyAlpha(EclipseColors.ACCENT_WHITE, a);
            colTitleText = RenderUtils.multiplyAlpha(EclipseColors.TEXT_PRIMARY, a);
            colTrackBg = RenderUtils.multiplyAlpha(0xFF1F1F26, a);
            colIndicatorFill = RenderUtils.multiplyAlpha(EclipseColors.ACCENT_WHITE, a);
            colSlimArrow = RenderUtils.multiplyAlpha(EclipseColors.BORDER_ACTIVE, a);
            colTabInactiveBg = RenderUtils.multiplyAlpha(0xEB0E0E12, a);
            colTabHoverBg = RenderUtils.multiplyAlpha(0xF21B1B22, a);
            colTabInactiveBorder = RenderUtils.multiplyAlpha(0xFF23232A, a);
            colActiveTabStrip = RenderUtils.multiplyAlpha(EclipseColors.ACCENT_WHITE, a);
            colSearchFocusedBorder = RenderUtils.multiplyAlpha(EclipseColors.BORDER_ACTIVE, a);
            colScrollThumb = RenderUtils.multiplyAlpha(EclipseColors.BORDER_ACTIVE, a);
            colScrollThumbInactive = RenderUtils.multiplyAlpha(0xFF2E2E38, a);
            colDeleteBorder = RenderUtils.multiplyAlpha(0xFF71717A, a);
            colDeleteCross = RenderUtils.multiplyAlpha(0x6EA1A1AA, a);
            colTooltipBg = 0xFA111115;
            colTooltipBorder = 0xFF34343E;
            colTooltipDivider = 0xFF282832;
            drawShadow = false;
        }
    }
}
