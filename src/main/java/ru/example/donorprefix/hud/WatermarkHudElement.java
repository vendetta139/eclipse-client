package ru.example.donorprefix.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import ru.example.donorprefix.gui.ArkionFont;
import ru.example.donorprefix.gui.EclipseColors;
import ru.example.donorprefix.gui.RenderUtils;
import ru.example.donorprefix.visual.VisualConfig;

/**
 * HUD-виджет Watermark в строгом монохромном стиле.
 */
public class WatermarkHudElement extends HudElement {

    private static final String TITLE = "ARKION";

    private int lastFps = Integer.MIN_VALUE;
    private int lastPing = Integer.MIN_VALUE;
    private int cachedTitleW = -1;
    private String cachedMeta = "  |  0 FPS  |  0ms";
    private int cachedTotalW = 150;

    public WatermarkHudElement() {
        super("watermark", "Watermark", 150, 18);
    }

    @Override
    public void renderContent(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        VisualConfig cfg = VisualConfig.getInstance();

        int fps = client.getCurrentFps();
        int ping = 0;
        if (client.getNetworkHandler() != null && client.player != null) {
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (entry != null) {
                ping = entry.getLatency();
            }
        }

        if (cachedTitleW < 0) {
            cachedTitleW = ArkionFont.width(client.textRenderer, TITLE);
        }
        if (fps != lastFps || ping != lastPing) {
            lastFps = fps;
            lastPing = ping;
            cachedMeta = "  |  " + fps + " FPS  |  " + ping + "ms";
            cachedTotalW = cachedTitleW + ArkionFont.width(client.textRenderer, cachedMeta) + 28;
        }
        this.width = cachedTotalW;
        this.height = 18;

        int bg = cfg.themePreset == 2 ? cfg.themeBgColor : EclipseColors.BG_HUD;
        int border = cfg.themePreset == 2 ? cfg.themeOutlineColor : EclipseColors.BORDER;
        int tickCol = cfg.themePreset == 2 ? EclipseColors.TEXT_ON_ACCENT : EclipseColors.BORDER_ACTIVE;
        int titleCol = cfg.themePreset == 2 ? cfg.themeTextColor : EclipseColors.TEXT_PRIMARY;
        int metaCol = cfg.themePreset == 2 ? cfg.themeSubtextColor : EclipseColors.TEXT_MUTED_HUD;

        RenderUtils.drawFlatCard(context, 0, 0, this.width, this.height, bg, border);
        RenderUtils.drawCornerTicks(context, 0, 0, this.width, this.height, 4, tickCol);
        RenderUtils.drawTinySnowflake(context, 10, 9, cfg.themePreset == 2 ? tickCol : EclipseColors.FROST_FLAKE);
        RenderUtils.drawTinySantaHat(context, -2, -4, 1.0f);
        RenderUtils.drawTextWithShadow(context, client.textRenderer, TITLE, 19, 5, titleCol);
        RenderUtils.drawTextWithShadow(context, client.textRenderer, cachedMeta, 19 + cachedTitleW, 5, metaCol);
    }

    @Override
    public void loadConfig() {
        VisualConfig cfg = VisualConfig.getInstance();
        this.x = cfg.watermarkX >= 0 ? cfg.watermarkX : 8.0f;
        this.y = cfg.watermarkY >= 0 ? cfg.watermarkY : 8.0f;
        this.scale = cfg.watermarkScale > 0.2f ? cfg.watermarkScale : 1.0f;
        this.enabled = cfg.watermarkEnabled;
    }

    @Override
    public void saveConfig() {
        VisualConfig cfg = VisualConfig.getInstance();
        cfg.watermarkX = this.x;
        cfg.watermarkY = this.y;
        cfg.watermarkScale = this.scale;
        cfg.watermarkEnabled = this.enabled;
    }

    @Override
    public void resetDefaultPosition(int screenWidth, int screenHeight) {
        this.x = 8.0f;
        this.y = 8.0f;
        this.scale = 1.0f;
    }
}
