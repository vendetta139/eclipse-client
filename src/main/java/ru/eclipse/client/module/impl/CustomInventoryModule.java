package ru.eclipse.client.module.impl;

import ru.eclipse.client.module.Category;
import ru.eclipse.client.module.Module;
import ru.eclipse.client.module.setting.BooleanSetting;
import ru.eclipse.client.module.setting.NumberSetting;

public class CustomInventoryModule extends Module {

    private final BooleanSetting inventory = new BooleanSetting(
            "Инвентарь",
            "Заменяет окно выживания и креатива",
            true
    );
    private final BooleanSetting containers = new BooleanSetting(
            "Контейнеры",
            "Сундуки, верстак, печка, шалкеры и меню серверов",
            true
    );
    private final BooleanSetting tooltips = new BooleanSetting(
            "Тултипы",
            "Убирает фиолетовую рамку у описаний предметов",
            true
    );
    private final BooleanSetting animation = new BooleanSetting(
            "Анимация",
            "Плавное появление окна при открытии",
            true
    );
    private final NumberSetting opacity = new NumberSetting(
            "Прозрачность",
            "Прозрачность подложки инвентаря и контейнеров",
            0.85, 0.15, 1.0, 0.05
    );

    public CustomInventoryModule() {
        super("CustomInventory", "Перерисовывает инвентарь, сундуки и подсказки в стиле Eclipse", Category.HUD_OVERLAYS, 0, false);
        addSetting(inventory);
        addSetting(containers);
        addSetting(tooltips);
        addSetting(animation);
        addSetting(opacity);
    }

    public BooleanSetting getInventory() {
        return inventory;
    }

    public BooleanSetting getContainers() {
        return containers;
    }

    public BooleanSetting getTooltips() {
        return tooltips;
    }

    public BooleanSetting getAnimation() {
        return animation;
    }

    public NumberSetting getOpacity() {
        return opacity;
    }
}
