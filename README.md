# Eclipse Client

Минималистичный чёрно-белый клиентский мод для **Minecraft 1.21.11 (Fabric)**. Перерисовывает интерфейс игры, добавляет HUD-виджеты и визуальные твики. Ставится только на клиент и работает на любых серверах.

<!--
![Хотбар и HUD](docs/screenshots/hud.png)
![Инвентарь](docs/screenshots/inventory.png)
![Меню настроек](docs/screenshots/clickgui.png)
-->

## Возможности

| Раздел | Что внутри |
| :--- | :--- |
| **Интерфейс** | Кастомный хотбар со статус-барами, перерисованный инвентарь и контейнеры, чёрно-белые тултипы, 3 темы (Obsidian, Ghost, Inverted) |
| **HUD** | Watermark, FPS, CPS, Keystrokes, Armor, Potion и Target HUD с редактором позиций, масштаба и привязкой к сетке |
| **Бой и камера** | Настраиваемый прицел, хитмаркер со звуком, ViewModel (позиция рук, BlockHit, щит), NoHurtCam, CameraClip |
| **Мир** | Fullbright, NoFog, LowFire, NoOverlay, локальное время суток и погода |
| **Прочее** | AutoPrefix с ротацией и превью `&` / `&#HEX`, проверка обновлений через GitHub |

## Управление

* `Right Shift` — меню модулей (ClickGUI)
* `P` — меню префиксов (можно переназначить в настройках управления)
* **HUD-редактор** — открывается кнопкой из ClickGUI

Конфиг хранится в `config/eclipse-client.json`.

## Установка

1. Установи [Fabric Loader](https://fabricmc.net/use/installer/) и **Fabric API** для Minecraft 1.21.11.
2. Скачай последний `.jar` в разделе **Releases**.
3. Положи оба файла в `.minecraft/mods` (если там осталась старая версия `eclipse-client`, удали её).

## Сборка

Требуется JDK 21:

```bash
./gradlew build
```

Готовый файл появится в `build/libs/`.
