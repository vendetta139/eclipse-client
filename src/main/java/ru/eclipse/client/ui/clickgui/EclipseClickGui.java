package ru.eclipse.client.ui.clickgui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;
import ru.eclipse.client.module.Category;
import ru.eclipse.client.module.Module;
import ru.eclipse.client.module.ModuleManager;
import ru.eclipse.client.module.impl.CustomHotbarModule;
import ru.eclipse.client.module.impl.HitMarkerModule;
import ru.eclipse.client.module.impl.TimeChangerModule;
import ru.eclipse.client.module.setting.*;
import ru.example.donorprefix.ClientPrefixConfig;
import ru.example.donorprefix.PrefixMenuScreen;
import ru.example.donorprefix.gui.AnimationUtil;
import ru.example.donorprefix.gui.ArkionCharacterRenderer;
import ru.example.donorprefix.gui.ArkionFont;
import ru.example.donorprefix.gui.ClickGuiUiHelper;
import ru.example.donorprefix.gui.EclipseColors;
import ru.example.donorprefix.gui.EclipseTheme;
import ru.example.donorprefix.gui.HudEditorScreen;
import ru.example.donorprefix.gui.RenderUtils;
import ru.example.donorprefix.gui.UpdateNoticeOverlay;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * EclipseClickGui — компактный интерфейс управления модулями ECLIPSE CLIENT 1.21.11.
 * Формат: один модуль = одна складная карточка (аккордеон) с 2-колоночной сеткой поднастроек.
 */
public class EclipseClickGui extends Screen {

    private static final String HEADER_TITLE = "ARKION";
    private static final String HEADER_TITLE_SUFFIX = "";
    private static final String HEADER_SUB_PREFIX = "| 1.21.11 ";
    private static final String HEADER_SUB_AUTHOR = "by alone.vendetta";
    private static final Text HUD_BTN_TEXT = Text.literal("HUD РЕДАКТОР");
    private static final Text PFX_BTN_TEXT = Text.literal("ПРЕФИКСЫ");

    private static final int HEADER_BAR_H = 38;
    private static final int HEADER_H = 36;
    private static final int CARD_GAP = 6;
    private static final int INNER_PAD_X = 12;
    private static final int INNER_PAD_TOP = 8;
    private static final int INNER_PAD_BOTTOM = 8;
    private static final int COL_GAP = 12;
    private static final int CELL_H = 26;
    private static final int ROW_GAP = 2;
    private static final int MODE_ROW_H = 22;
    private static final int[] COLOR_PALETTE = {0xFFF4F4F5, 0xFFD4D4D8, 0xFFA1A1AA, 0xFF71717A, 0xFF24242A, 0xFF09090B};

    private int guiX = 100;
    private int guiY = 60;
    private int guiW = 760;
    private int guiH = 440;
    private int sidebarW = 136;
    private final ClickGuiUiHelper.Palette glassPalette = new ClickGuiUiHelper.Palette();

    private boolean draggingWindow = false;
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;

    private Category selectedCategory = Category.COMBAT_PVP;
    private Module listeningKeybindModule = null;
    private int scrollOffset = 0;
    private int maxScroll = 0;

    private NumberSetting draggingSlider = null;
    private int draggingSliderX = 0;
    private int draggingSliderW = 100;
    private boolean sliderDirty = false;

    private float openProgress = 0.0f;
    private float smoothScroll = 0.0f;
    private float animatedCategoryOffset = -1.0f;
    private float hudBtnHoverAnim = 0.0f;
    private float pfxBtnHoverAnim = 0.0f;
    private float tabFadeAnim = 1.0f;
    private long lastRenderTime = 0L;

    // По умолчанию все модули свёрнуты
    private final Map<Module, Boolean> expandedModules = new HashMap<>();
    private final Map<Module, Float> moduleToggleAnims = new HashMap<>();
    private final Map<Module, Float> moduleExpandAnims = new HashMap<>();
    private final Map<Module, Float> moduleHoverAnims = new HashMap<>();
    private final Map<Category, Float> categoryHoverAnims = new HashMap<>();
    private final Map<Setting<?>, Float> settingAnims = new HashMap<>();
    private final Map<Setting<?>, Float> settingHoverAnims = new HashMap<>();
    private final UpdateNoticeOverlay updateOverlay = new UpdateNoticeOverlay();

    public EclipseClickGui() {
        super(Text.literal("ARKION — ClickGUI"));
    }

    @Override
    protected void init() {
        this.openProgress = 0.0f;
        this.tabFadeAnim = 1.0f;
        this.smoothScroll = this.scrollOffset;
        this.lastRenderTime = System.currentTimeMillis();

        this.guiW = Math.min(760, this.width - 28);
        this.guiH = Math.min(440, this.height - 28);
        this.sidebarW = this.guiW >= 640 ? 136 : 122;
        this.guiX = (this.width - this.guiW) / 2;
        this.guiY = (this.height - this.guiH) / 2;
    }

    private ClickGuiUiHelper.Palette resolveGlassPalette() {
        ClickGuiUiHelper.Palette base = ClickGuiUiHelper.resolvePalette();
        glassPalette.darkTheme = base.darkTheme;
        glassPalette.windowBg = base.darkTheme ? 0xE60E1014 : 0xEEF0F3F7;
        glassPalette.headerBarBg = base.darkTheme ? 0xA813161C : 0xCCE5EAF0;
        glassPalette.sidebarBg = base.darkTheme ? 0x900E1014 : 0xB8E8EDF3;
        glassPalette.cardHeaderBg = base.darkTheme ? 0x8E15181E : 0xB8DEE4EC;
        glassPalette.cardHeaderHoverBg = base.darkTheme ? 0xB81E232C : 0xD4D4DCE6;
        glassPalette.cardBodyBg = base.darkTheme ? 0xB40B0D11 : 0xD0D0D8E2;
        glassPalette.border = base.darkTheme ? 0xB02A303C : 0xCCB2BCC9;
        glassPalette.borderActive = base.borderActive;
        glassPalette.innerDivider = base.darkTheme ? 0x9C232934 : 0xCCBCC6D3;
        glassPalette.textPrimary = base.textPrimary;
        glassPalette.textSecondary = base.darkTheme ? 0xFFAAB4C4 : base.textSecondary;
        glassPalette.textMuted = base.darkTheme ? 0xFF747F90 : base.textMuted;
        glassPalette.accentBg = base.accentBg;
        glassPalette.textOnAccent = base.textOnAccent;
        glassPalette.trackBg = base.darkTheme ? 0xB0212630 : base.trackBg;
        glassPalette.segBg = base.darkTheme ? 0xA813171E : base.segBg;
        return glassPalette;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        float deltaSec = lastRenderTime > 0 ? Math.min(0.1f, (now - lastRenderTime) / 1000.0f) : 0.016f;
        lastRenderTime = now;

        openProgress = AnimationUtil.deltaLerp(openProgress, 1.0f, 16.0f, deltaSec);
        float alpha = AnimationUtil.easeOutCubic(openProgress);

        int bgDarkness = (int) (alpha * 150.0f);
        context.fill(0, 0, this.width, this.height, (bgDarkness << 24) | 0x050508);

        handleMouseDragging(mouseX, mouseY);

        org.joml.Matrix3x2fStack matrices = context.getMatrices();
        boolean pushed = false;
        if (matrices != null && alpha < 0.999f) {
            float scale = 0.96f + 0.04f * alpha;
            float slideY = (1.0f - alpha) * 10.0f;
            float cx = guiX + guiW * 0.5f;
            float cy = guiY + guiH * 0.5f;
            matrices.pushMatrix();
            matrices.translate(cx, cy + slideY);
            matrices.scale(scale, scale);
            matrices.translate(-cx, -cy);
            pushed = true;
        }
        try {
            renderGuiWindow(context, mouseX, mouseY, alpha, deltaSec);
            super.render(context, mouseX, mouseY, delta);
        } finally {
            if (pushed) {
                matrices.popMatrix();
            }
        }
        updateOverlay.renderModal(context, this.textRenderer, this.width, this.height, mouseX, mouseY);
    }

    private void handleMouseDragging(int mouseX, int mouseY) {
        if (updateOverlay.isModalOpen()) {
            draggingWindow = false;
            draggingSlider = null;
            return;
        }
        if (this.client == null || this.client.getWindow() == null) return;
        long handle = this.client.getWindow().getHandle();
        boolean mouseDown = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        if (!mouseDown) {
            draggingWindow = false;
            draggingSlider = null;
            if (sliderDirty) {
                sliderDirty = false;
                ModuleManager.getInstance().saveConfig();
            }
            return;
        }

        if (draggingWindow) {
            guiX = Math.max(10, Math.min(this.width - guiW - 10, mouseX - dragOffsetX));
            guiY = Math.max(10, Math.min(this.height - guiH - 10, mouseY - dragOffsetY));
        } else if (draggingSlider != null && draggingSliderW > 0) {
            applySliderMouse(draggingSlider, mouseX, draggingSliderX, draggingSliderW);
        }
    }

    private void applySliderMouse(NumberSetting ns, double mouseX, int trackX, int trackW) {
        double pct = MathHelper.clamp((mouseX - trackX) / (double) trackW, 0.0, 1.0);
        double raw = ns.getMin() + pct * (ns.getMax() - ns.getMin());
        double oldVal = ns.getValue();
        ns.setValue(raw);
        if (Math.abs(ns.getValue() - oldVal) > 1e-6) {
            sliderDirty = true;
            ModuleManager.getInstance().syncModulesToConfigs();
        }
    }

    private void renderGuiWindow(DrawContext context, int mouseX, int mouseY, float alpha, float deltaSec) {
        TextRenderer tr = this.textRenderer;
        if (tr == null) return;

        ClickGuiUiHelper.Palette p = resolveGlassPalette();

        // Главный корпус окна и фоновый персонаж внутри всей менюшки
        int headerBarH = HEADER_BAR_H;
        int contentY = guiY + headerBarH;
        int contentBottom = guiY + guiH - 1;
        context.fill(guiX + 1, guiY + 1, guiX + guiW - 1, contentBottom,
                p.darkTheme ? 0xE80E1014 : 0xEEF0F3F7);

        float charH = guiH - 2;
        float charW = charH * ArkionCharacterRenderer.ASPECT;
        float contentCenterX = guiX + sidebarW + (guiW - sidebarW) * 0.5f;
        float charX = contentCenterX - charW * 0.54f;
        float charAlpha = (p.darkTheme ? 0.72f : 0.24f) * alpha;
        context.enableScissor(guiX + 1, guiY + 1, guiX + guiW - 1, contentBottom);
        ArkionCharacterRenderer.render(context, charX, guiY + 1, charW, charH, charAlpha, true, true);
        RenderUtils.drawMenuFrostParticles(context, guiX, guiY, guiW, guiH, alpha);
        context.disableScissor();

        // Лёгкое затемнение поверх фона для читаемости текста и карточек
        if (p.darkTheme) {
            context.fill(guiX + 1, guiY + 1, guiX + guiW - 1, contentBottom, 0x300A0C10);
        }
        RenderUtils.drawBorder(context, guiX, guiY, guiW, guiH, p.border);
        RenderUtils.drawFrostRim(context, guiX, guiY, guiW,
                RenderUtils.multiplyAlpha(p.darkTheme ? 0xD8E8F1FC : 0xDCE8EEF6, alpha));
        RenderUtils.drawCornerTicks(context, guiX, guiY, guiW, guiH, 8,
                RenderUtils.multiplyAlpha(p.borderActive, alpha));

        // Шапка окна (полупрозрачная поверх фона)
        context.fill(guiX + 1, guiY + 1, guiX + guiW - 1, guiY + headerBarH, p.headerBarBg);
        RenderUtils.drawFrostEdgeDust(context, guiX, guiY, guiW, headerBarH, alpha);
        context.fill(guiX + 1, guiY + headerBarH - 1, guiX + guiW - 1, guiY + headerBarH, p.border);

        EclipseTheme.drawEclipseBadge(context, guiX + 12, guiY + 11, 16, alpha);
        ClickGuiUiHelper.drawText(context, tr, HEADER_TITLE, guiX + 34, guiY + 15, p.textPrimary);
        int titleX2 = guiX + 34 + ArkionFont.width(tr, HEADER_TITLE);
        ClickGuiUiHelper.drawText(context, tr, HEADER_TITLE_SUFFIX, titleX2, guiY + 15, p.textSecondary);

        int hudBtnW = 84;
        int hudBtnH = 20;
        int hudBtnX = guiX + guiW - hudBtnW - 10;
        int hudBtnY = guiY + 9;
        boolean hoverHud = mouseX >= hudBtnX && mouseX <= hudBtnX + hudBtnW && mouseY >= hudBtnY && mouseY <= hudBtnY + hudBtnH;
        hudBtnHoverAnim = AnimationUtil.deltaLerp(hudBtnHoverAnim, hoverHud ? 1.0f : 0.0f, 16.0f, deltaSec);
        int hudY = Math.round(hudBtnY - hudBtnHoverAnim);
        RenderUtils.drawFlatCard(context, hudBtnX, hudY, hudBtnW, hudBtnH,
                ClickGuiUiHelper.lerpBetween(p.cardHeaderBg, p.accentBg, hudBtnHoverAnim),
                ClickGuiUiHelper.lerpBetween(p.border, p.borderActive, hudBtnHoverAnim));
        ClickGuiUiHelper.drawCenteredText(context, tr, HUD_BTN_TEXT, hudBtnX + hudBtnW / 2, hudY + 6,
                ClickGuiUiHelper.lerpBetween(p.textPrimary, p.textOnAccent, hudBtnHoverAnim));

        int pfxBtnW = 72;
        int pfxBtnX = hudBtnX - pfxBtnW - 6;
        boolean hoverPfx = mouseX >= pfxBtnX && mouseX <= pfxBtnX + pfxBtnW && mouseY >= hudBtnY && mouseY <= hudBtnY + hudBtnH;
        pfxBtnHoverAnim = AnimationUtil.deltaLerp(pfxBtnHoverAnim, hoverPfx ? 1.0f : 0.0f, 16.0f, deltaSec);
        int pfxY = Math.round(hudBtnY - pfxBtnHoverAnim);
        RenderUtils.drawFlatCard(context, pfxBtnX, pfxY, pfxBtnW, hudBtnH,
                ClickGuiUiHelper.lerpBetween(p.cardHeaderBg, p.accentBg, pfxBtnHoverAnim),
                ClickGuiUiHelper.lerpBetween(p.border, p.borderActive, pfxBtnHoverAnim));
        ClickGuiUiHelper.drawCenteredText(context, tr, PFX_BTN_TEXT, pfxBtnX + pfxBtnW / 2, pfxY + 6,
                ClickGuiUiHelper.lerpBetween(p.textPrimary, p.textOnAccent, pfxBtnHoverAnim));

        int badgeW = updateOverlay.getBadgeWidth(tr);
        int badgeX = pfxBtnX - badgeW - 6;
        int subX = titleX2 + ArkionFont.width(tr, HEADER_TITLE_SUFFIX) + 6;
        if (badgeW == 0 || badgeX >= subX + 125) {
            ClickGuiUiHelper.drawText(context, tr, HEADER_SUB_PREFIX, subX, guiY + 15, p.textSecondary);
            int authorX = subX + ArkionFont.width(tr, HEADER_SUB_PREFIX);
            ClickGuiUiHelper.drawText(context, tr, HEADER_SUB_AUTHOR, authorX, guiY + 15, p.textSecondary);
        }
        if (badgeW > 0) {
            updateOverlay.renderBadge(context, tr, badgeX, hudBtnY, badgeW, hudBtnH, mouseX, mouseY);
        }

        // Сайдбар категорий (полупрозрачный поверх фона, с плавно скользящей подсветкой)
        int sidebarX = guiX;
        context.fill(sidebarX + 1, contentY, sidebarX + sidebarW, contentBottom, p.sidebarBg);
        context.fill(sidebarX + sidebarW - 1, contentY, sidebarX + sidebarW, contentBottom, p.border);

        int catH = 26;
        int catBaseY = contentY + 10;
        int targetCatOffset = selectedCategory.ordinal() * (catH + 4);
        if (animatedCategoryOffset < 0.0f) {
            animatedCategoryOffset = targetCatOffset;
        } else {
            animatedCategoryOffset = AnimationUtil.deltaLerp(animatedCategoryOffset, targetCatOffset, 18.0f, deltaSec);
        }
        int indicatorY = catBaseY + Math.round(animatedCategoryOffset);
        context.fill(sidebarX + 8, indicatorY, sidebarX + sidebarW - 8, indicatorY + catH, p.cardHeaderBg);
        context.fill(sidebarX + 8, indicatorY + 4, sidebarX + 10, indicatorY + catH - 4, p.accentBg);

        int catY = catBaseY;
        for (Category cat : Category.values()) {
            boolean isSelected = cat == selectedCategory;
            boolean hovered = mouseX >= sidebarX + 8 && mouseX <= sidebarX + sidebarW - 8 && mouseY >= catY && mouseY <= catY + catH;
            float hovAnim = categoryHoverAnims.getOrDefault(cat, 0.0f);
            hovAnim = AnimationUtil.deltaLerp(hovAnim, (!isSelected && hovered) ? 1.0f : 0.0f, 16.0f, deltaSec);
            categoryHoverAnims.put(cat, hovAnim);

            if (!isSelected && hovAnim > 0.02f) {
                int hovBg = RenderUtils.multiplyAlpha(p.cardHeaderHoverBg, hovAnim);
                context.fill(sidebarX + 8, catY, sidebarX + sidebarW - 8, catY + catH, hovBg);
            }

            int textColor = isSelected ? p.textPrimary : ClickGuiUiHelper.lerpBetween(p.textSecondary, p.textPrimary, hovAnim);
            String title = cat.getIcon() + "  " + cat.getDisplayName();
            ClickGuiUiHelper.drawText(context, tr, ClickGuiUiHelper.trimToWidth(tr, title, sidebarW - 22), sidebarX + 14, catY + 9, textColor);
            catY += catH + 4;
        }

        // Область карточек модулей
        tabFadeAnim = AnimationUtil.deltaLerp(tabFadeAnim, 1.0f, 16.0f, deltaSec);
        int areaX = sidebarX + sidebarW + 10;
        int areaY = contentY + 10;
        int areaW = guiW - sidebarW - 22;
        int areaBottom = guiY + guiH - 10;
        int viewportH = areaBottom - areaY;

        List<Module> moduleList = ModuleManager.getInstance().getModulesByCategory(selectedCategory);

        // Обновляем анимации и считаем общую высоту с динамическим клампом scrollOffset
        int totalHeight = 0;
        for (Module m : moduleList) {
            boolean exp = Boolean.TRUE.equals(expandedModules.get(m)) && hasVisibleSettings(m);
            float expAnim = moduleExpandAnims.getOrDefault(m, 0.0f);
            expAnim = AnimationUtil.deltaLerp(expAnim, exp ? 1.0f : 0.0f, 16.0f, deltaSec);
            if (Math.abs(expAnim - (exp ? 1.0f : 0.0f)) < 0.005f) expAnim = exp ? 1.0f : 0.0f;
            moduleExpandAnims.put(m, expAnim);

            float togAnim = moduleToggleAnims.getOrDefault(m, m.isEnabled() ? 1.0f : 0.0f);
            togAnim = AnimationUtil.deltaLerp(togAnim, m.isEnabled() ? 1.0f : 0.0f, 16.0f, deltaSec);
            moduleToggleAnims.put(m, togAnim);

            int bodyTargetH = exp || expAnim > 0.01f ? computeBodyHeight(m, areaW) : 0;
            int bodyH = Math.round(bodyTargetH * expAnim);
            totalHeight += HEADER_H + bodyH + CARD_GAP;
        }
        if (totalHeight > 0) totalHeight -= CARD_GAP;
        maxScroll = Math.max(0, totalHeight - viewportH);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
        smoothScroll = AnimationUtil.deltaLerp(smoothScroll, scrollOffset, 20.0f, deltaSec);
        if (Math.abs(smoothScroll - scrollOffset) < 0.4f) smoothScroll = scrollOffset;

        context.enableScissor(areaX - 1, areaY, areaX + areaW + 6, areaBottom);
        int curY = areaY - Math.round(smoothScroll);

        for (Module m : moduleList) {
            float expAnim = moduleExpandAnims.getOrDefault(m, 0.0f);
            float togAnim = moduleToggleAnims.getOrDefault(m, m.isEnabled() ? 1.0f : 0.0f);
            boolean hasSettings = hasVisibleSettings(m);
            boolean isExpanded = Boolean.TRUE.equals(expandedModules.get(m)) && hasSettings;

            int bodyTargetH = (hasSettings && (isExpanded || expAnim > 0.01f)) ? computeBodyHeight(m, areaW) : 0;
            int bodyH = Math.round(bodyTargetH * expAnim);
            int totalCardH = HEADER_H + bodyH;

            if (curY + totalCardH >= areaY && curY <= areaBottom) {
                renderModuleAccordion(context, tr, p, m, areaX, curY, areaW, bodyH, bodyTargetH,
                        hasSettings, isExpanded, expAnim, togAnim, areaY, areaBottom, mouseX, mouseY, deltaSec);
            }

            curY += totalCardH + CARD_GAP;
        }
        context.disableScissor();

        // Тонкий скроллбар справа при переполнении
        if (maxScroll > 0 && totalHeight > 0) {
            int barX = areaX + areaW + 3;
            context.fill(barX, areaY, barX + 3, areaBottom, p.trackBg);
            int thumbH = Math.max(20, Math.round((float) viewportH / (float) totalHeight * viewportH));
            int thumbY = areaY + Math.round((smoothScroll / (float) maxScroll) * (viewportH - thumbH));
            context.fill(barX, thumbY, barX + 3, thumbY + thumbH, p.textSecondary);
        }
    }

    private void renderModuleAccordion(
            DrawContext context, TextRenderer tr, ClickGuiUiHelper.Palette p, Module m,
            int cardX, int cardY, int cardW, int bodyH, int bodyTargetH,
            boolean hasSettings, boolean isExpanded, float expAnim, float togAnim,
            int clipTop, int clipBottom, int mouseX, int mouseY, float deltaSec
    ) {
        int totalH = HEADER_H + bodyH;
        boolean headerHover = mouseY >= clipTop && mouseY <= clipBottom
                && mouseX >= cardX && mouseX <= cardX + cardW
                && mouseY >= cardY && mouseY < cardY + HEADER_H;
        float hoverAnim = moduleHoverAnims.getOrDefault(m, 0.0f);
        hoverAnim = AnimationUtil.deltaLerp(hoverAnim, headerHover ? 1.0f : 0.0f, 16.0f, deltaSec);
        moduleHoverAnims.put(m, hoverAnim);

        int headerBg = ClickGuiUiHelper.lerpBetween(p.cardHeaderBg, p.cardHeaderHoverBg, hoverAnim);
        float borderMix = Math.max(Math.max(togAnim, hoverAnim), expAnim);
        int cardBorder = ClickGuiUiHelper.lerpBetween(p.border, p.borderActive, borderMix);

        // Шапка (верхний слой)
        context.fill(cardX + 1, cardY + 1, cardX + cardW - 1, cardY + HEADER_H, headerBg);

        // Правый блок кнопок: стрелка раскрытия + бинд + главный тумблер
        int toggleX = cardX + cardW - 38;
        int toggleY = cardY + 10;
        int bindW = 36;
        int bindH = 17;
        int bindX = toggleX - bindW - 6;
        int bindY = cardY + 9;
        int leftLimitX = hasSettings ? (bindX - 18) : (bindX - 6);
        int textMaxW = Math.max(40, leftLimitX - (cardX + 10));

        // Название и одна короткая строка описания
        int inactiveCol = ClickGuiUiHelper.lerpBetween(p.textSecondary, p.textPrimary, 0.45f);
        int nameCol = ClickGuiUiHelper.lerpBetween(inactiveCol, p.textPrimary, Math.max(togAnim, hoverAnim * 0.5f));
        ClickGuiUiHelper.drawText(context, tr, ClickGuiUiHelper.trimToWidth(tr, m.getName(), textMaxW),
                cardX + 10, cardY + 7, nameCol);
        ClickGuiUiHelper.drawText(context, tr, ClickGuiUiHelper.trimToWidth(tr, m.getDescription(), textMaxW),
                cardX + 10, cardY + 20, p.textSecondary);

        if (hasSettings) {
            String arrow = isExpanded ? "▾" : "▸";
            int arrowCol = ClickGuiUiHelper.lerpBetween(p.textSecondary, p.textPrimary, Math.max(hoverAnim, expAnim));
            ClickGuiUiHelper.drawText(context, tr, arrow, bindX - 13, cardY + 14, arrowCol);
        }

        // Кнопка бинда
        boolean isListening = (m == listeningKeybindModule);
        String bindName = isListening ? "..." : (m.getKeybind() > 0 ? GLFW.glfwGetKeyName(m.getKeybind(), 0) : "-");
        if (bindName == null || bindName.isEmpty()) bindName = m.getKeybind() > 0 ? "K" + m.getKeybind() : "-";
        RenderUtils.drawFlatCard(context, bindX, bindY, bindW, bindH,
                isListening ? p.accentBg : p.cardBodyBg,
                isListening ? p.borderActive : p.border);
        ClickGuiUiHelper.drawCenteredText(context, tr, bindName, bindX + bindW / 2, bindY + 5,
                isListening ? p.textOnAccent : p.textSecondary);

        // Главный тумблер
        ClickGuiUiHelper.drawMainToggle(context, p, toggleX, toggleY, togAnim);

        // Внутренняя область настроек (слой темнее шапки, отделён 1px линией)
        if (bodyH > 2) {
            int bodyTop = cardY + HEADER_H;
            int bodyBottom = cardY + totalH - 1;
            context.fill(cardX + 1, bodyTop - 1, cardX + cardW - 1, bodyTop, p.innerDivider);
            context.fill(cardX + 1, bodyTop, cardX + cardW - 1, bodyBottom, p.cardBodyBg);

            int scTop = Math.max(clipTop, bodyTop);
            int scBot = Math.min(clipBottom, bodyBottom);
            if (scBot > scTop) {
                context.enableScissor(cardX + 1, scTop, cardX + cardW - 1, scBot);
                renderAccordionSettings(context, tr, p, m, cardX, bodyTop, cardW, mouseX, mouseY, deltaSec);
                context.disableScissor();
            }
        }

        // Общая 1px рамка вокруг всей карточки + угловые риски и тонкий иней
        RenderUtils.drawBorder(context, cardX, cardY, cardW, totalH, cardBorder);
        if (borderMix > 0.25f) {
            RenderUtils.drawCornerTicks(context, cardX, cardY, cardW, totalH, 4,
                    RenderUtils.multiplyAlpha(p.borderActive, borderMix));
        }
        if (togAnim > 0.2f || expAnim > 0.2f) {
            RenderUtils.drawFrostRim(context, cardX, cardY, cardW,
                    RenderUtils.multiplyAlpha(p.darkTheme ? 0xB8E0EBF8 : 0xCCFFFFFF, 0.65f), true);
            RenderUtils.drawFrostEdgeDust(context, cardX, cardY, cardW, HEADER_H, 0.65f);
        }
    }

    private void renderAccordionSettings(
            DrawContext context, TextRenderer tr, ClickGuiUiHelper.Palette p, Module m,
            int cardX, int bodyTop, int cardW, int mouseX, int mouseY, float deltaSec
    ) {
        int innerW = cardW - INNER_PAD_X * 2;
        int colW = (innerW - COL_GAP) / 2;
        int curY = bodyTop + INNER_PAD_TOP;
        int col = 0;
        boolean dimmed = !m.isEnabled();

        List<Setting<?>> settings = m.getSettings();
        for (int i = 0, len = settings.size(); i < len; i++) {
            Setting<?> s = settings.get(i);
            if (!isSettingVisible(m, s)) continue;

            if (s instanceof ModeSetting ms) {
                if (col != 0) {
                    col = 0;
                    curY += CELL_H + ROW_GAP;
                }
                int rowX = cardX + INNER_PAD_X;
                ClickGuiUiHelper.drawSegmentedBar(context, tr, p, rowX, curY + 2, innerW,
                        ms.getName(), ms.getModesArray(), ms.getSelectedIndex(), dimmed, mouseX, mouseY);
                curY += MODE_ROW_H + 4;
            } else {
                int cellX = cardX + INNER_PAD_X + col * (colW + COL_GAP);
                boolean cellHover = mouseX >= cellX && mouseX <= cellX + colW && mouseY >= curY && mouseY <= curY + CELL_H;
                renderSettingCell(context, tr, p, s, cellX, curY, colW, dimmed, cellHover, deltaSec);

                col++;
                if (col >= 2) {
                    col = 0;
                    curY += CELL_H + ROW_GAP;
                }
            }
        }
    }

    private void renderSettingCell(
            DrawContext context, TextRenderer tr, ClickGuiUiHelper.Palette p, Setting<?> s,
            int x, int y, int w, boolean dimmed, boolean hovered, float deltaSec
    ) {
        float hovAnim = settingHoverAnims.getOrDefault(s, 0.0f);
        hovAnim = AnimationUtil.deltaLerp(hovAnim, hovered ? 1.0f : 0.0f, 16.0f, deltaSec);
        settingHoverAnims.put(s, hovAnim);

        if (s instanceof NumberSetting ns) {
            float targetPct = ns.getMax() > ns.getMin()
                    ? (float) ((ns.getValue() - ns.getMin()) / (ns.getMax() - ns.getMin()))
                    : 0.0f;
            float smoothPct = settingAnims.getOrDefault(s, targetPct);
            smoothPct = AnimationUtil.deltaLerp(smoothPct, targetPct, 20.0f, deltaSec);
            settingAnims.put(s, smoothPct);

            Text valText = ClickGuiUiHelper.getCachedFormattedValue(ns);
            String label = ClickGuiUiHelper.trimToWidth(tr, ns.getName(), w - ArkionFont.width(tr, valText) - 6);
            ClickGuiUiHelper.drawCompactSliderCell(context, tr, p, x, y, w, label, valText, smoothPct, dimmed, hovAnim);
        } else if (s instanceof BooleanSetting bs) {
            float smoothToggle = settingAnims.getOrDefault(s, bs.isEnabled() ? 1.0f : 0.0f);
            smoothToggle = AnimationUtil.deltaLerp(smoothToggle, bs.isEnabled() ? 1.0f : 0.0f, 18.0f, deltaSec);
            settingAnims.put(s, smoothToggle);

            int baseCol = ClickGuiUiHelper.lerpBetween(p.textSecondary, p.textPrimary, 0.72f);
            int labelCol = dimmed ? p.textMuted : ClickGuiUiHelper.lerpBetween(baseCol, p.textPrimary, hovAnim);
            String label = ClickGuiUiHelper.trimToWidth(tr, bs.getName(), w - 28);
            ClickGuiUiHelper.drawText(context, tr, label, x, y + 8, labelCol);
            ClickGuiUiHelper.drawMiniToggle(context, p, x + w - 22, y + 6, smoothToggle, dimmed);
        } else if (s instanceof ColorSetting cs) {
            int baseCol = ClickGuiUiHelper.lerpBetween(p.textSecondary, p.textPrimary, 0.72f);
            int labelCol = dimmed ? p.textMuted : ClickGuiUiHelper.lerpBetween(baseCol, p.textPrimary, hovAnim);
            ClickGuiUiHelper.drawText(context, tr, ClickGuiUiHelper.trimToWidth(tr, cs.getName(), w - 24), x, y + 8, labelCol);
            int swatchCol = dimmed ? ClickGuiUiHelper.lerpBetween(p.cardBodyBg, cs.getColor() | 0xFF000000, 0.5f) : (cs.getColor() | 0xFF000000);
            RenderUtils.drawFlatCard(context, x + w - 18, y + 6, 18, 12, swatchCol, dimmed ? p.border : p.borderActive);
        }
    }

    private int computeBodyHeight(Module m, int cardW) {
        int curY = INNER_PAD_TOP;
        int col = 0;
        List<Setting<?>> settings = m.getSettings();
        boolean any = false;

        for (int i = 0, len = settings.size(); i < len; i++) {
            Setting<?> s = settings.get(i);
            if (!isSettingVisible(m, s)) continue;
            any = true;

            if (s instanceof ModeSetting) {
                if (col != 0) {
                    col = 0;
                    curY += CELL_H + ROW_GAP;
                }
                curY += MODE_ROW_H + 4;
            } else {
                col++;
                if (col >= 2) {
                    col = 0;
                    curY += CELL_H + ROW_GAP;
                }
            }
        }
        if (!any) return 0;
        if (col != 0) {
            curY += CELL_H + ROW_GAP;
        }
        return curY + INNER_PAD_BOTTOM;
    }

    private boolean hasVisibleSettings(Module m) {
        List<Setting<?>> settings = m.getSettings();
        for (int i = 0, len = settings.size(); i < len; i++) {
            if (isSettingVisible(m, settings.get(i))) return true;
        }
        return false;
    }

    private boolean isSettingVisible(Module m, Setting<?> s) {
        if (m instanceof CustomHotbarModule ch && s == ch.getStatusLayout()) {
            return ch.getStatusBars().isEnabled();
        }
        if (m instanceof HitMarkerModule hm && s == hm.getSoundType()) {
            return hm.getSound().isEnabled();
        }
        if (m instanceof TimeChangerModule && "Свое время".equals(s.getName())) {
            for (Setting<?> other : m.getSettings()) {
                if (other instanceof ModeSetting ms) {
                    return ms.is("Custom");
                }
            }
        }
        return true;
    }

    private void toggleModuleExpanded(Module m) {
        if (!hasVisibleSettings(m)) return;
        boolean cur = Boolean.TRUE.equals(expandedModules.get(m));
        expandedModules.put(m, !cur);
        clampScrollImmediate();
    }

    private void clampScrollImmediate() {
        int areaW = guiW - sidebarW - 22;
        int viewportH = (guiY + guiH - 10) - (guiY + HEADER_BAR_H + 10);
        List<Module> list = ModuleManager.getInstance().getModulesByCategory(selectedCategory);
        int total = 0;
        for (Module m : list) {
            boolean exp = Boolean.TRUE.equals(expandedModules.get(m)) && hasVisibleSettings(m);
            int bodyH = exp ? computeBodyHeight(m, areaW) : 0;
            total += HEADER_H + bodyH + CARD_GAP;
        }
        if (total > 0) total -= CARD_GAP;
        maxScroll = Math.max(0, total - viewportH);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
    }

    @Override
    public boolean mouseClicked(Click click, boolean bl) {
        if (click == null) return false;
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();

        if (this.textRenderer != null && updateOverlay.handleModalClick(mouseX, mouseY, button, this.width, this.height, this.textRenderer)) {
            return true;
        }

        int headerBarH = HEADER_BAR_H;
        int sidebarX = guiX;
        int areaX = sidebarX + sidebarW + 10;
        int areaY = guiY + headerBarH + 10;
        int areaW = guiW - sidebarW - 22;
        int areaBottom = guiY + guiH - 10;

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int hudBtnW = 84;
            int hudBtnH = 20;
            int hudBtnX = guiX + guiW - hudBtnW - 10;
            int hudBtnY = guiY + 9;
            int pfxBtnW = 72;
            int pfxBtnX = hudBtnX - pfxBtnW - 6;
            int badgeW = updateOverlay.getBadgeWidth(this.textRenderer);
            if (badgeW > 0) {
                int badgeX = pfxBtnX - badgeW - 6;
                if (updateOverlay.handleBadgeClick(mouseX, mouseY, button, badgeX, hudBtnY, badgeW, hudBtnH)) {
                    return true;
                }
            }

            if (mouseX >= hudBtnX && mouseX <= hudBtnX + hudBtnW && mouseY >= hudBtnY && mouseY <= hudBtnY + hudBtnH) {
                if (this.client != null) {
                    this.client.setScreen(new HudEditorScreen(this));
                }
                return true;
            }

            if (mouseX >= pfxBtnX && mouseX <= pfxBtnX + pfxBtnW && mouseY >= hudBtnY && mouseY <= hudBtnY + hudBtnH) {
                if (this.client != null) {
                    this.client.setScreen(new PrefixMenuScreen(ClientPrefixConfig.loadOrCreate()));
                }
                return true;
            }

            if (mouseX >= guiX && mouseX <= guiX + guiW && mouseY >= guiY && mouseY <= guiY + headerBarH) {
                draggingWindow = true;
                dragOffsetX = (int) (mouseX - guiX);
                dragOffsetY = (int) (mouseY - guiY);
                return true;
            }

            // Категории
            int catY = guiY + headerBarH + 10;
            int catH = 26;
            for (Category cat : Category.values()) {
                if (mouseX >= sidebarX + 8 && mouseX <= sidebarX + sidebarW - 8 && mouseY >= catY && mouseY <= catY + catH) {
                    selectedCategory = cat;
                    scrollOffset = 0;
                    smoothScroll = 0.0f;
                    clampScrollImmediate();
                    return true;
                }
                catY += catH + 4;
            }

            // Карточки модулей и 2-колоночные поднастройки
            if (mouseY >= areaY && mouseY <= areaBottom && mouseX >= areaX && mouseX <= areaX + areaW) {
                List<Module> moduleList = ModuleManager.getInstance().getModulesByCategory(selectedCategory);
                int curY = areaY - Math.round(smoothScroll);

                for (Module m : moduleList) {
                    float expAnim = moduleExpandAnims.getOrDefault(m, 0.0f);
                    boolean hasSettings = hasVisibleSettings(m);
                    boolean isExpanded = Boolean.TRUE.equals(expandedModules.get(m)) && hasSettings;
                    int bodyTargetH = (hasSettings && (isExpanded || expAnim > 0.01f)) ? computeBodyHeight(m, areaW) : 0;
                    int bodyH = Math.round(bodyTargetH * expAnim);
                    int totalCardH = HEADER_H + bodyH;

                    int toggleX = areaX + areaW - 38;
                    int toggleY = curY + 10;
                    if (mouseX >= toggleX && mouseX <= toggleX + 28 && mouseY >= toggleY && mouseY <= toggleY + 15) {
                        m.toggle();
                        ModuleManager.getInstance().saveConfig();
                        return true;
                    }

                    int bindW = 36;
                    int bindX = toggleX - bindW - 6;
                    int bindY = curY + 9;
                    if (mouseX >= bindX && mouseX <= bindX + bindW && mouseY >= bindY && mouseY <= bindY + 17) {
                        listeningKeybindModule = (listeningKeybindModule == m) ? null : m;
                        return true;
                    }

                    if (mouseX >= areaX && mouseX <= areaX + areaW && mouseY >= curY && mouseY < curY + HEADER_H) {
                        toggleModuleExpanded(m);
                        return true;
                    }

                    if (isExpanded && bodyH > 2 && mouseY >= curY + HEADER_H && mouseY <= curY + totalCardH) {
                        if (handleAccordionBodyClick(m, areaX, curY + HEADER_H, areaW, mouseX, mouseY)) {
                            return true;
                        }
                    }

                    curY += totalCardH + CARD_GAP;
                }
            }
        } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (mouseY >= areaY && mouseY <= areaBottom && mouseX >= areaX && mouseX <= areaX + areaW) {
                List<Module> moduleList = ModuleManager.getInstance().getModulesByCategory(selectedCategory);
                int curY = areaY - Math.round(smoothScroll);
                for (Module m : moduleList) {
                    float expAnim = moduleExpandAnims.getOrDefault(m, 0.0f);
                    boolean hasSettings = hasVisibleSettings(m);
                    boolean isExpanded = Boolean.TRUE.equals(expandedModules.get(m)) && hasSettings;
                    int bodyTargetH = (hasSettings && (isExpanded || expAnim > 0.01f)) ? computeBodyHeight(m, areaW) : 0;
                    int bodyH = Math.round(bodyTargetH * expAnim);
                    int totalCardH = HEADER_H + bodyH;

                    if (mouseY >= curY && mouseY <= curY + totalCardH) {
                        toggleModuleExpanded(m);
                        return true;
                    }
                    curY += totalCardH + CARD_GAP;
                }
            }
        }

        return super.mouseClicked(click, bl);
    }

    private boolean handleAccordionBodyClick(Module m, int cardX, int bodyTop, int cardW, double mouseX, double mouseY) {
        TextRenderer tr = this.textRenderer;
        int innerW = cardW - INNER_PAD_X * 2;
        int colW = (innerW - COL_GAP) / 2;
        int curY = bodyTop + INNER_PAD_TOP;
        int col = 0;

        List<Setting<?>> settings = m.getSettings();
        for (int i = 0, len = settings.size(); i < len; i++) {
            Setting<?> s = settings.get(i);
            if (!isSettingVisible(m, s)) continue;

            if (s instanceof ModeSetting ms) {
                if (col != 0) {
                    col = 0;
                    curY += CELL_H + ROW_GAP;
                }
                int rowX = cardX + INNER_PAD_X;
                if (mouseY >= curY && mouseY <= curY + MODE_ROW_H && mouseX >= rowX && mouseX <= rowX + innerW) {
                    String[] opts = ms.getModesArray();
                    String label = ms.getName();
                    int barW;
                    int barX;
                    if (label != null && !label.isEmpty() && tr != null) {
                        int labelW = ArkionFont.width(tr, label) + 10;
                        int minBarW = Math.min(innerW - labelW, Math.max(120, opts.length * 56));
                        barW = Math.max(96, Math.min(innerW - labelW, Math.max(minBarW, (int) (innerW * 0.56f))));
                        barX = rowX + innerW - barW;
                    } else {
                        barX = rowX;
                        barW = innerW;
                    }
                    if (mouseX >= barX && mouseX <= barX + barW && opts.length > 0) {
                        int innerBarW = barW - 2;
                        for (int idx = 0; idx < opts.length; idx++) {
                            int sx = barX + 1 + (innerBarW * idx) / opts.length;
                            int nx = barX + 1 + (innerBarW * (idx + 1)) / opts.length;
                            if (mouseX >= sx && mouseX < nx) {
                                ms.setIndex(idx);
                                ModuleManager.getInstance().saveConfig();
                                clampScrollImmediate();
                                return true;
                            }
                        }
                    }
                }
                curY += MODE_ROW_H + 4;
            } else {
                int cellX = cardX + INNER_PAD_X + col * (colW + COL_GAP);
                if (mouseX >= cellX && mouseX <= cellX + colW && mouseY >= curY && mouseY <= curY + CELL_H) {
                    if (s instanceof BooleanSetting bs) {
                        bs.toggle();
                        ModuleManager.getInstance().saveConfig();
                        clampScrollImmediate();
                        return true;
                    } else if (s instanceof NumberSetting ns) {
                        draggingSlider = ns;
                        draggingSliderX = cellX;
                        draggingSliderW = colW;
                        applySliderMouse(ns, mouseX, cellX, colW);
                        return true;
                    } else if (s instanceof ColorSetting cs) {
                        int curCol = cs.getColor();
                        int nextIdx = 0;
                        for (int idx = 0; idx < COLOR_PALETTE.length; idx++) {
                            if (COLOR_PALETTE[idx] == curCol) {
                                nextIdx = (idx + 1) % COLOR_PALETTE.length;
                                break;
                            }
                        }
                        cs.setValue(COLOR_PALETTE[nextIdx]);
                        ModuleManager.getInstance().saveConfig();
                        return true;
                    }
                }
                col++;
                if (col >= 2) {
                    col = 0;
                    curY += CELL_H + ROW_GAP;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (!updateOverlay.isModalOpen() && maxScroll > 0) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) (verticalAmount * 24.0)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput keyInput) {
        if (keyInput == null) return false;
        int keyCode = keyInput.key();

        if (updateOverlay.handleKeyPressed(keyCode)) {
            return true;
        }

        if (listeningKeybindModule != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE) {
                listeningKeybindModule.setKeybind(0);
            } else {
                listeningKeybindModule.setKeybind(keyCode);
            }
            listeningKeybindModule = null;
            ModuleManager.getInstance().saveConfig();
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            this.close();
            return true;
        }

        return super.keyPressed(keyInput);
    }

    @Override
    public void close() {
        if (sliderDirty) {
            sliderDirty = false;
            ModuleManager.getInstance().syncModulesToConfigs();
        }
        ru.eclipse.client.core.EclipseStateSync.getInstance().flushPendingSave();
        super.close();
    }
}
