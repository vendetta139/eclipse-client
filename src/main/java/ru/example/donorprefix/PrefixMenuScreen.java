package ru.example.donorprefix;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;
import ru.example.donorprefix.gui.AnimationUtil;
import ru.example.donorprefix.gui.ArkionCharacterRenderer;
import ru.example.donorprefix.gui.ArkionFont;
import ru.example.donorprefix.gui.ClickGuiUiHelper;
import ru.example.donorprefix.gui.ColorPickerModal;
import ru.example.donorprefix.gui.EclipseColors;
import ru.example.donorprefix.gui.EclipseTextFieldWidget;
import ru.example.donorprefix.gui.EclipseTheme;
import ru.example.donorprefix.gui.HudEditorScreen;
import ru.example.donorprefix.gui.ModernButtonWidget;
import ru.example.donorprefix.gui.RenderUtils;
import ru.example.donorprefix.gui.UpdateNoticeOverlay;
import ru.example.donorprefix.visual.VisualConfig;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * ✦ ECLIPSE CLIENT v2.0 — Премиальный переработанный интерфейс в стиле
 * Cyberpunk Dark Glassmorphism с неоновыми акцентами, живым поиском параметров,
 * интерактивными тумблерами и предпросмотром префиксов.
 */
public class PrefixMenuScreen extends Screen {

    public enum ScreenTab {
        PREFIXES("✦ Префиксы", "Смена и очередь донат-префиксов"),
        COMBAT("⚔ Бой & PvP", "Тряска камеры и хитмаркеры при ударе"),
        ANIMATIONS("🗡 Анимации", "Размер рук, блок мечом и щит"),
        WORLD("🌌 Мир & Туман", "Яркость, туман, огонь, погода и время"),
        HUD("📊 HUD & Оверлеи", "Прицел, Target HUD, броня, зелья, CPS"),
        THEME("🎨 Тема & Стиль", "Цветовая схема и проверка обновлений");

        public final String title;
        public final String description;

        ScreenTab(String title, String description) {
            this.title = title;
            this.description = description;
        }
    }

    private ScreenTab currentTab = ScreenTab.PREFIXES;
    private ScreenTab targetTab = ScreenTab.PREFIXES;

    // Габариты диалогового окна (Просторный современный интерфейс)
    private int dialogWidth = 720;
    private int dialogHeight = 440;
    private int dialogLeft;
    private int dialogTop;

    // Сайдбар
    private final int sidebarWidth = 160;

    // Область контента
    private int contentLeft;
    private int contentRight;
    private int contentTop;
    private int contentBottom;

    // Анимации открытия / закрытия / переключения
    private long openStartTime = 0;
    private boolean isClosing = false;
    private long closeStartTime = 0;
    private static final float OPEN_DURATION_MS = 220f;
    private static final float CLOSE_DURATION_MS = 180f;

    private long tabSwitchStartTime = 0;
    private static final float TAB_SWITCH_DURATION_MS = 180f;
    private float animatedTabY = 0f;

    // Анимации тумблеров (key -> progress 0..1)
    private final Map<String, Float> toggleAnimMap = new HashMap<>();
    private final Map<String, Float> sliderAnimMap = new HashMap<>();
    private final Map<String, Float> rowHoverAnimMap = new HashMap<>();
    private final Map<String, Float> mainToggleAnimMap = new HashMap<>();
    private long lastScreenRenderTime = 0;
    private float screenDeltaSec = 0.016f;
    private float animationTime = 0f;

    // Скролл для каждой вкладки
    private final Map<ScreenTab, Double> tabScrollMap = new EnumMap<>(ScreenTab.class);
    private boolean isDraggingScrollbar = false;
    private double dragStartY = 0;
    private double dragStartScroll = 0;
    private double searchScroll = 0;

    // Конфигурации
    private final ClientPrefixConfig config;
    private final VisualConfig visualConfig;

    // Интерактивная палитра цветов
    private final ColorPickerModal colorPicker = new ColorPickerModal();
    private final UpdateNoticeOverlay updateOverlay = new UpdateNoticeOverlay();
    private final ClickGuiUiHelper.Palette glassPalette = new ClickGuiUiHelper.Palette();

    // Сайдбарные кнопки и заголовок
    private final List<ModernButtonWidget> sidebarTabButtons = new ArrayList<>();
    private ModernButtonWidget masterStatusButton;
    private ModernButtonWidget closeButton;
    private ModernButtonWidget hudEditBtn;

    // Глобальное поле поиска в шапке
    private EclipseTextFieldWidget searchField;
    private String searchQuery = "";

    // Виджеты вкладки "Префиксы"
    private final List<PrefixCard> prefixCards = new ArrayList<>();
    private ModernButtonWidget addPrefixButton;
    private EclipseTextFieldWidget cooldownField;
    private EclipseTextFieldWidget templateField;
    private ModernButtonWidget cooldownDecrBtn;
    private ModernButtonWidget cooldownIncrBtn;
    private ModernButtonWidget savePrefixesBtn;

    // Интерактивные строки настроек (тумблеры, слайдеры, селекторы, цвета)
    private final List<SettingRow> settingRows = new ArrayList<>();
    private final Map<String, Boolean> expandedAccordions = new HashMap<>();
    private final Map<String, Float> accordionExpandAnims = new HashMap<>();
    private final Map<String, Boolean> rowHasChildren = new HashMap<>();
    private SettingRow activeDraggingSlider = null;

    // Всплывающие уведомления (Toast)
    private Text toastText = null;
    private int toastColor = 0xFFFFFFFF;
    private long toastExpireTime = 0;
    private static final long TOAST_DURATION_MS = 2600;

    private static class PrefixCard {
        EclipseTextFieldWidget field;
        ModernButtonWidget upButton;
        ModernButtonWidget downButton;
        ModernButtonWidget testButton;
        ModernButtonWidget deleteButton;
        String initialText;
        String lastPreviewRaw;
        MutableText cachedPreview;

        PrefixCard(String initialText) {
            this.initialText = initialText != null ? initialText : "";
        }
    }

    public enum RowType {
        HEADER, TOGGLE, SLIDER, COLOR, SEGMENTED, BUTTON
    }

    public static class SettingRow {
        String key;
        String parentKey;
        String title;
        String description;
        RowType type;
        ScreenTab tab;
        Supplier<Boolean> visibleCondition;

        // Позиция при рендере
        int x, y, width, height;
        int sliderTrackX, sliderTrackW;
        int bodyBottomY;

        // Для Toggle
        Supplier<Boolean> toggleGetter;
        Consumer<Boolean> toggleSetter;

        // Для Slider
        Supplier<Float> sliderGetter;
        Consumer<Float> sliderSetter;
        float sliderMin, sliderMax, sliderStep;
        String sliderSuffix;
        float lastSliderVal = Float.NaN;
        Text cachedSliderText = null;
        Text cachedTitleText = null;

        // Для Color
        Supplier<Integer> colorGetter;
        Consumer<Integer> colorSetter;
        Supplier<Boolean> rainbowGetter;
        Consumer<Boolean> rainbowSetter;

        // Для Segmented
        String[] options;
        Supplier<Integer> optionGetter;
        Consumer<Integer> optionSetter;

        // Для Action Button
        String buttonText;
        Runnable buttonAction;
    }

    public PrefixMenuScreen(ClientPrefixConfig config, VisualConfig visualConfig) {
        super(Text.literal("ARKION Menu"));
        this.config = config != null ? config : ClientPrefixConfig.loadOrCreate();
        this.visualConfig = visualConfig != null ? visualConfig : VisualConfig.getInstance();
        for (ScreenTab tab : ScreenTab.values()) {
            tabScrollMap.put(tab, 0.0);
        }
    }

    public PrefixMenuScreen(ClientPrefixConfig config) {
        this(config, VisualConfig.getInstance());
    }

    public PrefixMenuScreen() {
        this(ClientPrefixConfig.loadOrCreate());
    }

    @Override
    protected void init() {
        super.init();
        try {
            this.openStartTime = System.currentTimeMillis();
            this.isClosing = false;
            this.tabSwitchStartTime = System.currentTimeMillis();

            this.dialogWidth = Math.min(760, Math.max(620, this.width - 28));
            this.dialogHeight = Math.min(450, Math.max(380, this.height - 24));

            this.dialogLeft = (this.width - dialogWidth) / 2;
            this.dialogTop = (this.height - dialogHeight) / 2;

            this.contentLeft = dialogLeft + sidebarWidth + 12;
            this.contentRight = dialogLeft + dialogWidth - 12;
            this.contentTop = dialogTop + 42; // Просторная шапка сверху
            this.contentBottom = dialogTop + dialogHeight - 12;

            initHeaderWidgets();
            initSidebar();
            initTabContent();
            rebuildSettingRows();
        } catch (Throwable t) {
            System.err.println("[EclipseClient] Error during PrefixMenuScreen.init(): " + t.getMessage());
            t.printStackTrace();
        }
    }

    private boolean isSearching() {
        return searchQuery != null && !searchQuery.isEmpty();
    }

    private void hidePrefixTabWidgets() {
        for (PrefixCard card : prefixCards) {
            setCardWidgetsVisible(card, false);
        }
        if (addPrefixButton != null) addPrefixButton.visible = false;
        if (cooldownField != null) cooldownField.setVisible(false);
        if (cooldownDecrBtn != null) cooldownDecrBtn.visible = false;
        if (cooldownIncrBtn != null) cooldownIncrBtn.visible = false;
        if (templateField != null) templateField.setVisible(false);
        if (savePrefixesBtn != null) savePrefixesBtn.visible = false;
    }

    private void initHeaderWidgets() {
        // Поле живого поиска в шапке
        int searchW = 180;
        int searchH = 18;
        int searchX = dialogLeft + sidebarWidth + 14;
        int searchY = dialogTop + 12;

        searchField = new EclipseTextFieldWidget(this.textRenderer, searchX, searchY, searchW, searchH, Text.literal(""));
        searchField.setCustomPlaceholder(Text.literal("Поиск..."));
        searchField.setMaxLength(30);
        searchField.setText(searchQuery);
        searchField.setChangedListener(text -> {
            String prev = this.searchQuery;
            this.searchQuery = text.trim().toLowerCase();
            if (!this.searchQuery.equals(prev)) {
                setScroll(0);
                if (isSearching()) {
                    hidePrefixTabWidgets();
                    repositionSettingRows();
                } else {
                    if (currentTab == ScreenTab.PREFIXES) {
                        repositionPrefixCards();
                    } else {
                        repositionSettingRows();
                    }
                }
            }
        });
        this.addDrawableChild(searchField);

        // Кнопка мастера ротации в правом углу шапки (• НА ПАУЗЕ / • РОТАЦИЯ: ВКЛ)
        int statusW = 120;
        int statusH = 18;
        int statusX = dialogLeft + dialogWidth - statusW - 32;
        int statusY = dialogTop + 12;

        masterStatusButton = ModernButtonWidget.modern(
                Text.literal(config.enabled ? "• РОТАЦИЯ: ВКЛ" : "• НА ПАУЗЕ"),
                b -> {
                    config.enabled = !config.enabled;
                    ru.eclipse.client.module.ModuleManager.getInstance().syncConfigsToModules();
                    config.save();
                    updateMasterStatusButton();
                    showToast(config.enabled ? "Авто-ротация активирована" : "Авто-ротация на паузе",
                            config.enabled ? EclipseColors.BORDER_ACTIVE : EclipseColors.TEXT_SECONDARY);
                }
        ).dimensions(statusX, statusY, statusW, statusH)
                .style(config.enabled ? ModernButtonWidget.Style.STATUS_ACTIVE : ModernButtonWidget.Style.STATUS_PAUSED)
                .build();
        masterStatusButton.setCornerRadius(9);
        this.addDrawableChild(masterStatusButton);

        // Кнопка закрытия [✕]
        int closeSize = 18;
        int closeX = dialogLeft + dialogWidth - closeSize - 8;
        int closeY = dialogTop + 12;
        closeButton = ModernButtonWidget.modern(
                Text.literal("✕"),
                b -> startClosing()
        ).dimensions(closeX, closeY, closeSize, closeSize).style(ModernButtonWidget.Style.ACTION_NAV).build();
        closeButton.setCornerRadius(4);
        this.addDrawableChild(closeButton);
    }

    private void updateMasterStatusButton() {
        if (masterStatusButton != null) {
            masterStatusButton.setMessage(Text.literal(config.enabled ? "• РОТАЦИЯ: ВКЛ" : "• НА ПАУЗЕ"));
            masterStatusButton.setStyle(config.enabled ? ModernButtonWidget.Style.STATUS_ACTIVE : ModernButtonWidget.Style.STATUS_PAUSED);
        }
    }

    private void initSidebar() {
        sidebarTabButtons.clear();
        int btnY = dialogTop + 48;
        int btnW = sidebarWidth - 16;
        int btnH = 28;

        ScreenTab[] tabs = ScreenTab.values();
        for (int i = 0; i < tabs.length; i++) {
            ScreenTab tab = tabs[i];
            int finalY = btnY;
            ModernButtonWidget tabBtn = ModernButtonWidget.modern(
                    Text.literal(tab.title),
                    b -> switchTab(tab)
            ).dimensions(dialogLeft + 8, btnY, btnW, btnH)
                    .style(tab == currentTab ? ModernButtonWidget.Style.TAB_ACTIVE : ModernButtonWidget.Style.TAB_INACTIVE)
                    .build();
            tabBtn.setCornerRadius(6);
            sidebarTabButtons.add(tabBtn);
            this.addDrawableChild(tabBtn);

            if (currentTab == tab && animatedTabY == 0f) {
                animatedTabY = finalY;
            }
            btnY += btnH + 5;
        }

        // Кнопка HUD-редактора внизу сайдбара
        int hudBtnW = sidebarWidth - 16;
        int hudBtnH = 24;
        int hudBtnY = dialogTop + dialogHeight - 34;
        this.hudEditBtn = ModernButtonWidget.modern(
                Text.literal("HUD Редактор"),
                b -> {
                    if (this.client != null) {
                        this.client.setScreen(new HudEditorScreen(this));
                    }
                }
        ).dimensions(dialogLeft + 8, hudBtnY, hudBtnW, hudBtnH).style(ModernButtonWidget.Style.PRIMARY).build();
        this.hudEditBtn.setCornerRadius(6);
        this.addDrawableChild(this.hudEditBtn);
    }

    private void switchTab(ScreenTab newTab) {
        if (this.currentTab != newTab || isSearching()) {
            this.currentTab = newTab;
            this.targetTab = newTab;
            this.tabSwitchStartTime = System.currentTimeMillis();
            if (isSearching()) {
                this.searchQuery = "";
                if (searchField != null) {
                    searchField.setText("");
                }
            }
            for (int i = 0; i < sidebarTabButtons.size(); i++) {
                sidebarTabButtons.get(i).setStyle(ScreenTab.values()[i] == currentTab ? ModernButtonWidget.Style.TAB_ACTIVE : ModernButtonWidget.Style.TAB_INACTIVE);
            }
            colorPicker.close();
            initTabContent();
        }
    }

    private void initTabContent() {
        clearContentWidgets();

        if (currentTab == ScreenTab.PREFIXES) {
            initPrefixTabWidgets();
        }
        rebuildSettingRows();
    }

    private void clearContentWidgets() {
        for (PrefixCard card : prefixCards) {
            if (card.field != null) safeRemove(card.field);
            if (card.upButton != null) safeRemove(card.upButton);
            if (card.downButton != null) safeRemove(card.downButton);
            if (card.testButton != null) safeRemove(card.testButton);
            if (card.deleteButton != null) safeRemove(card.deleteButton);
        }
        prefixCards.clear();

        if (addPrefixButton != null) { safeRemove(addPrefixButton); addPrefixButton = null; }
        if (cooldownField != null) { safeRemove(cooldownField); cooldownField = null; }
        if (templateField != null) { safeRemove(templateField); templateField = null; }
        if (cooldownDecrBtn != null) { safeRemove(cooldownDecrBtn); cooldownDecrBtn = null; }
        if (cooldownIncrBtn != null) { safeRemove(cooldownIncrBtn); cooldownIncrBtn = null; }
        if (savePrefixesBtn != null) { safeRemove(savePrefixesBtn); savePrefixesBtn = null; }

        settingRows.clear();
        activeDraggingSlider = null;
    }

    private void safeRemove(net.minecraft.client.gui.Element child) {
        if (child != null) {
            try {
                this.remove(child);
            } catch (Throwable ignored) {}
        }
    }

    // =========================================================================
    //  ВКЛАДКА "ПРЕФИКСЫ" (Prefix Rotator Manager)
    // =========================================================================
    private void initPrefixTabWidgets() {
        int listWidth = contentRight - contentLeft - 14;
        int cardH = 50;

        for (int i = 0; i < config.prefixes.size(); i++) {
            String pVal = config.prefixes.get(i);
            PrefixCard card = new PrefixCard(pVal);

            card.field = new EclipseTextFieldWidget(this.textRenderer, 0, 0, listWidth - 148, 18, Text.literal("Префикс"));
            card.field.setMaxLength(128);
            card.field.setText(pVal);
            this.addDrawableChild(card.field);

            int finalI = i;
            card.upButton = ModernButtonWidget.modern(Text.literal("▲"), b -> movePrefixUp(finalI))
                    .dimensions(0, 0, 20, 18).style(ModernButtonWidget.Style.ACTION_NAV).build();
            card.upButton.setCornerRadius(4);
            card.upButton.active = (i > 0);
            this.addDrawableChild(card.upButton);

            card.downButton = ModernButtonWidget.modern(Text.literal("▼"), b -> movePrefixDown(finalI))
                    .dimensions(0, 0, 20, 18).style(ModernButtonWidget.Style.ACTION_NAV).build();
            card.downButton.setCornerRadius(4);
            card.downButton.active = (i < config.prefixes.size() - 1);
            this.addDrawableChild(card.downButton);

            card.testButton = ModernButtonWidget.modern(Text.literal("►"), b -> testPrefixNow(finalI))
                    .dimensions(0, 0, 22, 18).style(ModernButtonWidget.Style.ACTION_TEST).build();
            card.testButton.setCornerRadius(4);
            this.addDrawableChild(card.testButton);

            card.deleteButton = ModernButtonWidget.modern(Text.literal("✕"), b -> deletePrefix(finalI))
                    .dimensions(0, 0, 20, 18).style(ModernButtonWidget.Style.ACTION_DELETE).build();
            card.deleteButton.setCornerRadius(4);
            this.addDrawableChild(card.deleteButton);

            prefixCards.add(card);
        }

        // Кнопка "+ Добавить префикс"
        addPrefixButton = ModernButtonWidget.modern(
                Text.literal("+ Добавить префикс"),
                b -> addNewPrefix()
        ).dimensions(0, 0, listWidth, 22).style(ModernButtonWidget.Style.SECONDARY).build();
        addPrefixButton.setCornerRadius(6);
        this.addDrawableChild(addPrefixButton);

        // Кулдаун
        cooldownField = new EclipseTextFieldWidget(this.textRenderer, 0, 0, 44, 18, Text.literal("Кулдаун"));
        cooldownField.setText(String.valueOf(config.cooldownSeconds));
        cooldownField.setMaxLength(5);
        this.addDrawableChild(cooldownField);

        cooldownDecrBtn = ModernButtonWidget.modern(Text.literal("-5с"), b -> adjustCooldown(-5))
                .dimensions(0, 0, 26, 18).style(ModernButtonWidget.Style.STEPPER).build();
        cooldownDecrBtn.setCornerRadius(4);
        this.addDrawableChild(cooldownDecrBtn);

        cooldownIncrBtn = ModernButtonWidget.modern(Text.literal("+5с"), b -> adjustCooldown(+5))
                .dimensions(0, 0, 26, 18).style(ModernButtonWidget.Style.STEPPER).build();
        cooldownIncrBtn.setCornerRadius(4);
        this.addDrawableChild(cooldownIncrBtn);

        // Шаблон команды
        templateField = new EclipseTextFieldWidget(this.textRenderer, 0, 0, 150, 18, Text.literal("Шаблон команды"));
        templateField.setText(config.commandTemplate != null ? config.commandTemplate : "prefix set %s");
        templateField.setMaxLength(128);
        this.addDrawableChild(templateField);

        // Кнопка "Сохранить настройки"
        savePrefixesBtn = ModernButtonWidget.modern(
                Text.literal("Сохранить и применить"),
                b -> savePrefixSettings()
        ).dimensions(0, 0, 150, 22).style(ModernButtonWidget.Style.PRIMARY).build();
        savePrefixesBtn.setCornerRadius(6);
        this.addDrawableChild(savePrefixesBtn);

        repositionPrefixCards();
    }

    private void repositionPrefixCards() {
        if (isSearching()) {
            hidePrefixTabWidgets();
            return;
        }
        int listWidth = contentRight - contentLeft - 14;
        int cardH = 52;
        int startY = contentTop + 4 - (int) getScroll();

        for (int i = 0; i < prefixCards.size(); i++) {
            PrefixCard card = prefixCards.get(i);
            int cardY = startY + i * (cardH + 6);
            int innerX = contentLeft + 6;
            int innerY = cardY + 22;
            boolean inViewport = (cardY + cardH >= contentTop && cardY <= contentBottom);

            if (card.field != null) {
                card.field.setX(innerX + 4);
                card.field.setY(innerY);
                card.field.setVisible(inViewport);
            }

            int btnX = innerX + listWidth - 94;
            if (card.upButton != null) {
                card.upButton.setX(btnX);
                card.upButton.setY(innerY);
                card.upButton.visible = inViewport;
            }
            if (card.downButton != null) {
                card.downButton.setX(btnX + 22);
                card.downButton.setY(innerY);
                card.downButton.visible = inViewport;
            }
            if (card.testButton != null) {
                card.testButton.setX(btnX + 44);
                card.testButton.setY(innerY);
                card.testButton.visible = inViewport;
            }
            if (card.deleteButton != null) {
                card.deleteButton.setX(btnX + 68);
                card.deleteButton.setY(innerY);
                card.deleteButton.visible = inViewport;
            }
        }

        int addY = startY + prefixCards.size() * (cardH + 6) + 4;
        boolean addVisible = (addY + 22 >= contentTop && addY <= contentBottom);
        if (addPrefixButton != null) {
            addPrefixButton.setX(contentLeft + 6);
            addPrefixButton.setY(addY);
            addPrefixButton.visible = addVisible;
        }

        int settingsY = addY + 34;
        boolean settingsVisible = (settingsY + 106 >= contentTop && settingsY <= contentBottom);
        if (cooldownField != null) {
            cooldownField.setX(contentLeft + 72);
            cooldownField.setY(settingsY + 20);
            cooldownField.setVisible(settingsVisible);
        }
        if (cooldownDecrBtn != null) {
            cooldownDecrBtn.setX(contentLeft + 120);
            cooldownDecrBtn.setY(settingsY + 20);
            cooldownDecrBtn.visible = settingsVisible;
        }
        if (cooldownIncrBtn != null) {
            cooldownIncrBtn.setX(contentLeft + 149);
            cooldownIncrBtn.setY(settingsY + 20);
            cooldownIncrBtn.visible = settingsVisible;
        }
        if (templateField != null) {
            templateField.setX(contentLeft + 72);
            templateField.setY(settingsY + 46);
            templateField.setVisible(settingsVisible);
        }
        if (savePrefixesBtn != null) {
            savePrefixesBtn.setX(contentLeft + 14);
            savePrefixesBtn.setY(settingsY + 74);
            savePrefixesBtn.visible = settingsVisible;
        }
    }

    private void addNewPrefix() {
        collectCurrentPrefixFields();
        config.prefixes.add("&b&lНОВЫЙ");
        initTabContent();
        showToast("Новый префикс добавлен в очередь", EclipseColors.BORDER_ACTIVE);
    }

    private void deletePrefix(int index) {
        collectCurrentPrefixFields();
        if (index >= 0 && index < config.prefixes.size()) {
            config.prefixes.remove(index);
            initTabContent();
            showToast("Префикс удалён", EclipseColors.TEXT_SECONDARY);
        }
    }

    private void movePrefixUp(int index) {
        if (index > 0) {
            collectCurrentPrefixFields();
            Collections.swap(config.prefixes, index, index - 1);
            initTabContent();
        }
    }

    private void movePrefixDown(int index) {
        if (index < config.prefixes.size() - 1) {
            collectCurrentPrefixFields();
            Collections.swap(config.prefixes, index, index + 1);
            initTabContent();
        }
    }

    private void testPrefixNow(int index) {
        collectCurrentPrefixFields();
        if (index >= 0 && index < config.prefixes.size()) {
            String val = config.prefixes.get(index);
            boolean ok = DonorPrefixClientMod.sendPrefixCommand(this.client, config.commandTemplate, val);
            if (ok) {
                showToast("Команда отправлена на сервер!", EclipseColors.BORDER_ACTIVE);
            } else {
                showToast("Ошибка отправки (не на сервере?)", EclipseColors.TEXT_SECONDARY);
            }
        }
    }

    private void adjustCooldown(int delta) {
        try {
            int current = Integer.parseInt(cooldownField.getText().trim());
            int newVal = Math.max(1, current + delta);
            cooldownField.setText(String.valueOf(newVal));
        } catch (NumberFormatException ignored) {}
    }

    private void collectCurrentPrefixFields() {
        for (int i = 0; i < prefixCards.size(); i++) {
            PrefixCard card = prefixCards.get(i);
            if (card.field != null && i < config.prefixes.size()) {
                config.prefixes.set(i, card.field.getText().trim());
            }
        }
        if (cooldownField != null) {
            try {
                int cd = Integer.parseInt(cooldownField.getText().trim());
                if (cd > 0) config.cooldownSeconds = cd;
            } catch (NumberFormatException ignored) {}
        }
        if (templateField != null) {
            String tmpl = templateField.getText().trim();
            if (!tmpl.isEmpty()) config.commandTemplate = tmpl;
        }
    }

    private void savePrefixSettings() {
        collectCurrentPrefixFields();
        ru.eclipse.client.module.ModuleManager.getInstance().syncConfigsToModules();
        config.save();
        if (DonorPrefixClientMod.getInstance() != null) {
            DonorPrefixClientMod.getInstance().resetTimer();
        }
        showToast("Настройки успешно сохранены!", EclipseColors.BORDER_ACTIVE);
    }

    // =========================================================================
    //  ДИНАМИЧЕСКИЙ СПИСОК НАСТРОЕК (Только рабочие модули 1.21.11)
    // =========================================================================
    private SettingRow lastAddedRow = null;

    private SettingRow withParent(String parentKey) {
        if (lastAddedRow != null && parentKey != null) {
            lastAddedRow.parentKey = parentKey;
            rowHasChildren.put(parentKey, true);
        }
        return lastAddedRow;
    }

    private SettingRow withVisibleCondition(Supplier<Boolean> cond) {
        if (lastAddedRow != null) {
            lastAddedRow.visibleCondition = cond;
        }
        return lastAddedRow;
    }

    private void rebuildSettingRows() {
        settingRows.clear();
        rowHasChildren.clear();
        lastAddedRow = null;

        // 1. Вкладка COMBAT
        addCategoryHeader(ScreenTab.COMBAT, "Бой и попадания");
        addSetting(ScreenTab.COMBAT, RowType.TOGGLE, "noHurtCam", "No Hurt Cam",
                "Убирает тряску камеры при получении урона",
                () -> visualConfig.noHurtCam, v -> visualConfig.noHurtCam = v);

        addSetting(ScreenTab.COMBAT, RowType.TOGGLE, "hitMarkers", "Хитмаркеры (HitMarkers)",
                "Рисует крестик на прицеле при попадании",
                () -> visualConfig.hitMarkerEnabled, v -> visualConfig.hitMarkerEnabled = v);

        addSetting(ScreenTab.COMBAT, RowType.TOGGLE, "hitSound", "Звук удара",
                null,
                () -> visualConfig.hitSoundEnabled, v -> visualConfig.hitSoundEnabled = v);
        withParent("hitMarkers");

        addSegmentedSetting(ScreenTab.COMBAT, "hitSoundType", "Тип звука",
                null,
                new String[]{"Ding", "Skeet", "Chime", "Arrow", "Bonk"},
                () -> visualConfig.hitSoundType,
                idx -> visualConfig.hitSoundType = idx);
        withParent("hitMarkers");
        withVisibleCondition(() -> visualConfig.hitSoundEnabled);

        // 2. Вкладка ANIMATIONS
        addCategoryHeader(ScreenTab.ANIMATIONS, "Руки и предметы");
        addSetting(ScreenTab.ANIMATIONS, RowType.TOGGLE, "blockHit", "BlockHit анимация",
                "Показывает блок мечом при удержании ПКМ",
                () -> visualConfig.blockHit, v -> visualConfig.blockHit = v);

        addSetting(ScreenTab.ANIMATIONS, RowType.TOGGLE, "lowShield", "Заниженный щит (Low Shield)",
                "Опускает щит ниже, чтобы не мешал обзору",
                () -> visualConfig.smallShield, v -> visualConfig.smallShield = v);

        addSliderSetting(ScreenTab.ANIMATIONS, "handScale", "Масштаб рук (Hand Scale)",
                "Меняет размер рук и предмета в них",
                () -> visualConfig.handScale, s -> visualConfig.handScale = s,
                0.5f, 1.4f, 0.05f, "x");

        // 3. Вкладка WORLD
        addCategoryHeader(ScreenTab.WORLD, "Свет, туман и огонь");
        addSetting(ScreenTab.WORLD, RowType.TOGGLE, "fullbright", "Fullbright",
                "Убирает темноту в пещерах и ночью",
                () -> visualConfig.fullbright, v -> visualConfig.fullbright = v);

        addSetting(ScreenTab.WORLD, RowType.TOGGLE, "noFog", "No Fog",
                "Отключает туман в мире, воде и лаве",
                () -> visualConfig.noFog, v -> visualConfig.noFog = v);

        addSetting(ScreenTab.WORLD, RowType.TOGGLE, "lowFire", "Low Fire",
                "Опускает огонь ниже, чтобы не мешал обзору",
                () -> visualConfig.lowFireEnabled, v -> visualConfig.lowFireEnabled = v);

        addSliderSetting(ScreenTab.WORLD, "lowFireOffset", "Высота огня",
                null,
                () -> visualConfig.lowFireOffset, off -> visualConfig.lowFireOffset = off,
                -0.60f, -0.05f, 0.05f, "");
        withParent("lowFire");
        withVisibleCondition(() -> visualConfig.lowFireEnabled);

        addCategoryHeader(ScreenTab.WORLD, "Погода и время суток");
        addSetting(ScreenTab.WORLD, RowType.TOGGLE, "clearWeather", "Чистая погода (No Rain)",
                "Отключает дождь, снег и грозу на клиенте",
                () -> visualConfig.clearWeather, v -> visualConfig.clearWeather = v);

        addSetting(ScreenTab.WORLD, RowType.TOGGLE, "timeChanger", "Time Changer",
                "Фиксирует время суток на клиенте",
                () -> visualConfig.timeChangerEnabled, v -> visualConfig.timeChangerEnabled = v);

        addSegmentedSetting(ScreenTab.WORLD, "timePreset", "Время суток",
                null,
                new String[]{"День", "Закат", "Ночь"},
                () -> {
                    long t = visualConfig.customTime;
                    if (t == 6000L) return 0;
                    if (t == 12500L || t == 12000L) return 1;
                    return 2;
                },
                idx -> {
                    long[] times = {6000L, 12500L, 18000L};
                    visualConfig.customTime = times[idx];
                });
        withParent("timeChanger");
        withVisibleCondition(() -> visualConfig.timeChangerEnabled);

        // 4. Вкладка HUD
        addCategoryHeader(ScreenTab.HUD, "Редактор HUD");
        addButtonSetting(ScreenTab.HUD, "hudEditor", "Расположение виджетов",
                "Открывает экран, где можно двигать панели HUD",
                "ОТКРЫТЬ", () -> {
                    if (this.client != null) {
                        this.client.setScreen(new HudEditorScreen(this));
                    }
                });

        addCategoryHeader(ScreenTab.HUD, "Интерфейс и оверлеи");
        addSetting(ScreenTab.HUD, RowType.TOGGLE, "customHotbar", "Кастомный хотбар",
                "Заменяет стандартную панель слотов",
                () -> visualConfig.customHotbar, v -> visualConfig.customHotbar = v);

        addSegmentedSetting(ScreenTab.HUD, "customHotbarStyle", "Режим выбора",
                null,
                new String[]{"Рамка", "Полоска", "Заливка"},
                () -> visualConfig.customHotbarStyle,
                idx -> visualConfig.customHotbarStyle = idx);
        withParent("customHotbar");

        addSliderSetting(ScreenTab.HUD, "customHotbarAnimSpeed", "Плавность",
                null,
                () -> visualConfig.customHotbarAnimSpeed, v -> visualConfig.customHotbarAnimSpeed = v,
                0.0f, 25.0f, 1.0f, "");
        withParent("customHotbar");

        addSliderSetting(ScreenTab.HUD, "customHotbarOpacity", "Прозрачность",
                null,
                () -> visualConfig.customHotbarOpacity, v -> visualConfig.customHotbarOpacity = v,
                0.10f, 1.0f, 0.05f, "");
        withParent("customHotbar");

        addSliderSetting(ScreenTab.HUD, "customHotbarGap", "Отступ слотов",
                null,
                () -> (float) visualConfig.customHotbarGap, v -> visualConfig.customHotbarGap = Math.round(v),
                0.0f, 4.0f, 1.0f, "px");
        withParent("customHotbar");

        addSliderSetting(ScreenTab.HUD, "customHotbarBottomOffset", "Отступ снизу",
                null,
                () -> (float) visualConfig.customHotbarBottomOffset, v -> visualConfig.customHotbarBottomOffset = Math.round(v),
                0.0f, 20.0f, 1.0f, "px");
        withParent("customHotbar");

        addSetting(ScreenTab.HUD, RowType.TOGGLE, "customHotbarNumbers", "Номера 1-9",
                null,
                () -> visualConfig.customHotbarNumbers, v -> visualConfig.customHotbarNumbers = v);
        withParent("customHotbar");

        addSetting(ScreenTab.HUD, RowType.TOGGLE, "customHotbarStatusBars", "Статус-бары",
                null,
                () -> visualConfig.customHotbarStatusBars, v -> visualConfig.customHotbarStatusBars = v);
        withParent("customHotbar");

        addSegmentedSetting(ScreenTab.HUD, "customHotbarStatusLayout", "Расположение статусов",
                null,
                new String[]{"Сверху", "По бокам"},
                () -> visualConfig.customHotbarStatusLayout,
                idx -> visualConfig.customHotbarStatusLayout = idx);
        withParent("customHotbar");
        withVisibleCondition(() -> visualConfig.customHotbarStatusBars);

        addSetting(ScreenTab.HUD, RowType.TOGGLE, "crosshair", "Свой прицел",
                "Заменяет обычный прицел на PvP-прицел",
                () -> visualConfig.customCrosshair, v -> visualConfig.customCrosshair = v);

        addSetting(ScreenTab.HUD, RowType.COLOR, "crosshairColor", "Цвет прицела",
                null,
                () -> visualConfig.crosshairColor, c -> visualConfig.crosshairColor = c,
                () -> visualConfig.crosshairRainbow, r -> visualConfig.crosshairRainbow = r);
        withParent("crosshair");

        addSetting(ScreenTab.HUD, RowType.TOGGLE, "targetHud", "Target HUD",
                "Показывает ХП, имя и дистанцию до цели",
                () -> visualConfig.targetHudEnabled, v -> visualConfig.targetHudEnabled = v);

        addSliderSetting(ScreenTab.HUD, "targetHudScale", "Масштаб",
                null,
                () -> visualConfig.targetHudScale, s -> visualConfig.targetHudScale = s,
                0.25f, 2.0f, 0.05f, "x");
        withParent("targetHud");

        addSetting(ScreenTab.HUD, RowType.TOGGLE, "targetHud3D", "3D Моделька",
                null,
                () -> visualConfig.targetHud3DModel, v -> visualConfig.targetHud3DModel = v);
        withParent("targetHud");

        addSetting(ScreenTab.HUD, RowType.TOGGLE, "watermark", "Watermark HUD",
                "Показывает название клиента, FPS и пинг",
                () -> visualConfig.watermarkEnabled, v -> visualConfig.watermarkEnabled = v);

        addSliderSetting(ScreenTab.HUD, "watermarkScale", "Масштаб",
                null,
                () -> visualConfig.watermarkScale, s -> visualConfig.watermarkScale = s,
                0.25f, 2.0f, 0.05f, "x");
        withParent("watermark");

        addSetting(ScreenTab.HUD, RowType.TOGGLE, "fpsHud", "FPS HUD",
                "Показывает текущий FPS на экране",
                () -> visualConfig.fpsHudEnabled, v -> visualConfig.fpsHudEnabled = v);

        addSliderSetting(ScreenTab.HUD, "fpsHudScale", "Масштаб",
                null,
                () -> visualConfig.fpsHudScale, s -> visualConfig.fpsHudScale = s,
                0.25f, 2.0f, 0.05f, "x");
        withParent("fpsHud");

        addSetting(ScreenTab.HUD, RowType.TOGGLE, "keystrokes", "Keystrokes",
                "Показывает нажатия WASD, ЛКМ, ПКМ и Пробела",
                () -> visualConfig.keystrokesEnabled, v -> visualConfig.keystrokesEnabled = v);

        addSliderSetting(ScreenTab.HUD, "keystrokesScale", "Масштаб",
                null,
                () -> visualConfig.keystrokesScale, s -> visualConfig.keystrokesScale = s,
                0.25f, 2.0f, 0.05f, "x");
        withParent("keystrokes");

        addSetting(ScreenTab.HUD, RowType.TOGGLE, "cpsCounter", "CPS Counter",
                "Считает клики в секунду для ЛКМ и ПКМ",
                () -> visualConfig.cpsCounterEnabled, v -> visualConfig.cpsCounterEnabled = v);

        addSliderSetting(ScreenTab.HUD, "cpsCounterScale", "Масштаб",
                null,
                () -> visualConfig.cpsCounterScale, s -> visualConfig.cpsCounterScale = s,
                0.25f, 2.0f, 0.05f, "x");
        withParent("cpsCounter");

        addSetting(ScreenTab.HUD, RowType.TOGGLE, "armorHud", "Armor HUD",
                "Показывает надетую броню и её прочность",
                () -> visualConfig.armorHudEnabled, v -> visualConfig.armorHudEnabled = v);

        addSliderSetting(ScreenTab.HUD, "armorHudScale", "Масштаб",
                null,
                () -> visualConfig.armorHudScale, s -> visualConfig.armorHudScale = s,
                0.25f, 2.0f, 0.05f, "x");
        withParent("armorHud");

        addSetting(ScreenTab.HUD, RowType.TOGGLE, "potionHud", "Potion HUD",
                "Показывает активные эффекты зелий и время",
                () -> visualConfig.potionHudEnabled, v -> visualConfig.potionHudEnabled = v);

        addSliderSetting(ScreenTab.HUD, "potionHudScale", "Масштаб",
                null,
                () -> visualConfig.potionHudScale, s -> visualConfig.potionHudScale = s,
                0.25f, 2.0f, 0.05f, "x");
        withParent("potionHud");

        // 5. Вкладка THEME
        addCategoryHeader(ScreenTab.THEME, "Оформление и интерфейс");
        addSegmentedSetting(ScreenTab.THEME, "themePreset", "Пресет оформления",
                "Выбор варианта чёрно-белой палитры",
                new String[]{"Obsidian", "Ghost", "Inverted"},
                () -> visualConfig.themePreset,
                idx -> {
                    visualConfig.applyThemePreset(idx);
                    showToast("Тема оформления обновлена!", EclipseColors.BORDER_ACTIVE);
                });

        addSetting(ScreenTab.THEME, RowType.TOGGLE, "customInventory", "Кастомный инвентарь",
                "Перерисовывает инвентарь, сундуки и подсказки в стиле Arkion",
                () -> visualConfig.customInventory, v -> visualConfig.customInventory = v);

        addSetting(ScreenTab.THEME, RowType.TOGGLE, "customInventoryScreen", "Инвентарь",
                null,
                () -> visualConfig.customInventoryScreen, v -> visualConfig.customInventoryScreen = v);
        withParent("customInventory");

        addSetting(ScreenTab.THEME, RowType.TOGGLE, "customInventoryContainers", "Контейнеры",
                null,
                () -> visualConfig.customInventoryContainers, v -> visualConfig.customInventoryContainers = v);
        withParent("customInventory");

        addSetting(ScreenTab.THEME, RowType.TOGGLE, "customInventoryTooltips", "Тултипы",
                null,
                () -> visualConfig.customInventoryTooltips, v -> visualConfig.customInventoryTooltips = v);
        withParent("customInventory");

        addSetting(ScreenTab.THEME, RowType.TOGGLE, "customInventoryAnimation", "Анимация",
                null,
                () -> visualConfig.customInventoryAnimation, v -> visualConfig.customInventoryAnimation = v);
        withParent("customInventory");

        addSliderSetting(ScreenTab.THEME, "customInventoryOpacity", "Прозрачность",
                null,
                () -> visualConfig.customInventoryOpacity, v -> visualConfig.customInventoryOpacity = v,
                0.15f, 1.0f, 0.05f, "");
        withParent("customInventory");

        addSetting(ScreenTab.THEME, RowType.TOGGLE, "checkUpdates", "Проверка обновлений",
                "Ищет новые версии мода на GitHub в фоне",
                () -> visualConfig.checkUpdates, v -> visualConfig.checkUpdates = v);

        repositionSettingRows();
    }

    private void addCategoryHeader(ScreenTab tab, String title) {
        SettingRow r = new SettingRow();
        r.tab = tab;
        r.type = RowType.HEADER;
        r.title = title;
        settingRows.add(r);
        lastAddedRow = r;
    }

    private void addSetting(ScreenTab tab, RowType type, String key, String title, String desc,
                            Supplier<Boolean> getter, Consumer<Boolean> setter) {
        SettingRow r = new SettingRow();
        r.tab = tab;
        r.type = type;
        r.key = key;
        r.title = title;
        r.description = desc;
        r.toggleGetter = getter;
        r.toggleSetter = setter;
        settingRows.add(r);
        lastAddedRow = r;
    }

    private void addSetting(ScreenTab tab, RowType type, String key, String title, String desc,
                            Supplier<Integer> colGetter, Consumer<Integer> colSetter,
                            Supplier<Boolean> rainGetter, Consumer<Boolean> rainSetter) {
        SettingRow r = new SettingRow();
        r.tab = tab;
        r.type = type;
        r.key = key;
        r.title = title;
        r.description = desc;
        r.colorGetter = colGetter;
        r.colorSetter = colSetter;
        r.rainbowGetter = rainGetter;
        r.rainbowSetter = rainSetter;
        settingRows.add(r);
        lastAddedRow = r;
    }

    private void addSliderSetting(ScreenTab tab, String key, String title, String desc,
                                  Supplier<Float> getter, Consumer<Float> setter,
                                  float min, float max, float step, String suffix) {
        SettingRow r = new SettingRow();
        r.tab = tab;
        r.type = RowType.SLIDER;
        r.key = key;
        r.title = title;
        r.description = desc;
        r.sliderGetter = getter;
        r.sliderSetter = setter;
        r.sliderMin = min;
        r.sliderMax = max;
        r.sliderStep = step;
        r.sliderSuffix = suffix;
        settingRows.add(r);
        lastAddedRow = r;
    }

    private void addSegmentedSetting(ScreenTab tab, String key, String title, String desc,
                                     String[] options, Supplier<Integer> getter, Consumer<Integer> setter) {
        SettingRow r = new SettingRow();
        r.tab = tab;
        r.type = RowType.SEGMENTED;
        r.key = key;
        r.title = title;
        r.description = desc;
        r.options = options;
        r.optionGetter = getter;
        r.optionSetter = setter;
        settingRows.add(r);
        lastAddedRow = r;
    }

    private void addButtonSetting(ScreenTab tab, String key, String title, String desc,
                                  String btnText, Runnable action) {
        SettingRow r = new SettingRow();
        r.tab = tab;
        r.type = RowType.BUTTON;
        r.key = key;
        r.title = title;
        r.description = desc;
        r.buttonText = btnText;
        r.buttonAction = action;
        settingRows.add(r);
        lastAddedRow = r;
    }

    private boolean isRowVisible(SettingRow r) {
        return r.visibleCondition == null || Boolean.TRUE.equals(r.visibleCondition.get());
    }

    private boolean hasVisibleChildren(SettingRow parent) {
        if (parent == null || parent.key == null || !Boolean.TRUE.equals(rowHasChildren.get(parent.key))) {
            return false;
        }
        for (SettingRow c : settingRows) {
            if (parent.key.equals(c.parentKey) && isRowVisible(c)) {
                return true;
            }
        }
        return false;
    }

    private int computeAccordionBodyHeight(SettingRow parent) {
        if (parent == null || parent.key == null) return 0;
        int curY = 8;
        int col = 0;
        boolean any = false;
        for (SettingRow c : settingRows) {
            if (!parent.key.equals(c.parentKey) || !isRowVisible(c)) continue;
            any = true;
            if (c.type == RowType.SEGMENTED) {
                if (col != 0) {
                    col = 0;
                    curY += 28;
                }
                curY += 26;
            } else {
                col++;
                if (col >= 2) {
                    col = 0;
                    curY += 28;
                }
            }
        }
        if (!any) return 0;
        if (col != 0) curY += 28;
        return curY + 8;
    }

    private void toggleAccordion(SettingRow parent) {
        if (!hasVisibleChildren(parent)) return;
        boolean cur = Boolean.TRUE.equals(expandedAccordions.get(parent.key));
        expandedAccordions.put(parent.key, !cur);
        clampCurrentScroll();
        repositionSettingRows();
    }

    private void clampCurrentScroll() {
        double max = getMaxScroll();
        double cur = getScroll();
        if (cur > max) {
            setScroll(max);
        }
    }

    private void repositionSettingRows() {
        int listWidth = contentRight - contentLeft - 14;
        int headerH = 24;
        int cardH = 36;
        int startY = contentTop + 6 - (int) getScroll();
        int currentY = startY;

        if (isSearching()) {
            currentY += 26;
            for (SettingRow r : settingRows) {
                if (!matchesSearch(r)) {
                    r.width = 0;
                    r.height = 0;
                    continue;
                }
                r.x = contentLeft + 6;
                r.y = currentY;
                r.width = listWidth;
                r.height = 42;
                r.bodyBottomY = r.y + r.height;
                if (r.type == RowType.SLIDER) {
                    r.sliderTrackW = 110;
                    r.sliderTrackX = r.x + r.width - r.sliderTrackW - 52;
                }
                currentY += 48;
            }
            return;
        }

        for (SettingRow r : settingRows) {
            if (r.tab != currentTab) continue;
            if (r.parentKey != null) continue; // дочерние располагаются внутри родительского аккордеона

            r.x = contentLeft + 6;
            r.y = currentY;
            r.width = listWidth;
            if (r.type == RowType.HEADER) {
                r.height = headerH;
                r.bodyBottomY = r.y + headerH;
                currentY += headerH + 4;
                continue;
            }

            r.height = cardH;
            boolean hasChildren = hasVisibleChildren(r);
            boolean exp = hasChildren && Boolean.TRUE.equals(expandedAccordions.get(r.key));
            float anim = accordionExpandAnims.getOrDefault(r.key, exp ? 1.0f : 0.0f);
            int targetBodyH = (hasChildren && (exp || anim > 0.01f)) ? computeAccordionBodyHeight(r) : 0;
            int bodyH = Math.round(targetBodyH * anim);
            r.bodyBottomY = r.y + cardH + bodyH;

            if (hasChildren) {
                int innerX = r.x + 12;
                int innerW = r.width - 24;
                int colGap = 12;
                int colW = (innerW - colGap) / 2;
                int cy = r.y + cardH + 8;
                int col = 0;
                for (SettingRow c : settingRows) {
                    if (!r.key.equals(c.parentKey)) continue;
                    if (!isRowVisible(c) || bodyH <= 2) {
                        c.width = 0;
                        c.height = 0;
                        c.bodyBottomY = c.y;
                        continue;
                    }
                    if (c.type == RowType.SEGMENTED) {
                        if (col != 0) {
                            col = 0;
                            cy += 28;
                        }
                        c.x = innerX;
                        c.y = cy;
                        c.width = innerW;
                        c.height = 22;
                        c.bodyBottomY = c.y + c.height;
                        cy += 26;
                    } else {
                        c.x = innerX + col * (colW + colGap);
                        c.y = cy;
                        c.width = colW;
                        c.height = 26;
                        c.bodyBottomY = c.y + c.height;
                        if (c.type == RowType.SLIDER) {
                            c.sliderTrackX = c.x;
                            c.sliderTrackW = c.width;
                        }
                        col++;
                        if (col >= 2) {
                            col = 0;
                            cy += 28;
                        }
                    }
                }
            } else if (r.type == RowType.SLIDER) {
                r.sliderTrackW = 110;
                r.sliderTrackX = r.x + r.width - r.sliderTrackW - 52;
            }

            currentY += cardH + bodyH + 6;
        }
    }

    private boolean matchesSearch(SettingRow r) {
        if (!isSearching()) return true;
        if (r.type == RowType.HEADER) return false;
        String q = searchQuery.toLowerCase().trim();
        if (r.title != null && r.title.toLowerCase().contains(q)) return true;
        if (r.description != null && r.description.toLowerCase().contains(q)) return true;
        if (r.tab != null && r.tab.title.toLowerCase().contains(q)) return true;
        if (r.key != null && r.key.toLowerCase().contains(q)) return true;
        return false;
    }

    // =========================================================================
    //  ОТРИСОВКА ЭКРАНА (Render Loop)
    // =========================================================================
    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (context == null) return;
        try {
            float rawOpen = getOpenProgress();
            if (rawOpen <= 0.001f && isClosing) {
                this.close();
                return;
            }
            float openProgress = AnimationUtil.easeOutCubic(rawOpen);

            long now = System.currentTimeMillis();
            this.screenDeltaSec = lastScreenRenderTime > 0 ? (now - lastScreenRenderTime) / 1000.0f : 0.016f;
            this.screenDeltaSec = MathHelper.clamp(this.screenDeltaSec, 0.0f, 0.1f);
            this.lastScreenRenderTime = now;
            this.animationTime += this.screenDeltaSec;

            // Затемнение фона игры
            int bgAlpha = (int) (180 * openProgress);
            context.fill(0, 0, this.width, this.height, (bgAlpha << 24));

            // Обработка кликов мыши на уровне железа (гарантия 100% отклика в любых средах и лоадерах)
            handleHardwareMouse(mouseX, mouseY);

            org.joml.Matrix3x2fStack matrices = context.getMatrices();
            boolean dialogPushed = false;
            if (matrices != null && openProgress < 0.999f) {
                float scale = 0.96f + 0.04f * openProgress;
                float slideY = (1.0f - openProgress) * 10.0f;
                float cx = dialogLeft + dialogWidth * 0.5f;
                float cy = dialogTop + dialogHeight * 0.5f;
                matrices.pushMatrix();
                matrices.translate(cx, cy + slideY);
                matrices.scale(scale, scale);
                matrices.translate(-cx, -cy);
                dialogPushed = true;
            }

            try {
                // 1. Отрисовка главного окна (Dark Obsidian Glassmorphism)
                try {
                    renderMainDialog(context, openProgress);
                } catch (Throwable ignored) {}

                // 2. Сайдбар
                try {
                    renderSidebar(context, openProgress);
                } catch (Throwable ignored) {}

                // 3. Шапка (Header)
                try {
                    renderHeader(context, openProgress);
                } catch (Throwable ignored) {}

                // 4. Контент выбранной вкладки с Scissor Clipping
                try {
                    renderTabContent(context, mouseX, mouseY, openProgress);
                } catch (Throwable ignored) {}

                // 5. Стандартные дочерние виджеты (кнопки вкладок, поля ввода)
                try {
                    super.render(context, mouseX, mouseY, delta);
                } catch (Throwable ignored) {}

                // 6. Скроллбар
                try {
                    renderScrollbar(context, openProgress);
                } catch (Throwable ignored) {}
            } finally {
                if (dialogPushed) {
                    matrices.popMatrix();
                }
            }

            // 7. Модальная палитра выбора цвета (поверх всех слоев)
            if (colorPicker != null && colorPicker.isVisible()) {
                try {
                    colorPicker.render(context, this.client, mouseX, mouseY);
                } catch (Throwable ignored) {}
            }

            // 8. Всплывающее уведомление (Toast)
            try {
                renderToast(context);
            } catch (Throwable ignored) {}

            // 9. Бейдж обновления внизу сайдбара и модальное окно поверх всех слоёв
            try {
                int updBadgeW = updateOverlay.getBadgeWidth(this.textRenderer);
                if (updBadgeW > 0) {
                    int bx = dialogLeft + 8;
                    int bw = sidebarWidth - 16;
                    int bh = 22;
                    int by = dialogTop + dialogHeight - 62;
                    updateOverlay.renderBadge(context, this.textRenderer, bx, by, bw, bh, mouseX, mouseY);
                }
                updateOverlay.renderModal(context, this.textRenderer, this.width, this.height, mouseX, mouseY);
            } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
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

    private void renderMainDialog(DrawContext context, float alpha) {
        ClickGuiUiHelper.Palette p = resolveGlassPalette();
        int left = dialogLeft + 1;
        int top = dialogTop + 1;
        int right = dialogLeft + dialogWidth - 1;
        int bottom = dialogTop + dialogHeight - 1;

        context.fill(left, top, right, bottom,
                RenderUtils.multiplyAlpha(p.darkTheme ? 0xE80E1014 : 0xEEF0F3F7, alpha));

        float charH = Math.max(10.0f, dialogHeight - 2.0f);
        float charW = charH * ArkionCharacterRenderer.ASPECT;
        float contentCenterX = dialogLeft + sidebarWidth + (dialogWidth - sidebarWidth) * 0.5f;
        float charX = contentCenterX - charW * 0.54f;
        float charAlpha = (p.darkTheme ? 0.72f : 0.24f) * alpha;
        context.enableScissor(left, top, right, bottom);
        ArkionCharacterRenderer.render(context, charX, top, charW, charH, charAlpha, true, true);
        RenderUtils.drawMenuFrostParticles(context, dialogLeft, dialogTop, dialogWidth, dialogHeight, alpha);
        context.disableScissor();

        if (p.darkTheme) {
            context.fill(left, top, right, bottom, RenderUtils.multiplyAlpha(0x300A0C10, alpha));
        }
        RenderUtils.drawBorder(context, dialogLeft, dialogTop, dialogWidth, dialogHeight,
                RenderUtils.multiplyAlpha(p.border, alpha));
        RenderUtils.drawFrostRim(context, dialogLeft, dialogTop, dialogWidth,
                RenderUtils.multiplyAlpha(p.darkTheme ? 0xD8E8F1FC : 0xDCE8EEF6, alpha));
        RenderUtils.drawCornerTicks(context, dialogLeft, dialogTop, dialogWidth, dialogHeight, 8,
                RenderUtils.multiplyAlpha(p.borderActive, alpha));
    }

    private void renderSidebar(DrawContext context, float alpha) {
        ClickGuiUiHelper.Palette p = resolveGlassPalette();
        int sidebarBg = RenderUtils.multiplyAlpha(p.sidebarBg, alpha);
        context.fill(dialogLeft + 1, dialogTop + 39, dialogLeft + sidebarWidth, dialogTop + dialogHeight - 1, sidebarBg);

        int dividerCol = RenderUtils.multiplyAlpha(p.border, alpha);
        context.fill(dialogLeft + sidebarWidth, dialogTop + 39, dialogLeft + sidebarWidth + 1, dialogTop + dialogHeight - 1, dividerCol);

        int targetY = dialogTop + 48;
        for (int i = 0; i < ScreenTab.values().length; i++) {
            if (ScreenTab.values()[i] == currentTab) {
                targetY = dialogTop + 48 + i * 33;
                break;
            }
        }
        animatedTabY = MathHelper.lerp(0.2f, animatedTabY, (float) targetY);

        context.fill(dialogLeft + 8, (int) animatedTabY, dialogLeft + sidebarWidth - 6, (int) animatedTabY + 28,
                RenderUtils.multiplyAlpha(p.cardHeaderBg, alpha));
        context.fill(dialogLeft + 8, (int) animatedTabY + 3, dialogLeft + 10, (int) animatedTabY + 25,
                RenderUtils.multiplyAlpha(p.accentBg, alpha));
    }

    private void renderHeader(DrawContext context, float alpha) {
        try {
            ClickGuiUiHelper.Palette p = resolveGlassPalette();
            int headerPlateBg = RenderUtils.multiplyAlpha(p.headerBarBg, alpha);
            RenderUtils.drawFlatCard(context, dialogLeft + 1, dialogTop + 1, dialogWidth - 2, 37, headerPlateBg, 0x00000000);
            RenderUtils.drawFrostEdgeDust(context, dialogLeft, dialogTop, dialogWidth, 38, alpha);

            int badgeSize = 22;
            int badgeX = dialogLeft + 12;
            int badgeY = dialogTop + 8;
            EclipseTheme.drawEclipseBadge(context, badgeX, badgeY, badgeSize, alpha, this.animationTime);

            int textX = badgeX + badgeSize + 8;
            MutableText logoText = Text.literal("ARKION").formatted(Formatting.BOLD);
            ClickGuiUiHelper.drawText(context, this.textRenderer, logoText, textX, dialogTop + 10,
                    RenderUtils.multiplyAlpha(p.textPrimary, alpha));

            int eclipseWidth = this.textRenderer != null ? ArkionFont.width(this.textRenderer, logoText) : 48;
            ClickGuiUiHelper.drawText(context, this.textRenderer, Text.literal("1.21.11"),
                    textX + eclipseWidth + 6, dialogTop + 10, RenderUtils.multiplyAlpha(p.textSecondary, alpha));

            int subY = dialogTop + 22;
            ClickGuiUiHelper.drawText(context, this.textRenderer, "by alone.vendetta", textX, subY,
                    RenderUtils.multiplyAlpha(p.textSecondary, alpha));

            context.fill(dialogLeft + 1, dialogTop + 38, dialogLeft + dialogWidth - 1, dialogTop + 39,
                    RenderUtils.multiplyAlpha(p.border, alpha));

            int fps = this.client != null ? this.client.getCurrentFps() : 60;
            int metricsX = dialogLeft + sidebarWidth + 205;
            ClickGuiUiHelper.drawText(context, this.textRenderer, "• ",
                    metricsX, dialogTop + 16, RenderUtils.multiplyAlpha(p.textPrimary, alpha));
            int dotW = this.textRenderer != null ? ArkionFont.width(this.textRenderer, "• ") : 6;
            ClickGuiUiHelper.drawText(context, this.textRenderer, fps + " FPS",
                    metricsX + dotW, dialogTop + 16, RenderUtils.multiplyAlpha(p.textSecondary, alpha));
        } catch (Throwable ignored) {}
    }

    private void renderTabContent(DrawContext context, int mouseX, int mouseY, float alpha) {
        // Scissor Clipping для отсечения выходящих за границы элементов
        context.enableScissor(contentLeft, contentTop, contentRight, contentBottom);

        if (isSearching()) {
            renderSearchTab(context, mouseX, mouseY, alpha);
        } else if (currentTab == ScreenTab.PREFIXES) {
            renderPrefixTab(context, mouseX, mouseY, alpha);
        } else {
            renderSettingsTab(context, mouseX, mouseY, alpha);
        }

        context.disableScissor();
    }

    private void renderPrefixTab(DrawContext context, int mouseX, int mouseY, float alpha) {
        repositionPrefixCards();
        int listWidth = contentRight - contentLeft - 14;
        int cardH = 52;
        int startY = contentTop + 4 - (int) getScroll();

        int activeIdx = DonorPrefixClientMod.getInstance() != null ? DonorPrefixClientMod.getInstance().getCurrentPrefixIndex() : 0;
        int secsUntil = DonorPrefixClientMod.getInstance() != null ? DonorPrefixClientMod.getInstance().getSecondsUntilNext() : -1;

        for (int i = 0; i < prefixCards.size(); i++) {
            PrefixCard card = prefixCards.get(i);
            int cardY = startY + i * (cardH + 6);

            // Видимость карточки в viewport
            if (cardY + cardH < contentTop || cardY > contentBottom) {
                setCardWidgetsVisible(card, false);
                continue;
            }
            setCardWidgetsVisible(card, true);

            boolean isActive = (i == activeIdx && config.enabled);
            ClickGuiUiHelper.Palette p = resolveGlassPalette();
            int cardBg = RenderUtils.multiplyAlpha(p.cardHeaderBg, alpha);
            int cardBorder = isActive ? RenderUtils.multiplyAlpha(p.borderActive, alpha) : RenderUtils.multiplyAlpha(p.border, alpha);

            // Плоская карточка префикса
            RenderUtils.drawFlatCard(context, contentLeft + 6, cardY, listWidth, cardH, cardBg, cardBorder);

            // Номер позиции в очереди
            String numStr = "#" + (i + 1);
            RenderUtils.drawTextWithShadow(context, this.textRenderer, Text.literal(numStr),
                    contentLeft + 12, cardY + 7, RenderUtils.multiplyAlpha(EclipseColors.TEXT_SECONDARY, alpha));

            // Статус карточки (АКТИВЕН / СЛЕДУЮЩИЙ)
            if (isActive) {
                String actStr = "● АКТИВЕН [Смена: " + (secsUntil > 0 ? secsUntil + "с" : "...") + "]";
                RenderUtils.drawTextWithShadow(context, this.textRenderer, Text.literal(actStr),
                        contentLeft + 36, cardY + 7, RenderUtils.multiplyAlpha(EclipseColors.TEXT_PRIMARY, alpha));
            } else if (i == (activeIdx + 1) % Math.max(1, config.prefixes.size()) && config.enabled) {
                RenderUtils.drawTextWithShadow(context, this.textRenderer, Text.literal("○ Следующий в очереди"),
                        contentLeft + 36, cardY + 7, RenderUtils.multiplyAlpha(EclipseColors.TEXT_SECONDARY, alpha));
            }

            // Живой предпросмотр префикса (цветной рендер HEX и &-кодов сохранён!)
            String curText = card.field != null ? card.field.getText() : card.initialText;
            if (!curText.equals(card.lastPreviewRaw) || card.cachedPreview == null) {
                card.lastPreviewRaw = curText;
                card.cachedPreview = ColorFormatter.format(curText, true);
            }
            int prevX = contentLeft + 195;
            int prevY = cardY + 7;
            RenderUtils.drawTextWithShadow(context, this.textRenderer, card.cachedPreview, prevX, prevY, RenderUtils.multiplyAlpha(0xFFFFFFFF, alpha));
        }

        // Блок "Параметры ротации"
        int addY = startY + prefixCards.size() * (cardH + 6) + 4;
        int settingsY = addY + 34;

        if (settingsY + 100 >= contentTop && settingsY <= contentBottom) {
            ClickGuiUiHelper.Palette p = resolveGlassPalette();
            RenderUtils.drawFlatCard(context, contentLeft + 6, settingsY, listWidth, 106,
                    RenderUtils.multiplyAlpha(p.cardHeaderBg, alpha), RenderUtils.multiplyAlpha(p.border, alpha));

            RenderUtils.drawTextWithShadow(context, this.textRenderer, Text.literal("Параметры ротации").formatted(Formatting.BOLD),
                    contentLeft + 14, settingsY + 7, RenderUtils.multiplyAlpha(EclipseColors.TEXT_PRIMARY, alpha));

            RenderUtils.drawTextWithShadow(context, this.textRenderer, Text.literal("Кулдаун:"),
                    contentLeft + 14, settingsY + 25, RenderUtils.multiplyAlpha(EclipseColors.TEXT_SECONDARY, alpha));

            RenderUtils.drawTextWithShadow(context, this.textRenderer, Text.literal("Шаблон:"),
                    contentLeft + 14, settingsY + 50, RenderUtils.multiplyAlpha(EclipseColors.TEXT_SECONDARY, alpha));
        }
    }

    private void setCardWidgetsVisible(PrefixCard card, boolean visible) {
        if (card.field != null) card.field.setVisible(visible);
        if (card.upButton != null) card.upButton.visible = visible;
        if (card.downButton != null) card.downButton.visible = visible;
        if (card.testButton != null) card.testButton.visible = visible;
        if (card.deleteButton != null) card.deleteButton.visible = visible;
    }

    private void renderSettingsTab(DrawContext context, int mouseX, int mouseY, float alpha) {
        ClickGuiUiHelper.Palette p = resolveGlassPalette();

        // Анимируем раскрытия и зажимаем скролл динамически
        for (SettingRow r : settingRows) {
            if (r.tab != currentTab || r.parentKey != null || r.type == RowType.HEADER) continue;
            if (!hasVisibleChildren(r)) continue;
            boolean exp = Boolean.TRUE.equals(expandedAccordions.get(r.key));
            float curAnim = accordionExpandAnims.getOrDefault(r.key, 0.0f);
            float nextAnim = AnimationUtil.deltaLerp(curAnim, exp ? 1.0f : 0.0f, 16.0f, screenDeltaSec);
            if (Math.abs(nextAnim - (exp ? 1.0f : 0.0f)) < 0.005f) nextAnim = exp ? 1.0f : 0.0f;
            accordionExpandAnims.put(r.key, nextAnim);
        }
        clampCurrentScroll();
        repositionSettingRows();

        for (SettingRow r : settingRows) {
            if (r.tab != currentTab || r.parentKey != null) continue;
            if (r.bodyBottomY < contentTop || r.y > contentBottom) continue;

            if (r.type == RowType.HEADER) {
                context.fill(r.x + 2, r.y + 8, r.x + 5, r.y + 18, RenderUtils.multiplyAlpha(p.accentBg, alpha));
                String titleText = r.title.toUpperCase();
                ClickGuiUiHelper.drawText(context, this.textRenderer, Text.literal(titleText).formatted(Formatting.BOLD),
                        r.x + 12, r.y + 9, RenderUtils.multiplyAlpha(p.textPrimary, alpha));

                int titleW = ArkionFont.width(this.textRenderer, titleText);
                int lineStart = r.x + 18 + titleW;
                int lineEnd = r.x + r.width - 8;
                if (lineEnd > lineStart) {
                    context.fill(lineStart, r.y + 13, lineEnd, r.y + 14, RenderUtils.multiplyAlpha(p.border, alpha));
                }
                continue;
            }

            boolean hasChildren = hasVisibleChildren(r);
            boolean exp = hasChildren && Boolean.TRUE.equals(expandedAccordions.get(r.key));
            float expAnim = accordionExpandAnims.getOrDefault(r.key, exp ? 1.0f : 0.0f);
            int bodyH = Math.max(0, r.bodyBottomY - (r.y + r.height));
            int totalH = r.height + bodyH;
            boolean headerHover = mouseX >= r.x && mouseX <= r.x + r.width && mouseY >= r.y && mouseY <= r.y + r.height;
            boolean activeMod = (r.type != RowType.TOGGLE || r.toggleGetter == null || Boolean.TRUE.equals(r.toggleGetter.get()));

            float rowHoverAnim = rowHoverAnimMap.getOrDefault(r.key, 0.0f);
            rowHoverAnim = AnimationUtil.deltaLerp(rowHoverAnim, headerHover ? 1.0f : 0.0f, 16.0f, screenDeltaSec);
            rowHoverAnimMap.put(r.key, rowHoverAnim);

            float actAnim = r.type == RowType.TOGGLE
                    ? mainToggleAnimMap.getOrDefault(r.key, activeMod ? 1.0f : 0.0f)
                    : 0.0f;
            if (r.type == RowType.TOGGLE) {
                actAnim = AnimationUtil.deltaLerp(actAnim, activeMod ? 1.0f : 0.0f, 16.0f, screenDeltaSec);
                mainToggleAnimMap.put(r.key, actAnim);
            }

            int headerBg = RenderUtils.multiplyAlpha(ClickGuiUiHelper.lerpBetween(p.cardHeaderBg, p.cardHeaderHoverBg, rowHoverAnim), alpha);
            float borderMix = Math.max(Math.max(rowHoverAnim, expAnim), actAnim);
            int cardBorder = RenderUtils.multiplyAlpha(ClickGuiUiHelper.lerpBetween(p.border, p.borderActive, borderMix), alpha);

            context.fill(r.x + 1, r.y + 1, r.x + r.width - 1, r.y + r.height, headerBg);

            int rightReserved = hasChildren ? 64 : (r.type == RowType.SEGMENTED ? (r.options != null ? r.options.length * 58 + 16 : 120) : (r.type == RowType.SLIDER ? 170 : 54));
            int maxTextW = Math.max(60, r.width - rightReserved - 16);
            int textY = r.y + (r.description != null ? 7 : 14);
            int inactiveTitle = ClickGuiUiHelper.lerpBetween(p.textSecondary, p.textPrimary, 0.45f);
            int titleCol = RenderUtils.multiplyAlpha(
                    r.type == RowType.TOGGLE
                            ? ClickGuiUiHelper.lerpBetween(inactiveTitle, p.textPrimary, Math.max(actAnim, rowHoverAnim * 0.5f))
                            : p.textPrimary,
                    alpha);
            ClickGuiUiHelper.drawText(context, this.textRenderer, ClickGuiUiHelper.trimToWidth(this.textRenderer, r.title, maxTextW),
                    r.x + 10, textY, titleCol);

            if (r.description != null) {
                ClickGuiUiHelper.drawText(context, this.textRenderer, ClickGuiUiHelper.trimToWidth(this.textRenderer, r.description, maxTextW),
                        r.x + 10, textY + 13, RenderUtils.multiplyAlpha(p.textSecondary, alpha));
            }

            if (hasChildren) {
                String arrow = exp ? "▾" : "▸";
                int arrowCol = RenderUtils.multiplyAlpha(ClickGuiUiHelper.lerpBetween(p.textSecondary, p.textPrimary, Math.max(rowHoverAnim, expAnim)), alpha);
                ClickGuiUiHelper.drawText(context, this.textRenderer, arrow, r.x + r.width - 52, r.y + 14, arrowCol);
            }

            int ctrlY = r.y + (r.height - 16) / 2;
            renderSettingControl(context, p, r, ctrlY, false, alpha, mouseX, mouseY);

            if (bodyH > 2) {
                int bodyTop = r.y + r.height;
                int bodyBot = r.bodyBottomY - 1;
                context.fill(r.x + 1, bodyTop - 1, r.x + r.width - 1, bodyTop, RenderUtils.multiplyAlpha(p.innerDivider, alpha));
                context.fill(r.x + 1, bodyTop, r.x + r.width - 1, bodyBot, RenderUtils.multiplyAlpha(p.cardBodyBg, alpha));

                int scTop = Math.max(contentTop, bodyTop);
                int scBot = Math.min(contentBottom, bodyBot);
                if (scBot > scTop) {
                    context.enableScissor(r.x + 1, scTop, r.x + r.width - 1, scBot);
                    boolean dimmed = !activeMod;
                    for (SettingRow c : settingRows) {
                        if (!r.key.equals(c.parentKey) || c.width <= 0 || c.height <= 0) continue;
                        renderAccordionChildCell(context, p, c, dimmed, mouseX, mouseY);
                    }
                    context.disableScissor();
                }
            }

            RenderUtils.drawBorder(context, r.x, r.y, r.width, totalH, cardBorder);
            if (borderMix > 0.25f) {
                int tickCol = RenderUtils.multiplyAlpha(p.borderActive, alpha * borderMix);
                RenderUtils.drawCornerTicks(context, r.x, r.y, r.width, totalH, 4, tickCol);
            }
            if (expAnim > 0.2f || activeMod) {
                RenderUtils.drawFrostRim(context, r.x, r.y, r.width,
                        RenderUtils.multiplyAlpha(p.darkTheme ? 0xB8E0EBF8 : 0xCCFFFFFF, alpha * (activeMod ? 0.65f : 0.45f)), true);
                RenderUtils.drawFrostEdgeDust(context, r.x, r.y, r.width, r.height, alpha * 0.65f);
            }
        }
    }

    private void renderAccordionChildCell(DrawContext context, ClickGuiUiHelper.Palette p, SettingRow c, boolean dimmed, int mouseX, int mouseY) {
        boolean hov = mouseX >= c.x && mouseX <= c.x + c.width && mouseY >= c.y && mouseY <= c.y + c.height;
        float hovAnim = rowHoverAnimMap.getOrDefault(c.key, 0.0f);
        hovAnim = AnimationUtil.deltaLerp(hovAnim, hov ? 1.0f : 0.0f, 16.0f, screenDeltaSec);
        rowHoverAnimMap.put(c.key, hovAnim);

        switch (c.type) {
            case TOGGLE -> {
                boolean on = c.toggleGetter != null && Boolean.TRUE.equals(c.toggleGetter.get());
                float tAnim = toggleAnimMap.getOrDefault(c.key, on ? 1.0f : 0.0f);
                tAnim = AnimationUtil.deltaLerp(tAnim, on ? 1.0f : 0.0f, 18.0f, screenDeltaSec);
                toggleAnimMap.put(c.key, tAnim);

                int baseCol = ClickGuiUiHelper.lerpBetween(p.textSecondary, p.textPrimary, 0.72f);
                int labelCol = dimmed ? p.textMuted : ClickGuiUiHelper.lerpBetween(baseCol, p.textPrimary, hovAnim);
                ClickGuiUiHelper.drawText(context, this.textRenderer, ClickGuiUiHelper.trimToWidth(this.textRenderer, c.title, c.width - 28),
                        c.x, c.y + 8, labelCol);
                ClickGuiUiHelper.drawMiniToggle(context, p, c.x + c.width - 22, c.y + 6, tAnim, dimmed);
            }
            case SLIDER -> {
                float val = c.sliderGetter != null ? c.sliderGetter.get() : 0f;
                float targetPct = c.sliderMax > c.sliderMin ? (val - c.sliderMin) / (c.sliderMax - c.sliderMin) : 0f;
                float smoothPct = sliderAnimMap.getOrDefault(c.key, targetPct);
                smoothPct = AnimationUtil.deltaLerp(smoothPct, targetPct, 20.0f, screenDeltaSec);
                sliderAnimMap.put(c.key, smoothPct);

                Text valText = getCachedSettingSliderText(c, val);
                String label = ClickGuiUiHelper.trimToWidth(this.textRenderer, c.title, c.width - ArkionFont.width(this.textRenderer, valText) - 6);
                ClickGuiUiHelper.drawCompactSliderCell(context, this.textRenderer, p, c.x, c.y, c.width, label, valText, smoothPct, dimmed, hovAnim);
            }
            case SEGMENTED -> {
                if (c.options != null && c.options.length > 0) {
                    int sel = c.optionGetter != null ? c.optionGetter.get() : 0;
                    ClickGuiUiHelper.drawSegmentedBar(context, this.textRenderer, p, c.x, c.y + 2, c.width,
                            c.title, c.options, sel, dimmed, mouseX, mouseY);
                }
            }
            case COLOR -> {
                int col = c.colorGetter != null ? c.colorGetter.get() : 0xFFFFFFFF;
                boolean rain = c.rainbowGetter != null && c.rainbowGetter.get();
                int baseCol = ClickGuiUiHelper.lerpBetween(p.textSecondary, p.textPrimary, 0.72f);
                int labelCol = dimmed ? p.textMuted : ClickGuiUiHelper.lerpBetween(baseCol, p.textPrimary, hovAnim);
                ClickGuiUiHelper.drawText(context, this.textRenderer, ClickGuiUiHelper.trimToWidth(this.textRenderer, c.title, c.width - 24),
                        c.x, c.y + 8, labelCol);
                int swatchX = c.x + c.width - 20;
                int swatchY = c.y + 6;
                if (rain) {
                    RenderUtils.drawHueBar(context, swatchX, swatchY, 20, 12);
                } else {
                    RenderUtils.drawFlatCard(context, swatchX, swatchY, 20, 12, col | 0xFF000000, dimmed ? p.border : p.borderActive);
                }
            }
            default -> {}
        }
    }

    private Text getCachedSettingSliderText(SettingRow r, float val) {
        if (Float.compare(r.lastSliderVal, val) != 0 || r.cachedSliderText == null) {
            r.lastSliderVal = val;
            r.cachedSliderText = Text.literal(ClickGuiUiHelper.formatSettingValue(
                    r.title, val, r.sliderMin, r.sliderMax, r.sliderStep, r.sliderSuffix));
        }
        return r.cachedSliderText;
    }

    private void renderSearchTab(DrawContext context, int mouseX, int mouseY, float alpha) {
        repositionSettingRows();
        hidePrefixTabWidgets();
        ClickGuiUiHelper.Palette p = resolveGlassPalette();

        int matchCount = 0;
        for (SettingRow r : settingRows) {
            if (matchesSearch(r)) matchCount++;
        }

        int startY = contentTop + 6 - (int) getScroll();

        if (startY + 20 >= contentTop && startY <= contentBottom) {
            String queryDisplay = searchQuery.length() > 22 ? searchQuery.substring(0, 20) + "..." : searchQuery;
            String headerTitle = "ПОИСК: \"" + queryDisplay + "\"";
            ClickGuiUiHelper.drawText(context, this.textRenderer, Text.literal(headerTitle).formatted(Formatting.BOLD),
                    contentLeft + 8, startY + 2, RenderUtils.multiplyAlpha(p.textPrimary, alpha));

            String countText = "Найдено: " + matchCount;
            int countW = ArkionFont.width(this.textRenderer, countText);
            ClickGuiUiHelper.drawText(context, this.textRenderer, countText,
                    contentRight - countW - 14, startY + 2, RenderUtils.multiplyAlpha(p.textSecondary, alpha));

            context.fill(contentLeft + 6, startY + 18, contentRight - 8, startY + 19, RenderUtils.multiplyAlpha(p.border, alpha));
        }

        if (matchCount == 0) {
            int emptyY = contentTop + (contentBottom - contentTop) / 2 - 20;
            String noMatch = "Модули по запросу \"" + searchQuery + "\" не найдены";
            String tip = "Попробуйте: туман, hud, fps, хотбар, инвентарь";
            ClickGuiUiHelper.drawCenteredText(context, this.textRenderer, noMatch,
                    contentLeft + (contentRight - contentLeft) / 2, emptyY, RenderUtils.multiplyAlpha(p.textPrimary, alpha));
            ClickGuiUiHelper.drawCenteredText(context, this.textRenderer, tip,
                    contentLeft + (contentRight - contentLeft) / 2, emptyY + 16, RenderUtils.multiplyAlpha(p.textSecondary, alpha));
            return;
        }

        for (SettingRow r : settingRows) {
            if (!matchesSearch(r)) continue;
            if (r.y + r.height < contentTop || r.y > contentBottom) continue;

            boolean hovered = mouseX >= r.x && mouseX <= r.x + r.width && mouseY >= r.y && mouseY <= r.y + r.height;
            int rowBg = RenderUtils.multiplyAlpha(hovered ? p.cardHeaderHoverBg : p.cardHeaderBg, alpha);
            int rowBorder = RenderUtils.multiplyAlpha(hovered ? p.borderActive : p.border, alpha);
            RenderUtils.drawFlatCard(context, r.x, r.y, r.width, r.height, rowBg, rowBorder);

            String tabTag = "[" + r.tab.title.toUpperCase() + "]";
            int tagW = this.textRenderer.getWidth(tabTag);
            ClickGuiUiHelper.drawText(context, this.textRenderer, tabTag,
                    r.x + 12, r.y + (r.description != null ? 8 : 16), RenderUtils.multiplyAlpha(p.textSecondary, alpha));

            ClickGuiUiHelper.drawText(context, this.textRenderer, Text.literal(r.title).formatted(Formatting.BOLD),
                    r.x + 18 + tagW, r.y + (r.description != null ? 8 : 16), RenderUtils.multiplyAlpha(p.textPrimary, alpha));

            if (r.description != null && !r.description.isEmpty()) {
                ClickGuiUiHelper.drawText(context, this.textRenderer, r.description,
                        r.x + 12, r.y + 23, RenderUtils.multiplyAlpha(p.textSecondary, alpha));
            }

            int ctrlY = r.y + (r.height - 16) / 2;
            renderSettingControl(context, p, r, ctrlY, false, alpha, mouseX, mouseY);
        }
    }

    private void renderSettingControl(
            DrawContext context, ClickGuiUiHelper.Palette p, SettingRow r,
            int ctrlY, boolean dimmed, float alpha, int mouseX, int mouseY
    ) {
        int ctrlX = r.x + r.width - 38;

        switch (r.type) {
            case TOGGLE -> {
                boolean act = r.toggleGetter != null && r.toggleGetter.get();
                float prog = toggleAnimMap.getOrDefault(r.key, act ? 1f : 0f);
                prog = AnimationUtil.deltaLerp(prog, act ? 1f : 0f, 14.0f, screenDeltaSec);
                toggleAnimMap.put(r.key, prog);
                ClickGuiUiHelper.drawMainToggle(context, p, ctrlX, ctrlY, prog);
            }
            case SLIDER -> {
                float val = r.sliderGetter != null ? r.sliderGetter.get() : 0f;
                float targetNorm = r.sliderMax > r.sliderMin ? (val - r.sliderMin) / (r.sliderMax - r.sliderMin) : 0f;
                float smoothNorm = sliderAnimMap.getOrDefault(r.key, targetNorm);
                smoothNorm = AnimationUtil.deltaLerp(smoothNorm, targetNorm, 16.0f, screenDeltaSec);
                sliderAnimMap.put(r.key, smoothNorm);

                int sliderW = 110;
                int sliderX = r.x + r.width - sliderW - 52;
                int sliderY = r.y + r.height / 2 - 1;
                r.sliderTrackX = sliderX;
                r.sliderTrackW = sliderW;

                context.fill(sliderX, sliderY, sliderX + sliderW, sliderY + 2, p.trackBg);
                int fillW = Math.round(sliderW * MathHelper.clamp(smoothNorm, 0f, 1f));
                if (fillW > 0) {
                    context.fill(sliderX, sliderY, sliderX + fillW, sliderY + 2, p.accentBg);
                }
                int knobX = MathHelper.clamp(sliderX + fillW - 2, sliderX, sliderX + sliderW - 4);
                context.fill(knobX, sliderY - 3, knobX + 4, sliderY + 5, p.accentBg);

                Text valText = getCachedSettingSliderText(r, val);
                ClickGuiUiHelper.drawText(context, this.textRenderer, valText,
                        r.x + r.width - 46, r.y + (r.height - 8) / 2, RenderUtils.multiplyAlpha(p.textPrimary, alpha));
            }
            case COLOR -> {
                int col = r.colorGetter != null ? r.colorGetter.get() : 0xFFFFFFFF;
                boolean rain = r.rainbowGetter != null && r.rainbowGetter.get();
                int swatchW = 34;
                int swatchH = 16;
                int swatchX = r.x + r.width - swatchW - 10;

                if (rain) {
                    RenderUtils.drawHueBar(context, swatchX, ctrlY, swatchW, swatchH);
                } else {
                    RenderUtils.drawFlatCard(context, swatchX, ctrlY, swatchW, swatchH, col | 0xFF000000, p.borderActive);
                }
            }
            case SEGMENTED -> {
                if (r.options != null && r.options.length > 0) {
                    int sel = r.optionGetter != null ? r.optionGetter.get() : 0;
                    int segW = 54;
                    int totalW = r.options.length * (segW + 2);
                    int startSegX = r.x + r.width - totalW - 10;

                    for (int s = 0; s < r.options.length; s++) {
                        int sx = startSegX + s * (segW + 2);
                        boolean isSel = (s == sel);
                        int sBg = RenderUtils.multiplyAlpha(isSel ? p.accentBg : p.segBg, alpha);
                        int sBorder = RenderUtils.multiplyAlpha(isSel ? p.borderActive : p.border, alpha);
                        int sText = isSel ? p.textOnAccent : p.textSecondary;

                        RenderUtils.drawFlatCard(context, sx, ctrlY, segW, 16, sBg, sBorder);
                        if (isSel) {
                            ArkionFont.draw(context, this.textRenderer, r.options[s],
                                    sx + (segW - ArkionFont.width(this.textRenderer, r.options[s])) / 2, ctrlY + 4, sText, false);
                        } else {
                            ClickGuiUiHelper.drawCenteredText(context, this.textRenderer, r.options[s],
                                    sx + segW / 2, ctrlY + 4, sText);
                        }
                    }
                }
            }
            case BUTTON -> {
                int btnW = 68;
                int btnX = r.x + r.width - btnW - 10;
                RenderUtils.drawFlatCard(context, btnX, ctrlY, btnW, 16,
                        RenderUtils.multiplyAlpha(p.cardBodyBg, alpha),
                        RenderUtils.multiplyAlpha(p.borderActive, alpha));
                ClickGuiUiHelper.drawCenteredText(context, this.textRenderer,
                        Text.literal(r.buttonText != null ? r.buttonText : "ОТКРЫТЬ").formatted(Formatting.BOLD),
                        btnX + btnW / 2, ctrlY + 4, p.textPrimary);
            }
            default -> {}
        }
    }

    private void renderScrollbar(DrawContext context, float alpha) {
        if (!hasScrollbar()) return;
        ClickGuiUiHelper.Palette p = ClickGuiUiHelper.resolvePalette();

        double maxScroll = getMaxScroll();
        int trackH = contentBottom - contentTop;
        int trackX = contentRight - 4;
        int trackY = contentTop;

        context.fill(trackX, trackY, trackX + 3, trackY + trackH, RenderUtils.multiplyAlpha(p.trackBg, alpha));

        int thumbH = Math.max(22, (int) ((double) trackH / (trackH + maxScroll) * trackH));
        int thumbY = trackY + (int) ((getScroll() / maxScroll) * (trackH - thumbH));

        context.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, RenderUtils.multiplyAlpha(p.textSecondary, alpha));
    }

    private void renderToast(DrawContext context) {
        if (toastText == null) return;
        long remaining = toastExpireTime - System.currentTimeMillis();
        if (remaining <= 0) {
            toastText = null;
            return;
        }

        long elapsed = TOAST_DURATION_MS - remaining;
        float enterProgress = MathHelper.clamp(elapsed / 260.0f, 0.0f, 1.0f);
        float exitProgress = MathHelper.clamp(remaining / 240.0f, 0.0f, 1.0f);
        float toastAlpha = Math.min(enterProgress, exitProgress);

        float easedSlide = AnimationUtil.easeOutBack(enterProgress);
        int toastW = this.textRenderer.getWidth(toastText) + 32;
        int toastH = 22;
        int toastX = (this.width - toastW) / 2;
        int targetY = dialogTop + dialogHeight - toastH - 12;
        int startToastY = targetY + 14;
        int toastY = Math.round(startToastY + (targetY - startToastY) * easedSlide);

        RenderUtils.drawFlatCard(context, toastX, toastY, toastW, toastH,
                RenderUtils.multiplyAlpha(EclipseColors.BG_CARD, toastAlpha),
                RenderUtils.multiplyAlpha(EclipseColors.BORDER_ACTIVE, toastAlpha));

        RenderUtils.drawCenteredTextWithShadow(context, this.textRenderer, toastText, toastX + toastW / 2, toastY + 7,
                RenderUtils.multiplyAlpha(EclipseColors.TEXT_PRIMARY, toastAlpha));
    }

    public void showToast(String message, int color) {
        this.toastText = Text.literal(message);
        this.toastColor = color;
        this.toastExpireTime = System.currentTimeMillis() + TOAST_DURATION_MS;
    }

    // =========================================================================
    //  ИНПУТЫ И МЫШЬ (Mouse & Keyboard Handling)
    // =========================================================================
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        try {
            if (colorPicker.isVisible()) {
                return true;
            }
            if (hasScrollbar()) {
                setScroll(getScroll() - verticalAmount * 24.0);
                if (isSearching()) {
                    repositionSettingRows();
                } else if (currentTab == ScreenTab.PREFIXES) {
                    repositionPrefixCards();
                } else {
                    repositionSettingRows();
                }
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean isMouseOver(net.minecraft.client.gui.widget.ClickableWidget widget, double mouseX, double mouseY) {
        if (widget == null || !widget.visible) return false;
        return mouseX >= widget.getX() && mouseX <= widget.getX() + widget.getWidth()
                && mouseY >= widget.getY() && mouseY <= widget.getY() + widget.getHeight();
    }

    private boolean wasMouseDown = false;
    private long lastClickTime = 0L;
    private long modalClickCooldownUntil = 0L;
    private double lastMouseX = 0;
    private double lastMouseY = 0;

    private void handleHardwareMouse(int mouseX, int mouseY) {
        if (this.client == null || this.client.getWindow() == null) return;
        long window = this.client.getWindow().getHandle();
        if (window == 0) return;
        boolean isDown = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_1) == GLFW.GLFW_PRESS;

        Click click = new Click(mouseX, mouseY, new MouseInput(0, 0));
        if (isDown && !wasMouseDown) {
            long now = System.currentTimeMillis();
            if (now - lastClickTime > 120) {
                lastClickTime = now;
                dispatchClick(click, false, mouseX, mouseY, 0);
            }
        } else if (!isDown && wasMouseDown) {
            mouseReleased(click);
        } else if (isDown && wasMouseDown && !updateOverlay.isModalOpen()) {
            double dx = mouseX - lastMouseX;
            double dy = mouseY - lastMouseY;
            if (Math.abs(dx) > 0.01 || Math.abs(dy) > 0.01) {
                mouseDragged(click, dx, dy);
            }
        }

        wasMouseDown = isDown;
        lastMouseX = mouseX;
        lastMouseY = mouseY;
    }

    @Override
    public boolean mouseClicked(Click click, boolean bl) {
        lastClickTime = System.currentTimeMillis();
        return dispatchClick(click, bl, click.x(), click.y(), click.button());
    }

    private boolean dispatchClick(Click click, boolean bl, double mouseX, double mouseY, int button) {
        try {
            if (System.currentTimeMillis() < modalClickCooldownUntil) {
                return true;
            }
            // 0. Модалка обновления (если открыта) и бейдж в сайдбаре
            if (this.textRenderer != null && updateOverlay.handleModalClick(mouseX, mouseY, button, this.width, this.height, this.textRenderer)) {
                modalClickCooldownUntil = System.currentTimeMillis() + 140;
                return true;
            }
            if (updateOverlay.getBadgeWidth(this.textRenderer) > 0) {
                int bx = dialogLeft + 8;
                int bw = sidebarWidth - 16;
                int bh = 22;
                int by = dialogTop + dialogHeight - 62;
                if (updateOverlay.handleBadgeClick(mouseX, mouseY, button, bx, by, bw, bh)) {
                    modalClickCooldownUntil = System.currentTimeMillis() + 140;
                    return true;
                }
            }

            // 1. Модальная палитра выбора цвета (если открыта поверх всех слоев)
            if (colorPicker != null && colorPicker.isVisible()) {
                if (colorPicker.mouseClicked(mouseX, mouseY, button)) {
                    return true;
                }
                colorPicker.close();
                return true;
            }

            // 2. Кнопка закрытия [✕] в правом верхнем углу шапки
            if (closeButton != null && closeButton.visible && isMouseOver(closeButton, mouseX, mouseY)) {
                closeButton.onPress();
                return true;
            }

            // 3. Кнопка мастера ротации в шапке (• НА ПАУЗЕ / • РОТАЦИЯ: ВКЛ)
            if (masterStatusButton != null && masterStatusButton.visible && isMouseOver(masterStatusButton, mouseX, mouseY)) {
                masterStatusButton.onPress();
                return true;
            }

            // 4. БОКОВЫЕ ВКЛАДКИ (Sidebar Tabs) — проверяем в самом начале (сразу после шапки),
            // чтобы ни один виджет, поле ввода или модуль из правой части окна не мог заблокировать переключение!
            int tabX = dialogLeft + 8;
            int tabW = sidebarWidth - 16;
            int tabH = 28;
            ScreenTab[] allTabs = ScreenTab.values();
            for (int i = 0; i < allTabs.length; i++) {
                int tabY = dialogTop + 48 + i * 33;
                if (mouseX >= tabX && mouseX <= tabX + tabW && mouseY >= tabY && mouseY <= tabY + tabH) {
                    ScreenTab clickedTab = allTabs[i];
                    if (i < sidebarTabButtons.size() && sidebarTabButtons.get(i) != null) {
                        try {
                            sidebarTabButtons.get(i).playDownSound(MinecraftClient.getInstance().getSoundManager());
                        } catch (Throwable ignored) {}
                    }
                    switchTab(clickedTab);
                    return true;
                }
            }

            // 5. Кнопка "✦ HUD Редактор" внизу сайдбара
            int hudBtnX = dialogLeft + 8;
            int hudBtnW = sidebarWidth - 16;
            int hudBtnH = 24;
            int hudBtnY = dialogTop + dialogHeight - 34;
            if (mouseX >= hudBtnX && mouseX <= hudBtnX + hudBtnW && mouseY >= hudBtnY && mouseY <= hudBtnY + hudBtnH) {
                if (hudEditBtn != null) {
                    hudEditBtn.onPress();
                } else if (this.client != null) {
                    this.client.setScreen(new HudEditorScreen(this));
                }
                return true;
            }

            // 6. Поле живого поиска в шапке
            if (searchField != null) {
                boolean overSearch = isMouseOver(searchField, mouseX, mouseY);
                searchField.setFocused(overSearch);
                if (overSearch) {
                    return searchField.mouseClicked(click, bl);
                }
            }

            // 7. Скроллбар
            if (hasScrollbar()) {
                int trackX = contentRight - 4;
                if (mouseX >= trackX - 6 && mouseX <= trackX + 10 && mouseY >= contentTop && mouseY <= contentBottom) {
                    isDraggingScrollbar = true;
                    dragStartY = mouseY;
                    dragStartScroll = getScroll();
                    return true;
                }
            }

            // 8. Виджеты вкладки "Префиксы" (при активной вкладке PREFIXES и без поиска)
            if (!isSearching() && currentTab == ScreenTab.PREFIXES) {
                if (mouseY >= contentTop && mouseY <= contentBottom && mouseX >= contentLeft && mouseX <= contentRight) {
                    for (PrefixCard card : prefixCards) {
                        if (card.field != null && isMouseOver(card.field, mouseX, mouseY)) {
                            card.field.setFocused(true);
                            return card.field.mouseClicked(click, bl);
                        } else if (card.field != null) {
                            card.field.setFocused(false);
                        }
                        if (card.upButton != null && isMouseOver(card.upButton, mouseX, mouseY)) {
                            card.upButton.onPress();
                            return true;
                        }
                        if (card.downButton != null && isMouseOver(card.downButton, mouseX, mouseY)) {
                            card.downButton.onPress();
                            return true;
                        }
                        if (card.testButton != null && isMouseOver(card.testButton, mouseX, mouseY)) {
                            card.testButton.onPress();
                            return true;
                        }
                        if (card.deleteButton != null && isMouseOver(card.deleteButton, mouseX, mouseY)) {
                            card.deleteButton.onPress();
                            return true;
                        }
                    }

                    if (addPrefixButton != null && isMouseOver(addPrefixButton, mouseX, mouseY)) {
                        addPrefixButton.onPress();
                        return true;
                    }
                    if (cooldownField != null && isMouseOver(cooldownField, mouseX, mouseY)) {
                        cooldownField.setFocused(true);
                        return cooldownField.mouseClicked(click, bl);
                    } else if (cooldownField != null) {
                        cooldownField.setFocused(false);
                    }
                    if (cooldownDecrBtn != null && isMouseOver(cooldownDecrBtn, mouseX, mouseY)) {
                        cooldownDecrBtn.onPress();
                        return true;
                    }
                    if (cooldownIncrBtn != null && isMouseOver(cooldownIncrBtn, mouseX, mouseY)) {
                        cooldownIncrBtn.onPress();
                        return true;
                    }
                    if (templateField != null && isMouseOver(templateField, mouseX, mouseY)) {
                        templateField.setFocused(true);
                        return templateField.mouseClicked(click, bl);
                    } else if (templateField != null) {
                        templateField.setFocused(false);
                    }
                    if (savePrefixesBtn != null && isMouseOver(savePrefixesBtn, mouseX, mouseY)) {
                        savePrefixesBtn.onPress();
                        return true;
                    }
                }
            }

            // 9. Интерактивные строки настроек и аккордеоны (в режиме поиска или во вкладках настроек)
            if (isSearching() || currentTab != ScreenTab.PREFIXES) {
                if (mouseY >= contentTop && mouseY <= contentBottom && mouseX >= contentLeft && mouseX <= contentRight) {
                    if (isSearching()) {
                        for (SettingRow r : settingRows) {
                            if (!matchesSearch(r)) continue;
                            if (mouseX >= r.x && mouseX <= r.x + r.width && mouseY >= r.y && mouseY <= r.y + r.height) {
                                handleSettingRowClick(r, mouseX, mouseY, false);
                                return true;
                            }
                        }
                    } else {
                        for (SettingRow r : settingRows) {
                            if (r.tab != currentTab || r.parentKey != null || r.type == RowType.HEADER) continue;
                            boolean hasChildren = hasVisibleChildren(r);

                            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                                if (hasChildren && mouseX >= r.x && mouseX <= r.x + r.width && mouseY >= r.y && mouseY <= r.bodyBottomY) {
                                    toggleAccordion(r);
                                    return true;
                                }
                                continue;
                            }

                            if (mouseX >= r.x && mouseX <= r.x + r.width && mouseY >= r.y && mouseY < r.y + r.height) {
                                if (hasChildren) {
                                    int toggleX = r.x + r.width - 38;
                                    if (mouseX >= toggleX - 4 && mouseX <= r.x + r.width) {
                                        handleSettingRowClick(r, mouseX, mouseY, false);
                                    } else {
                                        toggleAccordion(r);
                                    }
                                } else {
                                    handleSettingRowClick(r, mouseX, mouseY, false);
                                }
                                return true;
                            }

                            if (hasChildren && Boolean.TRUE.equals(expandedAccordions.get(r.key))
                                    && mouseX >= r.x && mouseX <= r.x + r.width
                                    && mouseY >= r.y + r.height && mouseY <= r.bodyBottomY) {
                                for (SettingRow c : settingRows) {
                                    if (!r.key.equals(c.parentKey) || c.width <= 0 || c.height <= 0) continue;
                                    if (mouseX >= c.x && mouseX <= c.x + c.width && mouseY >= c.y && mouseY <= c.y + c.height) {
                                        handleSettingRowClick(c, mouseX, mouseY, true);
                                        return true;
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 10. Стандартная диспетчеризация виджетов Minecraft
            return super.mouseClicked(click, bl);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void handleSettingRowClick(SettingRow r, double mouseX, double mouseY, boolean isChildCell) {
        if (r.type == RowType.HEADER) return;

        switch (r.type) {
            case TOGGLE -> {
                if (r.toggleSetter != null && r.toggleGetter != null) {
                    boolean newVal = !r.toggleGetter.get();
                    r.toggleSetter.accept(newVal);
                    ru.eclipse.client.module.ModuleManager.getInstance().syncConfigsToModules();
                    visualConfig.save();
                    clampCurrentScroll();
                    repositionSettingRows();
                    showToast(r.title + ": " + (newVal ? "ВКЛ" : "ВЫКЛ"),
                            newVal ? EclipseColors.BORDER_ACTIVE : EclipseColors.TEXT_SECONDARY);
                }
            }
            case SLIDER -> {
                int sliderW = isChildCell ? r.width : 110;
                int sliderX = isChildCell ? r.x : (r.x + r.width - sliderW - 52);
                r.sliderTrackX = sliderX;
                r.sliderTrackW = sliderW;
                if (isChildCell || (mouseX >= sliderX - 6 && mouseX <= sliderX + sliderW + 6)) {
                    activeDraggingSlider = r;
                    updateSliderFromMouse(r, mouseX);
                }
            }
            case COLOR -> {
                int swatchW = isChildCell ? 20 : 34;
                int swatchX = isChildCell ? (r.x + r.width - swatchW) : (r.x + r.width - swatchW - 10);
                if (isChildCell || (mouseX >= swatchX && mouseX <= swatchX + swatchW)) {
                    int curCol = r.colorGetter != null ? r.colorGetter.get() : 0xFFFF0055;
                    boolean rain = r.rainbowGetter != null && r.rainbowGetter.get();
                    colorPicker.open(r.title, curCol, rain, 1.0f, true, (int) mouseX, (int) mouseY,
                            (newCol, newRainbow, newAlpha) -> {
                                if (r.colorSetter != null) r.colorSetter.accept(newCol);
                                if (r.rainbowSetter != null) r.rainbowSetter.accept(newRainbow);
                                ru.eclipse.client.module.ModuleManager.getInstance().syncConfigsToModules();
                                visualConfig.save();
                            });
                }
            }
            case SEGMENTED -> {
                if (r.options != null && r.options.length > 0) {
                    if (isChildCell) {
                        int barW;
                        int barX;
                        if (r.title != null && !r.title.isEmpty() && this.textRenderer != null) {
                            int labelW = this.textRenderer.getWidth(r.title) + 10;
                            int minBarW = Math.min(r.width - labelW, Math.max(120, r.options.length * 56));
                            barW = Math.max(96, Math.min(r.width - labelW, Math.max(minBarW, (int) (r.width * 0.56f))));
                            barX = r.x + r.width - barW;
                        } else {
                            barX = r.x;
                            barW = r.width;
                        }
                        if (mouseX >= barX && mouseX <= barX + barW) {
                            int innerW = barW - 2;
                            for (int s = 0; s < r.options.length; s++) {
                                int sx = barX + 1 + (innerW * s) / r.options.length;
                                int nx = barX + 1 + (innerW * (s + 1)) / r.options.length;
                                if (mouseX >= sx && mouseX < nx && r.optionSetter != null) {
                                    r.optionSetter.accept(s);
                                    ru.eclipse.client.module.ModuleManager.getInstance().syncConfigsToModules();
                                    visualConfig.save();
                                    showToast(r.title + " → " + r.options[s], EclipseColors.BORDER_ACTIVE);
                                    break;
                                }
                            }
                        }
                    } else {
                        int segW = 54;
                        int totalW = r.options.length * (segW + 2);
                        int startSegX = r.x + r.width - totalW - 10;
                        for (int s = 0; s < r.options.length; s++) {
                            int sx = startSegX + s * (segW + 2);
                            if (mouseX >= sx && mouseX <= sx + segW) {
                                if (r.optionSetter != null) {
                                    r.optionSetter.accept(s);
                                    ru.eclipse.client.module.ModuleManager.getInstance().syncConfigsToModules();
                                    visualConfig.save();
                                    showToast(r.title + " → " + r.options[s], EclipseColors.BORDER_ACTIVE);
                                }
                                break;
                            }
                        }
                    }
                }
            }
            case BUTTON -> {
                if (r.buttonAction != null) {
                    r.buttonAction.run();
                }
            }
        }
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        try {
            double mouseX = click.x();
            double mouseY = click.y();
            int button = click.button();
            if (colorPicker != null && colorPicker.isVisible()) {
                if (colorPicker.mouseDragged(mouseX, mouseY, button, deltaX, deltaY)) {
                    return true;
                }
            }
            if (isDraggingScrollbar) {
                double maxScroll = getMaxScroll();
                int trackH = contentBottom - contentTop;
                double scrollDelta = (deltaY / (double) trackH) * maxScroll;
                setScroll(getScroll() + scrollDelta);
                if (isSearching()) {
                    repositionSettingRows();
                } else if (currentTab == ScreenTab.PREFIXES) {
                    repositionPrefixCards();
                } else {
                    repositionSettingRows();
                }
                return true;
            }
            if (activeDraggingSlider != null) {
                updateSliderFromMouse(activeDraggingSlider, mouseX);
                return true;
            }
            return super.mouseDragged(click, deltaX, deltaY);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void updateSliderFromMouse(SettingRow r, double mouseX) {
        try {
            int sliderW = r.sliderTrackW > 0 ? r.sliderTrackW : 110;
            int sliderX = r.sliderTrackW > 0 ? r.sliderTrackX : (r.x + r.width - sliderW - 52);
            float norm = (float) MathHelper.clamp((mouseX - sliderX) / (double) sliderW, 0.0, 1.0);
            float rawVal = r.sliderMin + norm * (r.sliderMax - r.sliderMin);
            float steppedVal = Math.round(rawVal / r.sliderStep) * r.sliderStep;
            steppedVal = MathHelper.clamp(steppedVal, r.sliderMin, r.sliderMax);
            if (r.sliderSetter != null) {
                r.sliderSetter.accept(steppedVal);
                ru.eclipse.client.module.ModuleManager.getInstance().syncConfigsToModules();
                pendingSliderSave = true;
            }
        } catch (Throwable ignored) {}
    }

    private boolean pendingSliderSave = false;

    @Override
    public boolean mouseReleased(Click click) {
        try {
            isDraggingScrollbar = false;
            activeDraggingSlider = null;
            if (pendingSliderSave) {
                pendingSliderSave = false;
                if (visualConfig != null) visualConfig.save();
            }
            if (colorPicker != null && colorPicker.isVisible()) {
                colorPicker.mouseReleased(click.x(), click.y(), click.button());
            }
            return super.mouseReleased(click);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        try {
            int keyCode = input.key();
            if (updateOverlay.handleKeyPressed(keyCode)) {
                return true;
            }
            if (colorPicker.isVisible()) {
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                    colorPicker.close();
                    return true;
                }
            }
            if (searchField != null && searchField.isFocused()) {
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                    if (isSearching()) {
                        searchField.setText("");
                        searchQuery = "";
                        setScroll(0);
                        if (currentTab == ScreenTab.PREFIXES) {
                            initTabContent();
                        } else {
                            repositionSettingRows();
                        }
                    }
                    searchField.setFocused(false);
                    return true;
                }
                return searchField.keyPressed(input);
            }
            if (cooldownField != null && cooldownField.isFocused()) {
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                    cooldownField.setFocused(false);
                    return true;
                }
                return cooldownField.keyPressed(input);
            }
            if (templateField != null && templateField.isFocused()) {
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                    templateField.setFocused(false);
                    return true;
                }
                return templateField.keyPressed(input);
            }
            for (PrefixCard card : prefixCards) {
                if (card.field != null && card.field.isFocused()) {
                    if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                        card.field.setFocused(false);
                        return true;
                    }
                    return card.field.keyPressed(input);
                }
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                startClosing();
                return true;
            }
            return super.keyPressed(input);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public boolean charTyped(CharInput input) {
        try {
            if (searchField != null && searchField.isFocused()) {
                return searchField.charTyped(input);
            }
            if (cooldownField != null && cooldownField.isFocused()) {
                return cooldownField.charTyped(input);
            }
            if (templateField != null && templateField.isFocused()) {
                return templateField.charTyped(input);
            }
            for (PrefixCard card : prefixCards) {
                if (card.field != null && card.field.isFocused()) {
                    return card.field.charTyped(input);
                }
            }
            return super.charTyped(input);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void startClosing() {
        if (!isClosing) {
            isClosing = true;
            closeStartTime = System.currentTimeMillis();
            try {
                pendingSliderSave = false;
                collectCurrentPrefixFields();
                ru.eclipse.client.module.ModuleManager.getInstance().syncConfigsToModules();
                if (config != null) config.save();
                if (visualConfig != null) visualConfig.save();
                ru.eclipse.client.core.EclipseStateSync.getInstance().flushPendingSave();
            } catch (Throwable ignored) {}
        }
    }

    @Override
    public void close() {
        try {
            pendingSliderSave = false;
            collectCurrentPrefixFields();
            ru.eclipse.client.module.ModuleManager.getInstance().syncConfigsToModules();
            if (config != null) config.save();
            if (visualConfig != null) visualConfig.save();
            ru.eclipse.client.core.EclipseStateSync.getInstance().flushPendingSave();
        } catch (Throwable ignored) {}
        super.close();
    }

    private float getOpenProgress() {
        if (isClosing) {
            float elapsed = (System.currentTimeMillis() - closeStartTime) / CLOSE_DURATION_MS;
            return MathHelper.clamp(1.0f - elapsed, 0.0f, 1.0f);
        } else {
            float elapsed = (System.currentTimeMillis() - openStartTime) / OPEN_DURATION_MS;
            return MathHelper.clamp(elapsed, 0.0f, 1.0f);
        }
    }

    private boolean hasScrollbar() {
        return getMaxScroll() > 0;
    }

    private double getScroll() {
        if (isSearching()) {
            return searchScroll;
        }
        return tabScrollMap.getOrDefault(currentTab, 0.0);
    }

    private void setScroll(double val) {
        double clamped = MathHelper.clamp(val, 0.0, getMaxScroll());
        if (isSearching()) {
            searchScroll = clamped;
        } else {
            tabScrollMap.put(currentTab, clamped);
        }
    }

    private double getMaxScroll() {
        int viewportH = contentBottom - contentTop;
        int totalContentH;

        if (isSearching()) {
            int totalH = 34;
            for (SettingRow r : settingRows) {
                if (matchesSearch(r)) {
                    totalH += 48;
                }
            }
            totalContentH = totalH;
        } else if (currentTab == ScreenTab.PREFIXES) {
            totalContentH = prefixCards.size() * 60 + 160;
        } else {
            int totalH = 14;
            for (SettingRow r : settingRows) {
                if (r.tab != currentTab || r.parentKey != null) continue;
                if (r.type == RowType.HEADER) {
                    totalH += 28;
                } else {
                    boolean hasChildren = hasVisibleChildren(r);
                    boolean exp = hasChildren && Boolean.TRUE.equals(expandedAccordions.get(r.key));
                    float anim = accordionExpandAnims.getOrDefault(r.key, exp ? 1.0f : 0.0f);
                    int bodyH = (hasChildren && (exp || anim > 0.01f)) ? Math.round(computeAccordionBodyHeight(r) * anim) : 0;
                    totalH += 36 + bodyH + 6;
                }
            }
            totalContentH = totalH;
        }

        return Math.max(0, totalContentH - viewportH);
    }

    /**
     * Вспомогательный метод для рендера градиентного текста (Wave-анимация затмения).
     */
    public static void drawGradientText(DrawContext context, net.minecraft.client.font.TextRenderer textRenderer, String text, int x, int y, int colorStart, int colorEnd, boolean animated) {
        RenderUtils.drawGradientText(context, textRenderer, text, x, y, colorStart, colorEnd, animated, 1.0f);
    }

    public static void drawGradientText(DrawContext context, net.minecraft.client.font.TextRenderer textRenderer, String text, int x, int y, int colorStart, int colorEnd, boolean animated, float alpha) {
        RenderUtils.drawGradientText(context, textRenderer, text, x, y, colorStart, colorEnd, animated, alpha);
    }
}
