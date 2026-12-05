package com.willian.superkart3d;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.opengl.GLES20;
import android.opengl.GLUtils;

/**
 * Generates dedicated full-resolution 512x512 seamless GL_REPEAT mipmapped textures
 * (smooth anti-aliased gradients & fine procedural detail — zero blocky low-res atlas pixels!).
 */
public class ProceduralTextures {

    public static class TexSet {
        public int white;
        public int roadAsphalt;
        public int roadRainbow;
        public int startChecker;
        public int boostPad;
        public int grass;
        public int water;
        public int lava;
    }

    public static TexSet createAllTextures() {
        TexSet set = new TexSet();
        set.white = makeSolidWhite();
        set.roadAsphalt = makeRoadAsphalt(512);
        set.roadRainbow = makeRainbowRoad(512);
        set.startChecker = makeChecker(512);
        set.boostPad = makeBoostPad(512);
        set.grass = makeSoftLandscape(512, 0xFF288E38, 0xFF39AB4A, 0xFF1F742C);
        set.water = makeSmoothWater(512);
        set.lava = makeSmoothLava(512);
        return set;
    }

    private static int uploadRepeatTexture(Bitmap bmp) {
        int[] tex = new int[1];
        GLES20.glGenTextures(1, tex, 0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0]);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0);
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
        bmp.recycle();
        return tex[0];
    }

    private static int makeSolidWhite() {
        Bitmap bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888);
        bmp.eraseColor(0xFFFFFFFF);
        return uploadRepeatTexture(bmp);
    }

    private static int makeRoadAsphalt(int s) {
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Smooth crowned highway asphalt gradient across width (u = 0..1)
        p.setShader(new LinearGradient(0, 0, s, 0,
                new int[]{0xFF2B303C, 0xFF383E4E, 0xFF2E3340, 0xFF383E4E, 0xFF2B303C},
                new float[]{0f, 0.25f, 0.5f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, s, s, p);
        p.setShader(null);

        // Ultra-fine subtle grain (1px anti-aliased dots at very low alpha so it never looks pixelated)
        int rng = 0x12345678;
        for (int i = 0; i < 6000; i++) {
            rng = rng * 1664525 + 1013904223;
            float x = ((rng >>> 16) & 0x1FF);
            rng = rng * 1664525 + 1013904223;
            float y = ((rng >>> 16) & 0x1FF);
            p.setColor(((i & 1) == 0) ? 0x14FFFFFF : 0x16000000);
            c.drawCircle(x, y, 1.2f, p);
        }

        // Crisp painted shoulder stripes (red/white subtle outer edge + clean white racing line)
        p.setColor(0xEEFFFFFF);
        c.drawRect(s * 0.045f, 0, s * 0.062f, s, p);
        c.drawRect(s * 0.938f, 0, s * 0.955f, s, p);

        // Smooth center dashed yellow/white line
        p.setColor(0xCCFFD54F);
        c.drawRoundRect(s * 0.492f, s * 0.08f, s * 0.508f, s * 0.42f, 4f, 4f, p);
        c.drawRoundRect(s * 0.492f, s * 0.58f, s * 0.508f, s * 0.92f, 4f, 4f, p);

        return uploadRepeatTexture(bmp);
    }

    private static int makeRainbowRoad(int s) {
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Smooth continuous rainbow glass gradient (zero blocky stripes!)
        p.setShader(new LinearGradient(0, 0, s, 0,
                new int[]{0xFFFF2E63, 0xFFFF9100, 0xFFFFEA00, 0xFF00E676, 0xFF00E5FF, 0xFF651FFF, 0xFFFF2E63},
                null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, s, s, p);

        // Subtle glowing glass tile sheen
        p.setShader(new LinearGradient(0, 0, 0, s,
                new int[]{0x44FFFFFF, 0x00FFFFFF, 0x33FFFFFF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, s, s, p);
        p.setShader(null);

        p.setColor(0xAAFFFFFF);
        c.drawRect(s * 0.02f, 0, s * 0.04f, s, p);
        c.drawRect(s * 0.96f, 0, s * 0.98f, s, p);
        return uploadRepeatTexture(bmp);
    }

    private static int makeChecker(int s) {
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int cols = 12, rows = 4;
        float cw = s / (float) cols, rh = s / (float) rows;
        for (int r = 0; r < rows; r++) {
            for (int col = 0; col < cols; col++) {
                p.setColor(((r + col) % 2 == 0) ? 0xFFF8FAFF : 0xFF181C26);
                c.drawRect(col * cw, r * rh, (col + 1) * cw, (r + 1) * rh, p);
            }
        }
        return uploadRepeatTexture(bmp);
    }

    private static int makeBoostPad(int s) {
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, s, s, 0xFF00B0FF, 0xFFD500F9, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, s, s, p);
        p.setShader(null);

        p.setColor(0xFFFFEA00);
        for (int i = 0; i < 3; i++) {
            float y = s * (0.20f + i * 0.30f);
            Path ch = new Path();
            ch.moveTo(s * 0.14f, y + 48f);
            ch.lineTo(s * 0.50f, y - 24f);
            ch.lineTo(s * 0.86f, y + 48f);
            ch.lineTo(s * 0.86f, y + 12f);
            ch.lineTo(s * 0.50f, y - 60f);
            ch.lineTo(s * 0.14f, y + 12f);
            ch.close();
            c.drawPath(ch, p);
        }
        return uploadRepeatTexture(bmp);
    }

    private static int makeSoftLandscape(int s, int base, int hi, int lo) {
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawColor(base);

        // Soft organic airbrushed patches (never sharp blocky squares!)
        int rng = 0x778899AA;
        for (int i = 0; i < 220; i++) {
            rng = rng * 1664525 + 1013904223;
            float x = ((rng >>> 16) & 0x1FF);
            rng = rng * 1664525 + 1013904223;
            float y = ((rng >>> 16) & 0x1FF);
            float rad = 18f + (i % 28);
            int col = ((i & 1) == 0) ? hi : lo;
            p.setShader(new RadialGradient(x, y, rad, (col & 0x00FFFFFF) | 0x55000000,
                    col & 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, rad, p);
        }
        p.setShader(null);
        return uploadRepeatTexture(bmp);
    }

    private static int makeSmoothWater(int s) {
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, s, s, 0xFF0277BD, 0xFF00BCD4, Shader.TileMode.MIRROR));
        c.drawRect(0, 0, s, s, p);
        p.setShader(null);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5f);
        p.setColor(0x33FFFFFF);
        for (int y = 32; y < s; y += 64) {
            Path w = new Path();
            w.moveTo(0, y);
            w.cubicTo(s * 0.25f, y - 22f, s * 0.75f, y + 22f, s, y);
            c.drawPath(w, p);
        }
        return uploadRepeatTexture(bmp);
    }

    private static int makeSmoothLava(int s) {
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawColor(0xFF280D12);

        for (int i = 0; i < 36; i++) {
            float x = ((i * 97) % s);
            float y = ((i * 151) % s);
            float r = 45f + (i % 40);
            p.setShader(new RadialGradient(x, y, r,
                    new int[]{0xFFFFEA00, 0xFFFF5500, 0x00280D12},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r, p);
        }
        p.setShader(null);
        return uploadRepeatTexture(bmp);
    }
}
