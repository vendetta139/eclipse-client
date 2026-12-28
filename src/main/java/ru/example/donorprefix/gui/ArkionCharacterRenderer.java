package ru.example.donorprefix.gui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2f;

import java.io.InputStream;
import java.util.Random;

public final class ArkionCharacterRenderer {

    private static final String PATH_OPEN = "/assets/donor-prefix-client/textures/gui/arkion_art_open.png";
    private static final String PATH_BLINK = "/assets/donor-prefix-client/textures/gui/arkion_art_blink.png";
    private static final String PATH_MASK = "/assets/donor-prefix-client/textures/gui/arkion_art_mask.png";

    private static final int ART_W = 864;
    private static final int ART_H = 1152;
    public static final float ASPECT = (float) ART_W / (float) ART_H; // 0.75 (3:4)

    // Координаты области обоих глаз на исходнике 864x1152 (из applyEyeRig)
    private static final int EYE_X = 344;
    private static final int EYE_Y = 232;
    private static final int EYE_W = 248;
    private static final int EYE_H = 144;

    private static final int MAIN_COLS = 20;
    private static final int MAIN_ROWS = 28;

    private static final Random RNG = new Random();

    private static boolean initAttempted = false;
    private static boolean ready = false;

    private static NativeImageBackedTexture openTex;
    private static NativeImage eyePatchImage;

    private static int[] openEyePixels;
    private static int[] blinkEyePixels;

    // Веса сетки (hair, breath, sidePhase)
    private static float[] mainHairW;
    private static float[] mainBreathW;
    private static float[] mainSidePhase;

    // Тайминги анимации
    private static long lastFrameNanos = 0L;
    private static float animTime = 0.0f;

    // Состояние моргания (точное совпадение с ARKION stepBlink)
    private static float blinkVal = 0.0f;
    private static float lastUploadedBlink = 0.0f;
    private static int blinkPhase = 0; // 0=wait, 1=closing, 2=hold, 3=opening, 4=gap
    private static float blinkElapsed = 0.0f;
    private static float blinkNextWait = 1.8f;
    private static boolean doubleBlinkPending = false;

    private static final MeshRenderState MAIN_MESH = new MeshRenderState(MAIN_COLS, MAIN_ROWS);

    private ArkionCharacterRenderer() {}

    public static boolean isReady() {
        ensureLoaded();
        return ready;
    }

    public static void render(DrawContext context, float x, float y, float width, float height, float alpha) {
        render(context, x, y, width, height, alpha, false, true);
    }

    public static void render(DrawContext context, float x, float y, float width, float height, float alpha, boolean rightFade) {
        render(context, x, y, width, height, alpha, false, rightFade);
    }

    public static void render(DrawContext context, float x, float y, float width, float height, float alpha, boolean leftFade, boolean rightFade) {
        if (context == null || width <= 2.0f || height <= 2.0f || alpha <= 0.01f) return;
        ensureLoaded();
        if (!ready || openTex == null || context.state == null) return;

        stepAnimation();

        if (eyePatchImage != null && openTex.getGlTexture() != null) {
            boolean needResetOpen = (blinkVal <= 0.001f && lastUploadedBlink > 0.001f);
            boolean needCloseSnap = (blinkVal >= 0.999f && lastUploadedBlink < 0.999f);
            boolean needUpdate = Math.abs(blinkVal - lastUploadedBlink) > 0.003f;
            if (needResetOpen || needCloseSnap || needUpdate) {
                updateEyeRegionInMainTexture(blinkVal);
                lastUploadedBlink = blinkVal;
            }
        }

        TextureSetup mainSetup = TextureSetup.of(
                openTex.getGlTextureView(),
                RenderSystem.getSamplerCache().get(FilterMode.LINEAR)
        );
        MAIN_MESH.prepare(
                context, mainSetup,
                0.0f, 1.0f, 0.0f, 1.0f,
                x, y, width, height,
                alpha, true, leftFade, rightFade,
                mainHairW, mainBreathW, mainSidePhase
        );
        context.state.addSimpleElement(MAIN_MESH);
    }

    private static void stepAnimation() {
        long now = System.nanoTime();
        float dt = lastFrameNanos > 0L ? (float) ((now - lastFrameNanos) * 1.0e-9) : 0.016f;
        lastFrameNanos = now;
        dt = MathHelper.clamp(dt, 0.0f, 0.05f);
        animTime += dt;

        blinkElapsed += dt;
        switch (blinkPhase) {
            case 0 -> { // wait
                blinkVal = 0.0f;
                if (blinkElapsed >= blinkNextWait) {
                    blinkPhase = 1;
                    blinkElapsed = 0.0f;
                    doubleBlinkPending = RNG.nextFloat() < 0.22f;
                }
            }
            case 1 -> { // closing (~155 мс)
                float p = Math.min(1.0f, blinkElapsed / 0.155f);
                blinkVal = easeInOutCubic(p);
                if (p >= 1.0f) {
                    blinkPhase = 2;
                    blinkElapsed = 0.0f;
                }
            }
            case 2 -> { // hold (~70 мс)
                blinkVal = 1.0f;
                if (blinkElapsed >= 0.070f) {
                    blinkPhase = 3;
                    blinkElapsed = 0.0f;
                }
            }
            case 3 -> { // opening (~230 мс)
                float p = Math.min(1.0f, blinkElapsed / 0.230f);
                blinkVal = 1.0f - easeOutSoft(p);
                if (p >= 1.0f) {
                    blinkVal = 0.0f;
                    blinkElapsed = 0.0f;
                    if (doubleBlinkPending) {
                        doubleBlinkPending = false;
                        blinkPhase = 4;
                    } else {
                        blinkPhase = 0;
                        blinkNextWait = 2.8f + RNG.nextFloat() * 3.8f;
                    }
                }
            }
            case 4 -> { // double-blink pause (~150 мс)
                blinkVal = 0.0f;
                if (blinkElapsed >= 0.150f) {
                    blinkPhase = 1;
                    blinkElapsed = 0.0f;
                }
            }
            default -> blinkPhase = 0;
        }
    }

    private static void ensureLoaded() {
        if (initAttempted) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || RenderSystem.getDevice() == null) return;

        initAttempted = true;
        NativeImage imgOpen = null;
        NativeImage imgBlink = null;
        NativeImage imgMask = null;
        try {
            imgOpen = readResourceImage(PATH_OPEN);
            imgBlink = readResourceImage(PATH_BLINK);
            imgMask = readResourceImage(PATH_MASK);
            if (imgOpen == null || imgBlink == null) {
                if (imgOpen != null) imgOpen.close();
                if (imgBlink != null) imgBlink.close();
                if (imgMask != null) imgMask.close();
                return;
            }

            // Копируем области глаз для быстрого CPU-композитинга Live2D-моргания
            openEyePixels = new int[EYE_W * EYE_H];
            blinkEyePixels = new int[EYE_W * EYE_H];
            for (int ly = 0; ly < EYE_H; ly++) {
                int sy = MathHelper.clamp(EYE_Y + ly, 0, imgOpen.getHeight() - 1);
                int rowOff = ly * EYE_W;
                for (int lx = 0; lx < EYE_W; lx++) {
                    int sx = MathHelper.clamp(EYE_X + lx, 0, imgOpen.getWidth() - 1);
                    openEyePixels[rowOff + lx] = imgOpen.getColorArgb(sx, sy);
                    blinkEyePixels[rowOff + lx] = imgBlink.getColorArgb(sx, sy);
                }
            }

            // Предвычисляем веса ветра и дыхания для основной сетки
            bakeWeights(imgMask);

            eyePatchImage = new NativeImage(imgOpen.getFormat(), EYE_W, EYE_H, false);
            openTex = new NativeImageBackedTexture(() -> "eclipse_arkion_open", imgOpen);
            imgOpen = null; // владелец — openTex
            lastUploadedBlink = 0.0f;
            ready = true;
        } catch (Throwable t) {
            ready = false;
            if (imgOpen != null) imgOpen.close();
        } finally {
            if (imgBlink != null) imgBlink.close();
            if (imgMask != null) imgMask.close();
        }
    }

    private static NativeImage readResourceImage(String path) {
        try (InputStream is = ArkionCharacterRenderer.class.getResourceAsStream(path)) {
            if (is == null) return null;
            return NativeImage.read(is);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void bakeWeights(NativeImage imgMask) {
        int mainCount = (MAIN_COLS + 1) * (MAIN_ROWS + 1);
        mainHairW = new float[mainCount];
        mainBreathW = new float[mainCount];
        mainSidePhase = new float[mainCount];
        sampleGridWeights(imgMask, MAIN_COLS, MAIN_ROWS, 0.0f, 1.0f, 0.0f, 1.0f, mainHairW, mainBreathW, mainSidePhase);
    }

    private static void sampleGridWeights(
            NativeImage imgMask, int cols, int rows,
            float uMin, float uMax, float vMin, float vMax,
            float[] hairOut, float[] breathOut, float[] sideOut
    ) {
        int mw = imgMask != null ? imgMask.getWidth() : 0;
        int mh = imgMask != null ? imgMask.getHeight() : 0;
        int idx = 0;
        for (int r = 0; r <= rows; r++) {
            float v = MathHelper.lerp((float) r / (float) rows, vMin, vMax);
            for (int c = 0; c <= cols; c++) {
                float u = MathHelper.lerp((float) c / (float) cols, uMin, uMax);
                if (imgMask != null && mw > 0 && mh > 0) {
                    int mx = MathHelper.clamp(Math.round(u * (mw - 1)), 0, mw - 1);
                    int my = MathHelper.clamp(Math.round(v * (mh - 1)), 0, mh - 1);
                    int argb = imgMask.getColorArgb(mx, my);
                    hairOut[idx] = ((argb >> 16) & 0xFF) / 255.0f;
                    breathOut[idx] = ((argb >> 8) & 0xFF) / 255.0f;
                    sideOut[idx] = (argb & 0xFF) / 255.0f;
                } else {
                    float sideDist = Math.abs(u - 0.5f) * 2.0f;
                    hairOut[idx] = smoothstep(0.55f, 0.95f, sideDist) * smoothstep(0.15f, 0.45f, v) * 0.65f;
                    breathOut[idx] = smoothstep(1.0f, 0.45f, v);
                    sideOut[idx] = u;
                }
                idx++;
            }
        }
    }

    private static void updateEyeRegionInMainTexture(float b) {
        for (int ly = 0; ly < EYE_H; ly++) {
            float py = EYE_Y + ly;
            int rowOff = ly * EYE_W;
            for (int lx = 0; lx < EYE_W; lx++) {
                int idx = rowOff + lx;
                int res;
                if (b <= 0.001f) {
                    res = openEyePixels[idx];
                } else if (b >= 0.999f) {
                    res = blinkEyePixels[idx];
                } else {
                    float px = EYE_X + lx;
                    int cBlink = blinkEyePixels[idx];
                    res = openEyePixels[idx];
                    // Левый глаз
                    res = applyEyeRig(
                            res, lx, px, py, b,
                            400.0f, 49.0f,
                            271.0f, 256.0f, 287.0f,
                            305.0f, 327.0f, 318.0f,
                            293.0f, 311.0f, 318.0f,
                            17.0f, cBlink
                    );
                    // Правый глаз
                    res = applyEyeRig(
                            res, lx, px, py, b,
                            545.0f, 38.0f,
                            315.0f, 300.0f, 321.0f,
                            348.0f, 366.0f, 353.0f,
                            336.0f, 353.0f, 351.0f,
                            15.0f, cBlink
                    );
                }
                eyePatchImage.setColorArgb(lx, ly, res);
            }
        }
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(
                openTex.getGlTexture(),
                eyePatchImage,
                0, 0,
                EYE_X, EYE_Y,
                EYE_W, EYE_H,
                0, 0
        );
    }

    private static int applyEyeRig(
            int baseCol, int lx, float px, float py, float b,
            float cx, float hw,
            float topA, float topB, float topC,
            float botA, float botB, float botC,
            float clsA, float clsB, float clsC,
            float lashH, int cBlink
    ) {
        float t = (px - cx) / hw;
        float absT = Math.abs(t);
        if (absT >= 1.08f) return baseCol;
        float hx = 1.0f - smoothstep(0.86f, 1.08f, absT);
        if (hx <= 0.001f) return baseCol;

        float tc = MathHelper.clamp(t, -1.0f, 1.0f);
        float yTop = evalQuad(tc, topA, topB, topC);
        float yBot = evalQuad(tc, botA, botB, botC);
        float yCls = evalQuad(tc, clsA, clsB, clsC);

        int col = baseCol;

        float creaseZone = smoothstep(yTop - 22.0f, yTop - 12.0f, py)
                * (1.0f - smoothstep(yTop - 8.0f, yTop, py)) * hx;
        if (creaseZone > 0.001f) {
            col = mixArgb(col, cBlink, creaseZone * b);
        }

        float inSocket = smoothstep(yTop - 10.0f, yTop - 2.0f, py)
                * (1.0f - smoothstep(yBot + 1.0f, yBot + 8.0f, py));
        float wEye = hx * inSocket;
        if (wEye <= 0.001f) return col;

        float yLid = MathHelper.lerp(b, yTop, yCls - 5.2f);
        float yLow = MathHelper.lerp(b, yBot, yCls + 6.2f);

        float aboveLid = 1.0f - smoothstep(yLid - 1.5f, yLid + 1.5f, py);
        float belowLow = smoothstep(yLow - 1.5f, yLow + 1.5f, py);
        float inAperture = MathHelper.clamp(1.0f - aboveLid - belowLow, 0.0f, 1.0f);

        float apH = Math.max(yLow - yLid, 4.0f);
        float curLash = Math.min(apH * 0.72f, lashH * (1.0f - 0.30f * b));
        float dyFromLid = Math.max(py - yLid, 0.0f);

        float ySrcLash = yTop + (dyFromLid / Math.max(curLash, 1.0f)) * lashH;
        float irisDenom = Math.max(yLow - (yLid + curLash), 1.0f);
        float irisT = MathHelper.clamp((py - (yLid + curLash)) / irisDenom, 0.0f, 1.0f);
        float yStat = MathHelper.clamp(py, yTop + lashH, yBot);
        float ySq = (yTop + lashH) + irisT * Math.max(yBot - (yTop + lashH), 1.0f);
        float ySrcIris = MathHelper.lerp(0.28f * b, yStat, ySq);

        float lashBlend = smoothstep(curLash - 2.0f, curLash + 2.0f, dyFromLid);
        float ySrc = MathHelper.lerp(lashBlend, ySrcLash, ySrcIris);

        int cAp = sampleOpenEyeLinear(lx, ySrc - EYE_Y);

        float finalMorph = smoothstep(0.80f, 0.99f, b);
        if (finalMorph > 0.001f) {
            int cMix = mixArgb(cAp, cBlink, finalMorph);
            int cDark = minArgb(cAp, cBlink);
            float overlapBoost = finalMorph * (1.0f - finalMorph) * 2.0f;
            cAp = mixArgb(cMix, cDark, overlapBoost);
        }

        float lidCover = MathHelper.clamp(aboveLid + belowLow, 0.0f, 1.0f);
        int eyeCol = compositeAperture(cBlink, lidCover, cAp, inAperture);
        return mixArgb(col, eyeCol, wEye);
    }

    private static int sampleOpenEyeLinear(int lx, float localY) {
        float cy = MathHelper.clamp(localY, 0.0f, EYE_H - 1.001f);
        int y0 = (int) cy;
        int y1 = Math.min(EYE_H - 1, y0 + 1);
        float f = cy - y0;
        return mixArgb(openEyePixels[y0 * EYE_W + lx], openEyePixels[y1 * EYE_W + lx], f);
    }

    private static float evalQuad(float t, float aPt, float bPt, float cPt) {
        float a = 0.5f * (aPt + cPt) - bPt;
        float b = 0.5f * (cPt - aPt);
        return a * t * t + b * t + bPt;
    }

    private static float smoothstep(float e0, float e1, float x) {
        float t = MathHelper.clamp((x - e0) / (e1 - e0), 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    private static float easeInOutCubic(float x) {
        return x < 0.5f ? 4.0f * x * x * x : 1.0f - (float) Math.pow(-2.0 * x + 2.0, 3.0) * 0.5f;
    }

    private static float easeOutSoft(float x) {
        return 1.0f - (float) Math.pow(1.0 - x, 2.35);
    }

    private static int mixArgb(int c1, int c2, float t) {
        t = MathHelper.clamp(t, 0.0f, 1.0f);
        int a1 = (c1 >>> 24) & 0xFF, r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int a2 = (c2 >>> 24) & 0xFF, r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int a = Math.round(a1 + (a2 - a1) * t);
        int r = Math.round(r1 + (r2 - r1) * t);
        int g = Math.round(g1 + (g2 - g1) * t);
        int b = Math.round(b1 + (b2 - b1) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int minArgb(int c1, int c2) {
        int a = Math.min((c1 >>> 24) & 0xFF, (c2 >>> 24) & 0xFF);
        int r = Math.min((c1 >> 16) & 0xFF, (c2 >> 16) & 0xFF);
        int g = Math.min((c1 >> 8) & 0xFF, (c2 >> 8) & 0xFF);
        int b = Math.min(c1 & 0xFF, c2 & 0xFF);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int compositeAperture(int cBlink, float lidWeight, int cAp, float apWeight) {
        float wSum = Math.max(0.001f, lidWeight + apWeight);
        float t = MathHelper.clamp(apWeight / wSum, 0.0f, 1.0f);
        return mixArgb(cBlink, cAp, t);
    }

    /**
     * Переиспользуемый деформируемый 2D-меш без аллокаций на кадре.
     */
    private static final class MeshRenderState implements SimpleGuiElementRenderState {
        private final int cols;
        private final int rows;
        private final float[] vx;
        private final float[] vy;
        private final float[] vu;
        private final float[] vv;
        private final int[] vcol;

        private final Matrix3x2f pose = new Matrix3x2f();
        private TextureSetup textureSetup;
        private ScreenRect scissorArea;
        private ScreenRect bounds;

        MeshRenderState(int cols, int rows) {
            this.cols = cols;
            this.rows = rows;
            int n = (cols + 1) * (rows + 1);
            this.vx = new float[n];
            this.vy = new float[n];
            this.vu = new float[n];
            this.vv = new float[n];
            this.vcol = new int[n];
        }

        void prepare(
                DrawContext context, TextureSetup setup,
                float uMin, float uMax, float vMin, float vMax,
                float drawX, float drawY, float drawW, float drawH,
                float alpha, boolean isMainMesh, boolean leftFade, boolean rightFade,
                float[] hairW, float[] breathW, float[] sidePhase
        ) {
            this.textureSetup = setup;
            this.pose.set(context.getMatrices());
            this.scissorArea = context.scissorStack != null ? context.scissorStack.peekLast() : null;

            float breath = MathHelper.sin(animTime * 1.42f) * 0.5f + 0.5f;
            float idleSway = MathHelper.sin(animTime * 0.68f);

            float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY;
            float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;

            int idx = 0;
            for (int r = 0; r <= rows; r++) {
                float rt = (float) r / (float) rows;
                float vFull = MathHelper.lerp(rt, vMin, vMax);
                float vTex = isMainMesh ? vFull : rt;
                for (int c = 0; c <= cols; c++) {
                    float ct = (float) c / (float) cols;
                    float uFull = MathHelper.lerp(ct, uMin, uMax);
                    float uTex = isMainMesh ? uFull : ct;

                    float hw = hairW[idx];
                    float bw = breathW[idx];
                    float sp = sidePhase[idx];

                    float breathDx = -bw * bw * idleSway * 0.0020f;
                    float breathDy = -bw * (breath - 0.5f) * 0.0042f;

                    float w1 = MathHelper.sin(vFull * 5.0f - animTime * 1.85f + uFull * 2.4f + sp * 1.6f);
                    float w2 = MathHelper.sin(vFull * 10.2f - animTime * 2.95f - uFull * 3.6f + sp * 4.2f);
                    float w3 = MathHelper.cos(vFull * 4.4f - animTime * 1.65f + uFull * 2.1f);
                    float gust = 0.72f + 0.28f * MathHelper.sin(animTime * 0.82f + sp * 2.1f);
                    float leftPin = MathHelper.lerp(smoothstep(0.0f, 0.065f, uFull), 0.28f, 1.0f);

                    float hairDx = (w1 * 0.0105f + w2 * 0.0042f) * gust * hw * leftPin;
                    float hairDy = (w3 * 0.0046f + w2 * 0.0018f) * gust * hw;

                    float xPos = drawX + (uFull + breathDx + hairDx) * drawW;
                    float yPos = drawY + (vFull + breathDy + hairDy) * drawH;

                    if (isMainMesh && c == 0 && xPos > drawX) {
                        xPos = drawX;
                    }
                    if (isMainMesh && r == rows && yPos < drawY + drawH) {
                        yPos = drawY + drawH;
                    }

                    vx[idx] = xPos;
                    vy[idx] = yPos;
                    vu[idx] = uTex;
                    vv[idx] = vTex;

                    float fade = 1.0f;
                    if (leftFade) {
                        fade *= smoothstep(0.0f, 0.16f, uFull);
                    }
                    if (rightFade) {
                        float rStart = leftFade ? 0.80f : 0.72f;
                        fade *= 1.0f - smoothstep(rStart, 1.0f, uFull);
                    }
                    int aByte = MathHelper.clamp(Math.round(alpha * fade * 255.0f), 0, 255);
                    vcol[idx] = (aByte << 24) | 0x00FFFFFF;

                    if (xPos < minX) minX = xPos;
                    if (yPos < minY) minY = yPos;
                    if (xPos > maxX) maxX = xPos;
                    if (yPos > maxY) maxY = yPos;
                    idx++;
                }
            }

            int bx = (int) Math.floor(minX);
            int by = (int) Math.floor(minY);
            int bw = Math.max(1, (int) Math.ceil(maxX) - bx);
            int bh = Math.max(1, (int) Math.ceil(maxY) - by);
            ScreenRect rect = new ScreenRect(bx, by, bw, bh).transform(this.pose);
            this.bounds = this.scissorArea != null ? this.scissorArea.intersection(rect) : rect;
        }

        @Override
        public void setupVertices(VertexConsumer vc) {
            int stride = cols + 1;
            for (int r = 0; r < rows; r++) {
                int row0 = r * stride;
                int row1 = row0 + stride;
                for (int c = 0; c < cols; c++) {
                    int iTL = row0 + c;
                    int iBL = row1 + c;
                    int iBR = row1 + c + 1;
                    int iTR = row0 + c + 1;

                    vc.vertex(pose, vx[iTL], vy[iTL]).texture(vu[iTL], vv[iTL]).color(vcol[iTL]);
                    vc.vertex(pose, vx[iBL], vy[iBL]).texture(vu[iBL], vv[iBL]).color(vcol[iBL]);
                    vc.vertex(pose, vx[iBR], vy[iBR]).texture(vu[iBR], vv[iBR]).color(vcol[iBR]);
                    vc.vertex(pose, vx[iTR], vy[iTR]).texture(vu[iTR], vv[iTR]).color(vcol[iTR]);
                }
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI_TEXTURED;
        }

        @Override
        public TextureSetup textureSetup() {
            return textureSetup;
        }

        @Override
        public ScreenRect scissorArea() {
            return scissorArea;
        }

        @Override
        public ScreenRect bounds() {
            return bounds;
        }
    }
}
