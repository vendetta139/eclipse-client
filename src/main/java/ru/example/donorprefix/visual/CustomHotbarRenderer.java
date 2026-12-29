package ru.example.donorprefix.visual;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.GameMode;
import org.joml.Matrix3x2fStack;
import ru.eclipse.client.module.ModuleManager;
import ru.eclipse.client.module.impl.CustomHotbarModule;
import ru.example.donorprefix.gui.ArkionFont;
import ru.example.donorprefix.gui.EclipseColors;
import ru.example.donorprefix.gui.RenderUtils;

/**
 * Монохромный кастомный хотбар и статус-бары для Minecraft 1.21.11.
 * Поддерживает раскладки "Сверху" и "По бокам", темы Obsidian/Ghost/Inverted и кэширование строк.
 */
public final class CustomHotbarRenderer {

    public static final int SLOT_SIZE = 22;
    private static final int SIDE_GAP = 6;
    private static final int SIDE_CARD_W = 82;
    private static final float NUMBER_SCALE = 0.65f;
    private static final float MINI_TEXT_SCALE = 0.75f;
    private static final float INV_MINI_SCALE = 1.0f / MINI_TEXT_SCALE;

    private static final String[] SLOT_DIGITS = {"1", "2", "3", "4", "5", "6", "7", "8", "9"};

    private static float animatedSlot = -1.0f;
    private static long lastSlotNanos = 0L;

    private static float trailingHp = -1.0f;
    private static long lastStatusNanos = 0L;

    // Кэшированные строки статус-баров
    private static int cachedHpInt = Integer.MIN_VALUE;
    private static int cachedMaxHpInt = Integer.MIN_VALUE;
    private static int cachedAbsInt = Integer.MIN_VALUE;
    private static String cachedHpStr = "20/20";
    private static String cachedAbsStr = "";

    private static int cachedArmorInt = Integer.MIN_VALUE;
    private static String cachedArmorStr = "";

    private static int cachedFoodInt = Integer.MIN_VALUE;
    private static String cachedFoodStr = "20/20";

    private static int cachedAirPct = Integer.MIN_VALUE;
    private static String cachedAirStr = "";

    private static int cachedXpLevel = Integer.MIN_VALUE;
    private static String cachedXpStr = "";

    private static int cachedMountHp = Integer.MIN_VALUE;
    private static int cachedMountMaxHp = Integer.MIN_VALUE;
    private static String cachedMountStr = "";

    // Цвета текущего кадра
    private static int colBg;
    private static int colPanelBg;
    private static int colBorder;
    private static int colDivider;
    private static int colAccent;
    private static int colSelFill;
    private static int colTextPrimary;
    private static int colTextMuted;
    private static int colTrackBg;
    private static int colBarShadow;
    private static int colFoodFill;
    private static int colAirFill;
    private static boolean drawTextShadow;

    private CustomHotbarRenderer() {}

    public static boolean isEnabledForPlayer(MinecraftClient client) {
        CustomHotbarModule mod = ModuleManager.CUSTOM_HOTBAR;
        if (mod == null || !mod.isEnabled()) return false;
        if (client == null || client.options == null || client.options.hudHidden) return false;
        if (client.player == null || client.player.isSpectator()) return false;
        return client.interactionManager == null || client.interactionManager.getCurrentGameMode() != GameMode.SPECTATOR;
    }

    public static boolean isCustomStatusBarsActive(MinecraftClient client) {
        if (!isEnabledForPlayer(client)) return false;
        CustomHotbarModule mod = ModuleManager.CUSTOM_HOTBAR;
        return mod != null && mod.getStatusBars().isEnabled()
                && client.interactionManager != null
                && client.interactionManager.hasStatusBars();
    }

    public static int getVanillaBarShiftY(MinecraftClient client) {
        if (!isEnabledForPlayer(client)) return 0;
        CustomHotbarModule mod = ModuleManager.CUSTOM_HOTBAR;
        int bottomOffset = MathHelper.clamp(mod.getBottomOffset().getIntValue(), 0, 20);
        if (!isCustomStatusBarsActive(client)) {
            return bottomOffset;
        }
        if (isSideLayout(mod)) {
            return bottomOffset + 12;
        }
        PlayerEntity player = client.player;
        boolean hasExtra = player != null && (isAirVisible(player) || player.getVehicle() instanceof LivingEntity);
        return bottomOffset + (hasExtra ? 40 : 28);
    }

    public static void renderHotbar(DrawContext context, RenderTickCounter tickCounter, MinecraftClient client) {
        if (context == null || !isEnabledForPlayer(client)) return;
        CustomHotbarModule mod = ModuleManager.CUSTOM_HOTBAR;
        PlayerEntity player = client.player;
        TextRenderer tr = client.textRenderer;
        if (player == null || tr == null) return;

        int screenW = context.getScaledWindowWidth();
        int screenH = context.getScaledWindowHeight();

        int gap = MathHelper.clamp(mod.getSlotGap().getIntValue(), 0, 4);
        int bottomOffset = MathHelper.clamp(mod.getBottomOffset().getIntValue(), 0, 20);
        float opacity = MathHelper.clamp(mod.getBgOpacity().getFloatValue(), 0.10f, 1.0f);
        float animSpeed = MathHelper.clamp(mod.getAnimSpeed().getFloatValue(), 0.0f, 25.0f);
        int style = getStyleIndex(mod);
        boolean showNumbers = mod.getSlotNumbers().isEnabled();
        boolean sideStatus = isSideLayout(mod) && isCustomStatusBarsActive(client);

        resolvePalette(opacity);

        int step = SLOT_SIZE + gap;
        int barW = 9 * SLOT_SIZE + 8 * gap;
        int startX = (screenW - barW) / 2;
        int hotbarY = screenH - SLOT_SIZE - bottomOffset;

        // 1. Подложка слотов
        if (gap == 0) {
            RenderUtils.drawFlatCard(context, startX, hotbarY, barW, SLOT_SIZE, colBg, colBorder);
            RenderUtils.drawCornerTicks(context, startX, hotbarY, barW, SLOT_SIZE, 4, colAccent);
            for (int i = 1; i < 9; i++) {
                int divX = startX + i * SLOT_SIZE;
                context.fill(divX, hotbarY + 3, divX + 1, hotbarY + SLOT_SIZE - 3, colDivider);
            }
        } else {
            for (int i = 0; i < 9; i++) {
                RenderUtils.drawFlatCard(context, startX + i * step, hotbarY, SLOT_SIZE, SLOT_SIZE, colBg, colBorder);
            }
        }

        // 2. Экспоненциальная интерполяция выбранного слота (независимо от FPS)
        int targetSlot = MathHelper.clamp(player.getInventory().getSelectedSlot(), 0, 8);
        long nowNanos = System.nanoTime();
        float dt = lastSlotNanos > 0L ? MathHelper.clamp((float) ((nowNanos - lastSlotNanos) * 1e-9), 0.0001f, 0.1f) : 0.016f;
        lastSlotNanos = nowNanos;

        if (animatedSlot < 0.0f || animSpeed <= 0.01f || Math.abs(targetSlot - animatedSlot) < 0.002f) {
            animatedSlot = targetSlot;
        } else {
            float factor = 1.0f - (float) Math.exp(-animSpeed * dt);
            animatedSlot += (targetSlot - animatedSlot) * factor;
        }

        int selX = startX + Math.round(animatedSlot * step);
        drawSelectionIndicator(context, selX, hotbarY, style);

        // 3. Слот второй руки (при раскладке "По бокам" вынесен за внешний край боковой карточки)
        ItemStack offhand = player.getOffHandStack();
        if (!offhand.isEmpty()) {
            Arm offArm = player.getMainArm().getOpposite();
            int offX;
            if (sideStatus) {
                int leftCardOuter = startX - SIDE_GAP - SIDE_CARD_W;
                int rightCardOuter = startX + barW + SIDE_GAP + SIDE_CARD_W;
                offX = (offArm == Arm.LEFT) ? (leftCardOuter - 5 - SLOT_SIZE) : (rightCardOuter + 5);
            } else {
                int offGap = gap + 5;
                offX = (offArm == Arm.LEFT) ? (startX - offGap - SLOT_SIZE) : (startX + barW + offGap);
            }
            RenderUtils.drawFlatCard(context, offX, hotbarY, SLOT_SIZE, SLOT_SIZE, colBg, colBorder);
            renderItemInSlot(context, tickCounter, player, tr, offhand, offX + 3, hotbarY + 3, 10);
        }

        // 4. Предметы в слотах 1..9
        for (int i = 0; i < 9; i++) {
            int slotX = startX + i * step;
            ItemStack stack = player.getInventory().getStack(i);
            renderItemInSlot(context, tickCounter, player, tr, stack, slotX + 3, hotbarY + 3, i + 1);
        }

        // 5. Мелкие номера слотов 1-9
        if (showNumbers) {
            Matrix3x2fStack matrices = context.getMatrices();
            if (matrices != null) {
                matrices.pushMatrix();
                matrices.scale(NUMBER_SCALE, NUMBER_SCALE);
                float inv = 1.0f / NUMBER_SCALE;
                int numY = Math.round((hotbarY + 2) * inv);
                for (int i = 0; i < 9; i++) {
                    int numX = Math.round((startX + i * step + 2) * inv);
                    int col = (i == targetSlot) ? colTextPrimary : colTextMuted;
                    ArkionFont.draw(context, tr, SLOT_DIGITS[i], numX, numY, col, drawTextShadow);
                }
                matrices.popMatrix();
            }
        }

        // 6. Индикатор перезарядки атаки (AttackIndicator.HOTBAR)
        if (client.options.getAttackIndicator().getValue() == AttackIndicator.HOTBAR) {
            float progress = player.getAttackCooldownProgress(0.0f);
            if (progress < 1.0f) {
                boolean mainRight = player.getMainArm() == Arm.RIGHT;
                int indX;
                if (sideStatus) {
                    indX = mainRight ? (startX + barW + SIDE_GAP + SIDE_CARD_W + 5) : (startX - SIDE_GAP - SIDE_CARD_W - 9);
                } else {
                    indX = mainRight ? (startX + barW + 5) : (startX - 9);
                }
                int indY = hotbarY + 2;
                int indH = SLOT_SIZE - 4;
                RenderUtils.drawFlatCard(context, indX, indY, 4, indH, colTrackBg, colBorder);
                int fillH = MathHelper.clamp(Math.round(progress * (indH - 2)), 0, indH - 2);
                if (fillH > 0) {
                    context.fill(indX + 1, indY + indH - 1 - fillH, indX + 3, indY + indH - 1, colAccent);
                }
            }
        }
    }

    public static void renderStatusBars(DrawContext context, MinecraftClient client) {
        if (context == null || !isCustomStatusBarsActive(client)) return;
        CustomHotbarModule mod = ModuleManager.CUSTOM_HOTBAR;
        PlayerEntity player = client.player;
        TextRenderer tr = client.textRenderer;
        if (player == null || tr == null) return;

        int screenW = context.getScaledWindowWidth();
        int screenH = context.getScaledWindowHeight();
        int gap = MathHelper.clamp(mod.getSlotGap().getIntValue(), 0, 4);
        int bottomOffset = MathHelper.clamp(mod.getBottomOffset().getIntValue(), 0, 20);
        float opacity = MathHelper.clamp(mod.getBgOpacity().getFloatValue(), 0.10f, 1.0f);

        resolvePalette(opacity);

        int barW = 9 * SLOT_SIZE + 8 * gap;
        int startX = (screenW - barW) / 2;
        int hotbarY = screenH - SLOT_SIZE - bottomOffset;

        long nowNanos = System.nanoTime();
        float dt = lastStatusNanos > 0L ? MathHelper.clamp((float) ((nowNanos - lastStatusNanos) * 1e-9), 0.0001f, 0.1f) : 0.016f;
        lastStatusNanos = nowNanos;

        float maxHp = Math.max(1.0f, player.getMaxHealth());
        float hp = MathHelper.clamp(player.getHealth(), 0.0f, maxHp);
        float abs = Math.max(0.0f, player.getAbsorptionAmount());

        if (trailingHp < 0.0f || hp >= trailingHp) {
            trailingHp = hp;
        } else {
            trailingHp += (hp - trailingHp) * (1.0f - (float) Math.exp(-3.8f * dt));
            if (Math.abs(trailingHp - hp) < 0.05f) {
                trailingHp = hp;
            }
        }

        int armor = player.getArmor();
        int food = player.getHungerManager().getFoodLevel();
        updateCachedStrings(hp, maxHp, abs, armor, food, player.experienceLevel);

        boolean hasXp = client.interactionManager != null && client.interactionManager.hasExperienceBar();
        boolean showAir = isAirVisible(player);
        LivingEntity mount = (player.getVehicle() instanceof LivingEntity le) ? le : null;

        if (isSideLayout(mod)) {
            renderSideLayout(context, tr, player, startX, barW, hotbarY, hp, maxHp, abs, armor, food, hasXp, showAir, mount);
        } else {
            renderTopLayout(context, tr, player, screenW, startX, barW, hotbarY, hp, maxHp, abs, armor, food, hasXp, showAir, mount);
        }
    }

    private static void renderTopLayout(
            DrawContext context, TextRenderer tr, PlayerEntity player,
            int screenW, int startX, int barW, int hotbarY,
            float hp, float maxHp, float abs, int armor, int food,
            boolean hasXp, boolean showAir, LivingEntity mount
    ) {
        // 1. Тонкая 2px линия XP с тёмной подложкой между панелями и хотбаром
        int xpY = hotbarY - 6;
        if (hasXp) {
            drawXpStrip(context, startX, xpY, barW, player.experienceProgress);
        }

        int topPanelW = (barW >= 210) ? 86 : 82;
        int panelH = 19;
        int panelY = xpY - panelH - 3;
        int rightX = startX + barW - topPanelW;

        // 2. Карточка HP слева и карточка FOOD справа
        drawHpCard(context, tr, startX, panelY, topPanelW, panelH, hp, maxHp, abs, armor);
        drawFoodCard(context, tr, rightX, panelY, topPanelW, panelH, food);

        // 3. Компактный бейдж уровня LVL в центре между HP и FOOD
        if (hasXp && player.experienceLevel > 0) {
            int centerGap = barW - 2 * topPanelW - 2;
            int textW = Math.round(tr.getWidth(cachedXpStr) * MINI_TEXT_SCALE);
            int badgeW = Math.min(Math.max(textW + 6, 24), Math.max(24, centerGap));
            int badgeH = 12;
            int badgeX = screenW / 2 - badgeW / 2;
            int badgeY = panelY + panelH - badgeH;
            drawXpLevelBadge(context, tr, badgeX, badgeY, badgeW, badgeH);
        }

        // 4. Панель AIR строго над едой (только под водой / air < maxAir)
        if (showAir) {
            drawAirCard(context, tr, player, rightX, panelY - 13, topPanelW);
        }

        // 5. Здоровье транспорта над HP (если игрок верхом)
        if (mount != null) {
            drawMountCard(context, tr, mount, startX, panelY - 13, topPanelW);
        }
    }

    private static void renderSideLayout(
            DrawContext context, TextRenderer tr, PlayerEntity player,
            int startX, int barW, int hotbarY,
            float hp, float maxHp, float abs, int armor, int food,
            boolean hasXp, boolean showAir, LivingEntity mount
    ) {
        // 1. Тонкая 2px линия XP вдоль верхнего края хотбара
        if (hasXp) {
            drawXpStrip(context, startX, hotbarY - 5, barW, player.experienceProgress);
        }

        // 2. Боковые карточки слева и справа вровень по высоте с хотбаром (22px)
        int leftX = startX - SIDE_GAP - SIDE_CARD_W;
        int rightX = startX + barW + SIDE_GAP;
        drawHpCard(context, tr, leftX, hotbarY, SIDE_CARD_W, SLOT_SIZE, hp, maxHp, abs, armor);
        drawFoodCard(context, tr, rightX, hotbarY, SIDE_CARD_W, SLOT_SIZE, food);

        // 3. Бейдж LVL аккуратно над правой карточкой
        int rightExtraY = hotbarY - 13;
        if (hasXp && player.experienceLevel > 0) {
            int textW = Math.round(tr.getWidth(cachedXpStr) * MINI_TEXT_SCALE);
            int badgeW = textW + 10;
            drawXpLevelBadge(context, tr, rightX + SIDE_CARD_W - badgeW, rightExtraY, badgeW, 11);
            rightExtraY -= 13;
        }

        // 4. Панель AIR над правой карточкой (выше LVL, если уровень > 0)
        if (showAir) {
            drawAirCard(context, tr, player, rightX, rightExtraY, SIDE_CARD_W);
        }

        // 5. Здоровье транспорта над левой карточкой
        if (mount != null) {
            drawMountCard(context, tr, mount, leftX, hotbarY - 13, SIDE_CARD_W);
        }
    }

    private static void drawHpCard(
            DrawContext context, TextRenderer tr, int x, int y, int w, int h,
            float hp, float maxHp, float abs, int armor
    ) {
        RenderUtils.drawFlatCard(context, x, y, w, h, colPanelBg, colBorder);

        int padX = 3;
        int innerW = w - padX * 2;
        int barH = 4;
        int barY = y + h - barH - 3;

        // Верхняя строка: "HP", значение "20/20" (+ поглощение), и "6 AR" в правом углу
        Matrix3x2fStack matrices = context.getMatrices();
        if (matrices != null) {
            matrices.pushMatrix();
            matrices.scale(MINI_TEXT_SCALE, MINI_TEXT_SCALE);
            int tx = Math.round((x + padX) * INV_MINI_SCALE);
            int ty = Math.round((y + 3) * INV_MINI_SCALE);

            ArkionFont.draw(context, tr, "HP", tx, ty, colTextMuted, drawTextShadow);
            int valX = tx + ArkionFont.width(tr, "HP") + 2;
            ArkionFont.draw(context, tr, cachedHpStr, valX, ty, colTextPrimary, drawTextShadow);

            if (!cachedAbsStr.isEmpty()) {
                int absX = valX + ArkionFont.width(tr, cachedHpStr) + 2;
                ArkionFont.draw(context, tr, cachedAbsStr, absX, ty, colFoodFill, drawTextShadow);
            }
            if (armor > 0) {
                int arW = ArkionFont.width(tr, cachedArmorStr);
                int arX = Math.round((x + w - padX) * INV_MINI_SCALE) - arW;
                ArkionFont.draw(context, tr, cachedArmorStr, arX, ty, colFoodFill, drawTextShadow);
            }
            matrices.popMatrix();
        }

        // Нижняя полоска HP + плавно догоняющая серая тень
        int barX = x + padX;
        context.fill(barX, barY, barX + innerW, barY + barH, colTrackBg);

        int trailW = MathHelper.clamp(Math.round((trailingHp / maxHp) * innerW), 0, innerW);
        int hpW = MathHelper.clamp(Math.round((hp / maxHp) * innerW), 0, innerW);
        if (trailW > hpW) {
            context.fill(barX + hpW, barY, barX + trailW, barY + barH, colBarShadow);
        }
        if (hpW > 0) {
            context.fill(barX, barY, barX + hpW, barY + barH, colAccent);
        }
        if (abs > 0.0f) {
            int absW = MathHelper.clamp(Math.round((abs / maxHp) * innerW), 1, innerW);
            context.fill(barX, barY + barH - 1, barX + absW, barY + barH, colFoodFill);
        }
    }

    private static void drawFoodCard(DrawContext context, TextRenderer tr, int x, int y, int w, int h, int food) {
        RenderUtils.drawFlatCard(context, x, y, w, h, colPanelBg, colBorder);

        int padX = 3;
        int innerW = w - padX * 2;
        int barH = 4;
        int barY = y + h - barH - 3;

        Matrix3x2fStack matrices = context.getMatrices();
        if (matrices != null) {
            matrices.pushMatrix();
            matrices.scale(MINI_TEXT_SCALE, MINI_TEXT_SCALE);
            int ty = Math.round((y + 3) * INV_MINI_SCALE);
            ArkionFont.draw(context, tr, "FOOD", Math.round((x + padX) * INV_MINI_SCALE), ty, colTextMuted, drawTextShadow);
            int valW = ArkionFont.width(tr, cachedFoodStr);
            ArkionFont.draw(context, tr, cachedFoodStr, Math.round((x + w - padX) * INV_MINI_SCALE) - valW, ty, colTextPrimary, drawTextShadow);
            matrices.popMatrix();
        }

        // Сегментированная полоска сытости (10 делений мягкого оттенка #D4D4D8)
        int barX = x + padX;
        context.fill(barX, barY, barX + innerW, barY + barH, colTrackBg);

        int fillW = MathHelper.clamp(Math.round((food / 20.0f) * innerW), 0, innerW);
        if (fillW > 0) {
            context.fill(barX, barY, barX + fillW, barY + barH, colFoodFill);
        }
        for (int s = 1; s < 10; s++) {
            int divX = barX + (s * innerW) / 10;
            context.fill(divX, barY, divX + 1, barY + barH, colPanelBg);
        }
    }

    private static void drawAirCard(DrawContext context, TextRenderer tr, PlayerEntity player, int x, int y, int w) {
        int maxAir = Math.max(1, player.getMaxAir());
        int air = MathHelper.clamp(player.getAir(), 0, maxAir);
        int airPct = MathHelper.clamp(Math.round((air * 100.0f) / maxAir), 0, 100);
        if (airPct != cachedAirPct) {
            cachedAirPct = airPct;
            cachedAirStr = airPct + "%";
        }
        drawCompactBarCard(context, tr, x, y, w, "AIR", cachedAirStr, (float) air / maxAir, colAirFill);
    }

    private static void drawMountCard(DrawContext context, TextRenderer tr, LivingEntity mount, int x, int y, int w) {
        float mMax = Math.max(1.0f, mount.getMaxHealth());
        float mHp = MathHelper.clamp(mount.getHealth(), 0.0f, mMax);
        int mHpInt = MathHelper.ceil(mHp);
        int mMaxInt = MathHelper.ceil(mMax);
        if (mHpInt != cachedMountHp || mMaxInt != cachedMountMaxHp) {
            cachedMountHp = mHpInt;
            cachedMountMaxHp = mMaxInt;
            cachedMountStr = mHpInt + "/" + mMaxInt;
        }
        drawCompactBarCard(context, tr, x, y, w, "MNT", cachedMountStr, mHp / mMax, colBarShadow);
    }

    private static void drawCompactBarCard(
            DrawContext context, TextRenderer tr, int x, int y, int w,
            String label, String valueStr, float ratio, int fillCol
    ) {
        int h = 11;
        RenderUtils.drawFlatCard(context, x, y, w, h, colPanelBg, colBorder);
        int padX = 3;
        int innerW = w - padX * 2;

        Matrix3x2fStack matrices = context.getMatrices();
        if (matrices != null) {
            matrices.pushMatrix();
            matrices.scale(MINI_TEXT_SCALE, MINI_TEXT_SCALE);
            int ty = Math.round((y + 2) * INV_MINI_SCALE);
            ArkionFont.draw(context, tr, label, Math.round((x + padX) * INV_MINI_SCALE), ty, colTextMuted, drawTextShadow);
            int vw = ArkionFont.width(tr, valueStr);
            ArkionFont.draw(context, tr, valueStr, Math.round((x + w - padX) * INV_MINI_SCALE) - vw, ty, colTextPrimary, drawTextShadow);
            matrices.popMatrix();
        }

        int barY = y + h - 3;
        context.fill(x + padX, barY, x + padX + innerW, barY + 2, colTrackBg);
        int fillW = MathHelper.clamp(Math.round(MathHelper.clamp(ratio, 0.0f, 1.0f) * innerW), 0, innerW);
        if (fillW > 0) {
            context.fill(x + padX, barY, x + padX + fillW, barY + 2, fillCol);
        }
    }

    private static void drawXpStrip(DrawContext context, int x, int y, int w, float progress) {
        RenderUtils.drawFlatCard(context, x, y, w, 4, colPanelBg, colBorder);
        int innerW = w - 2;
        int fillW = MathHelper.clamp(Math.round(MathHelper.clamp(progress, 0.0f, 1.0f) * innerW), 0, innerW);
        if (fillW > 0) {
            context.fill(x + 1, y + 1, x + 1 + fillW, y + 3, colAccent);
        }
    }

    private static void drawXpLevelBadge(DrawContext context, TextRenderer tr, int x, int y, int w, int h) {
        RenderUtils.drawFlatCard(context, x, y, w, h, colPanelBg, colBorder);
        Matrix3x2fStack matrices = context.getMatrices();
        if (matrices != null) {
            matrices.pushMatrix();
            matrices.scale(MINI_TEXT_SCALE, MINI_TEXT_SCALE);
            int tw = ArkionFont.width(tr, cachedXpStr);
            int tx = Math.round((x + w / 2.0f) * INV_MINI_SCALE) - tw / 2;
            int ty = Math.round((y + (h - 6) / 2.0f) * INV_MINI_SCALE);
            ArkionFont.draw(context, tr, cachedXpStr, tx, ty, colTextPrimary, drawTextShadow);
            matrices.popMatrix();
        }
    }

    private static void updateCachedStrings(float hp, float maxHp, float abs, int armor, int food, int xpLvl) {
        int hpInt = MathHelper.ceil(hp);
        int maxHpInt = MathHelper.ceil(maxHp);
        int absInt = MathHelper.ceil(abs);
        if (hpInt != cachedHpInt || maxHpInt != cachedMaxHpInt) {
            cachedHpInt = hpInt;
            cachedMaxHpInt = maxHpInt;
            cachedHpStr = hpInt + "/" + maxHpInt;
        }
        if (absInt != cachedAbsInt) {
            cachedAbsInt = absInt;
            cachedAbsStr = absInt > 0 ? ("+" + absInt) : "";
        }
        if (armor != cachedArmorInt) {
            cachedArmorInt = armor;
            cachedArmorStr = armor > 0 ? (armor + " AR") : "";
        }
        if (food != cachedFoodInt) {
            cachedFoodInt = food;
            cachedFoodStr = food + "/20";
        }
        if (xpLvl != cachedXpLevel) {
            cachedXpLevel = xpLvl;
            cachedXpStr = xpLvl > 0 ? ("LVL " + xpLvl) : "";
        }
    }

    private static boolean isAirVisible(PlayerEntity player) {
        return player.getAir() < player.getMaxAir() || player.isSubmergedInWater();
    }

    private static boolean isSideLayout(CustomHotbarModule mod) {
        return mod != null && mod.getStatusLayout().is("По бокам");
    }

    private static void drawSelectionIndicator(DrawContext context, int x, int y, int style) {
        switch (style) {
            case 1 -> { // Полоска снизу
                context.fill(x + 1, y + 1, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, (colSelFill & 0x00FFFFFF) | 0x1A000000);
                context.fill(x + 2, y + SLOT_SIZE - 2, x + SLOT_SIZE - 2, y + SLOT_SIZE, colAccent);
            }
            case 2 -> { // Заливка + верхняя полоска
                context.fill(x + 1, y + 1, x + SLOT_SIZE - 1, y + SLOT_SIZE - 1, colSelFill);
                context.fill(x + 1, y, x + SLOT_SIZE - 1, y + 2, colAccent);
            }
            default -> { // Рамка (чёткая 2px обводка через 4 context.fill)
                context.fill(x, y, x + SLOT_SIZE, y + 2, colAccent);
                context.fill(x, y + SLOT_SIZE - 2, x + SLOT_SIZE, y + SLOT_SIZE, colAccent);
                context.fill(x, y + 2, x + 2, y + SLOT_SIZE - 2, colAccent);
                context.fill(x + SLOT_SIZE - 2, y + 2, x + SLOT_SIZE, y + SLOT_SIZE - 2, colAccent);
            }
        }
    }

    private static void renderItemInSlot(DrawContext context, RenderTickCounter tickCounter, PlayerEntity player, TextRenderer tr, ItemStack stack, int x, int y, int seed) {
        if (stack == null || stack.isEmpty()) return;
        float bob = stack.getBobbingAnimationTime() - tickCounter.getTickProgress(false);
        Matrix3x2fStack matrices = context.getMatrices();
        if (bob > 0.0f && matrices != null) {
            float g = 1.0f + bob / 5.0f;
            matrices.pushMatrix();
            matrices.translate((float) (x + 8), (float) (y + 12));
            matrices.scale(1.0f / g, (g + 1.0f) / 2.0f);
            matrices.translate((float) (-(x + 8)), (float) (-(y + 12)));
        }
        context.drawItem(player, stack, x, y, seed);
        if (bob > 0.0f && matrices != null) {
            matrices.popMatrix();
        }
        context.drawStackOverlay(tr, stack, x, y);
    }

    private static int getStyleIndex(CustomHotbarModule mod) {
        if (mod.getHighlightStyle().is("Полоска")) return 1;
        if (mod.getHighlightStyle().is("Заливка")) return 2;
        return 0;
    }

    private static void resolvePalette(float opacity) {
        VisualConfig cfg = VisualConfig.getCurrentOrNull();
        int preset = cfg != null ? cfg.themePreset : 0;

        if (preset == 2) { // Inverted (светлая ч/б тема, тёмный текст без тени)
            int alphaByte = MathHelper.clamp(Math.round(opacity * 255.0f), 32, 255);
            int panelAlpha = MathHelper.clamp(Math.round(Math.max(opacity, 0.78f) * 255.0f), 190, 255);
            colBg = (alphaByte << 24) | (EclipseColors.ACCENT_WHITE & 0x00FFFFFF);
            colPanelBg = (panelAlpha << 24) | (EclipseColors.ACCENT_WHITE & 0x00FFFFFF);
            colBorder = 0xFFD4D4D8;
            colDivider = 0xFFD4D4D8;
            colAccent = EclipseColors.BG_WINDOW;
            colSelFill = 0x2609090B;
            colTextPrimary = EclipseColors.TEXT_ON_ACCENT;
            colTextMuted = EclipseColors.TEXT_DISABLED;
            colTrackBg = 0xFFE4E4E7;
            colBarShadow = 0xFFA1A1AA;
            colFoodFill = 0xFF3F3F46;
            colAirFill = 0xFF52525B;
            drawTextShadow = false;
        } else if (preset == 1) { // Ghost
            int alphaByte = MathHelper.clamp(Math.round(opacity * 0.72f * 255.0f), 16, 235);
            colBg = (alphaByte << 24) | (EclipseColors.BG_CARD & 0x00FFFFFF);
            colPanelBg = colBg;
            colBorder = 0xAA3F3F46;
            colDivider = 0x883F3F46;
            colAccent = EclipseColors.BORDER_ACTIVE;
            colSelFill = 0x2AE4E4E7;
            colTextPrimary = EclipseColors.TEXT_PRIMARY;
            colTextMuted = 0xFFA1A1AA;
            colTrackBg = 0x771E1E24;
            colBarShadow = EclipseColors.TEXT_SECONDARY;
            colFoodFill = EclipseColors.TEXT_VERSION;
            colAirFill = 0xFFA1A1AA;
            drawTextShadow = true;
        } else { // Obsidian
            int alphaByte = MathHelper.clamp(Math.round(opacity * 255.0f), 22, 255);
            colBg = (alphaByte << 24) | (EclipseColors.BG_WINDOW & 0x00FFFFFF);
            colPanelBg = (alphaByte << 24) | (EclipseColors.BG_CARD & 0x00FFFFFF);
            colBorder = EclipseColors.BORDER;
            colDivider = EclipseColors.BORDER;
            colAccent = EclipseColors.ACCENT_WHITE;
            colSelFill = 0x34F4F4F5;
            colTextPrimary = EclipseColors.TEXT_PRIMARY;
            colTextMuted = EclipseColors.TEXT_MUTED_HUD;
            colTrackBg = EclipseColors.TRACK_BG;
            colBarShadow = EclipseColors.TEXT_SECONDARY;
            colFoodFill = EclipseColors.TEXT_VERSION;
            colAirFill = EclipseColors.TEXT_VERSION;
            drawTextShadow = true;
        }
    }
}
