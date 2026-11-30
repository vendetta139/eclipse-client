package ru.eclipse.client.module.impl;

import ru.eclipse.client.module.Category;
import ru.eclipse.client.module.Module;
import ru.eclipse.client.module.setting.BooleanSetting;
import ru.eclipse.client.module.setting.ModeSetting;
import ru.eclipse.client.module.setting.NumberSetting;

public class CustomHotbarModule extends Module {

    private final ModeSetting highlightStyle = new ModeSetting(
            "Режим выбора",
            "Как выделять активный слот",
            "Рамка",
            "Рамка", "Полоска", "Заливка"
    );
    private final NumberSetting animSpeed = new NumberSetting(
            "Плавность",
            "Скорость скольжения выбора (0 = сразу)",
            18.0, 0.0, 25.0, 1.0
    );
    private final NumberSetting slotGap = new NumberSetting(
            "Отступ слотов",
            "Зазор между слотами в пикселях",
            2.0, 0.0, 4.0, 1.0, "px"
    );
    private final NumberSetting bottomOffset = new NumberSetting(
            "Отступ снизу",
            "Подъём хотбара от края экрана",
            6.0, 0.0, 20.0, 1.0, "px"
    );
    private final NumberSetting bgOpacity = new NumberSetting(
            "Прозрачность",
            "Прозрачность подложки слотов",
            0.72, 0.10, 1.0, 0.05
    );
    private final BooleanSetting slotNumbers = new BooleanSetting(
            "Номера 1-9",
            "Мелкие цифры номеров в углах слотов",
            true
    );
    private final BooleanSetting statusBars = new BooleanSetting(
            "Статус-бары",
            "Заменяет сердечки, еду и шкалу опыта",
            true
    );
    private final ModeSetting statusLayout = new ModeSetting(
            "Расположение статусов",
            "Где рисовать здоровье и еду",
            "Сверху",
            "Сверху", "По бокам"
    );

    public CustomHotbarModule() {
        super("CustomHotbar", "Заменяет стандартную панель слотов", Category.HUD_OVERLAYS, 0, false);
        addSetting(highlightStyle);
        addSetting(animSpeed);
        addSetting(bgOpacity);
        addSetting(slotGap);
        addSetting(bottomOffset);
        addSetting(slotNumbers);
        addSetting(statusBars);
        addSetting(statusLayout);
    }

    public ModeSetting getHighlightStyle() {
        return highlightStyle;
    }

    public NumberSetting getAnimSpeed() {
        return animSpeed;
    }

    public NumberSetting getSlotGap() {
        return slotGap;
    }

    public NumberSetting getBottomOffset() {
        return bottomOffset;
    }

    public NumberSetting getBgOpacity() {
        return bgOpacity;
    }

    public BooleanSetting getSlotNumbers() {
        return slotNumbers;
    }

    public BooleanSetting getStatusBars() {
        return statusBars;
    }

    public ModeSetting getStatusLayout() {
        return statusLayout;
    }
}
