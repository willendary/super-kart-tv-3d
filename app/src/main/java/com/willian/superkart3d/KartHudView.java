package com.willian.superkart3d;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.Choreographer;
import android.view.View;

import java.util.Locale;

/**
 * 1080p Console Showroom Menu + Racing HUD with Sensitivity & Audio Mode controls.
 */
public class KartHudView extends View implements Choreographer.FrameCallback {

    private static final float W = 1920f;
    private static final float H = 1080f;

    private final KartRaceEngine engine;
    private final GamepadInput gamepad;
    private final KartSoundSynth sound;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path minimapPath = new Path();
    private int cachedMinimapTrack = -1;
    private boolean active = false;

    public KartHudView(Context context, KartRaceEngine engine, GamepadInput gamepad, KartSoundSynth sound) {
        super(context);
        this.engine = engine;
        this.gamepad = gamepad;
        this.sound = sound;
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
    }

    public void resumeHud() {
        if (!active) {
            active = true;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    public void pauseHud() {
        active = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!active) return;
        invalidate();
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int vw = getWidth(), vh = getHeight();
        if (vw <= 0 || vh <= 0) return;

        float scale = Math.min(vw / W, vh / H);
        canvas.save();
        canvas.translate((vw - W * scale) * 0.5f, (vh - H * scale) * 0.5f);
        canvas.scale(scale, scale);

        if (engine.lightningFlashAlpha > 0.01f) {
            int a = Math.min(220, Math.round(engine.lightningFlashAlpha * 230f));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor((a << 24) | 0xFFFFEA);
            canvas.drawRect(0, 0, W, H, paint);
        }

        int st = engine.state;
        if (st == KartRaceEngine.STATE_MENU) {
            drawShowroomGarageMenu(canvas);
        } else if (st == KartRaceEngine.STATE_FINISHED) {
            drawFinishPodium(canvas);
        } else {
            drawRaceHud(canvas);
            if (st == KartRaceEngine.STATE_COUNTDOWN) {
                drawCountdown(canvas);
            } else if (st == KartRaceEngine.STATE_PAUSED) {
                drawPauseModal(canvas);
            }
        }

        canvas.restore();
    }

    private void drawShowroomGarageMenu(Canvas canvas) {
        CarModels.RacerSpec spec = CarModels.SPECS[engine.playerCarChoice];
        Track3D tr = engine.getCurrentTrack();
        int row = engine.menuRow;

        drawCard(canvas, 48f, 26f, W - 96f, 94f, 0xCC090E20, 0xFFFFD600);
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(46f);
        textPaint.setColor(0xFFFFD600);
        canvas.drawText("SUPER KART TV 3D", 82f, 88f, textPaint);

        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setTextSize(20f);
        textPaint.setColor(gamepad.isGamepadConnected() ? 0xFF00FFA3 : 0xFFFFB800);
        String topInfo = "● " + gamepad.getDeviceLabel()
                + "   •   DIREÇÃO (O): " + GamepadInput.SENS_NAMES[gamepad.sensitivityPreset]
                + "   •   SOM (SHARE): " + sound.getAudioModeLabel();
        canvas.drawText(topInfo, W - 82f, 80f, textPaint);

        // Row 0: Game Mode Card
        boolean selMode = (row == 0);
        drawCard(canvas, 48f, 150f, 540f, 235f, selMode ? 0xE6101B3B : 0xC80B1226,
                selMode ? 0xFF00F5FF : 0xFF344670);
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(18f);
        textPaint.setColor(selMode ? 0xFF00F5FF : 0xFF8FA8C8);
        canvas.drawText("◄ MODO DE JOGO (" + (engine.selectedMode + 1) + "/4) ►", 74f, 188f, textPaint);

        textPaint.setTextSize(32f);
        textPaint.setColor(0xFFFFFFFF);
        canvas.drawText(KartRaceEngine.MODE_NAMES[engine.selectedMode], 74f, 234f, textPaint);
        drawWrappedText(canvas, KartRaceEngine.MODE_DESCS[engine.selectedMode], 74f, 272f, 488f, 20f, 0xFFC5D6EC);

        // Row 2: Track & Landscape Card
        boolean selTrack = (row == 2);
        drawCard(canvas, 48f, 410f, 540f, 275f, selTrack ? 0xE6101B3B : 0xC80B1226,
                selTrack ? 0xFFFF2EC4 : 0xFF344670);
        textPaint.setTextSize(18f);
        textPaint.setColor(selTrack ? 0xFFFF77C8 : 0xFF8FA8C8);
        canvas.drawText("◄ PAISAGEM / PISTA (" + (tr.id + 1) + "/3) ►   " + tr.cupName, 74f, 448f, textPaint);

        textPaint.setTextSize(34f);
        textPaint.setColor(0xFFFFFFFF);
        canvas.drawText(tr.trackName, 74f, 494f, textPaint);
        drawWrappedText(canvas, tr.description, 74f, 530f, 488f, 19f, 0xFFC5D6EC);

        int bestMs = engine.getBestRaceTimeMs(tr.id, engine.selectedMode);
        int bestRank = engine.getBestRank(tr.id);
        textPaint.setTextSize(19f);
        textPaint.setColor(0xFFFFD600);
        canvas.drawText("RECORDE MODO: " + formatMs(bestMs)
                + (bestRank > 0 ? "   •   TROFÉU: " + bestRank + "º" : ""), 74f, 654f, textPaint);

        // Row 1: Vehicle & Driver Showroom Spec Sheet
        boolean selCar = (row == 1);
        drawCard(canvas, W - 588f, 150f, 540f, 535f, selCar ? 0xE6101B3B : 0xC80B1226,
                selCar ? spec.primaryColor : 0xFF344670);

        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(18f);
        textPaint.setColor(selCar ? 0xFFFFEA00 : 0xFF8FA8C8);
        canvas.drawText("◄ CARRO & PILOTO (" + (spec.id + 1) + "/6) ►", W - 560f, 188f, textPaint);

        textPaint.setTextSize(35f);
        textPaint.setColor(spec.primaryColor);
        canvas.drawText(spec.carName, W - 560f, 236f, textPaint);

        textPaint.setTextSize(25f);
        textPaint.setColor(0xFFFFFFFF);
        canvas.drawText("PILOTO: " + spec.driverName, W - 560f, 276f, textPaint);

        textPaint.setTextSize(18f);
        textPaint.setColor(0xFF00FFA3);
        canvas.drawText(spec.roleTag, W - 560f, 308f, textPaint);

        drawStatBar(canvas, W - 560f, 348f, "VELOCIDADE MÁX", spec.statSpeed, 0xFFFF2E55);
        drawStatBar(canvas, W - 560f, 422f, "ACELERAÇÃO", spec.statAccel, 0xFFFFB800);
        drawStatBar(canvas, W - 560f, 496f, "CURVA / DRIFT", spec.statHandling, 0xFF00E5FF);
        drawStatBar(canvas, W - 560f, 570f, "MINI-TURBO", spec.statTurbo, 0xFFD500F9);

        drawCard(canvas, W * 0.5f - 340f, H - 188f, 680f, 146f, 0xDD090E20, 0xFF00E676);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF00E676);
        rect.set(W * 0.5f - 295f, H - 168f, W * 0.5f + 295f, H - 104f);
        canvas.drawRoundRect(rect, 14f, 14f, paint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(29f);
        textPaint.setColor(0xFF051218);
        canvas.drawText("APERTE  [ X / OPTIONS ]  PARA CORRER!", W * 0.5f, H - 125f, textPaint);

        textPaint.setTextSize(18f);
        textPaint.setColor(0xFFD0DEEF);
        canvas.drawText("▲/▼ Categoria  •  ◄/► ou L1/R1 Troca  •  O Sensibilidade  •  SHARE Áudio",
                W * 0.5f, H - 64f, textPaint);
    }

    private void drawStatBar(Canvas canvas, float x, float y, String label, int val10, int color) {
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(17f);
        textPaint.setColor(0xFFD0DEEF);
        canvas.drawText(label, x, y, textPaint);

        float bw = 480f, bh = 20f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF18223D);
        rect.set(x, y + 10f, x + bw, y + 10f + bh);
        canvas.drawRoundRect(rect, 8f, 8f, paint);

        paint.setColor(color);
        rect.set(x, y + 10f, x + bw * (val10 / 10f), y + 10f + bh);
        canvas.drawRoundRect(rect, 8f, 8f, paint);
    }

    private void drawWrappedText(Canvas canvas, String text, float x, float y, float maxWidth, float size, int color) {
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(size);
        textPaint.setColor(color);
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        float curY = y;
        for (String w : words) {
            String test = line.length() == 0 ? w : (line + " " + w);
            if (textPaint.measureText(test) > maxWidth && line.length() > 0) {
                canvas.drawText(line.toString(), x, curY, textPaint);
                line.setLength(0); line.append(w);
                curY += size * 1.35f;
            } else {
                line.setLength(0); line.append(test);
            }
        }
        if (line.length() > 0) canvas.drawText(line.toString(), x, curY, textPaint);
    }

    private void drawRaceHud(Canvas canvas) {
        KartRaceEngine.Kart p = engine.karts[0];
        Track3D tr = engine.getCurrentTrack();

        drawItemBoxHud(canvas, p);

        drawCard(canvas, 42f, 34f, 390f, 134f, 0xCC0B1124, 0xFF00E5FF);
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(22f);
        textPaint.setColor(0xFFFFEA00);

        if (engine.selectedMode == KartRaceEngine.MODE_KNOCKOUT) {
            int kSec = Math.max(0, (int) Math.ceil(engine.knockoutTimer));
            textPaint.setColor(kSec <= 5 ? 0xFFFF2E55 : 0xFFFF9100);
            canvas.drawText("💀 ELIMINAÇÃO EM: " + kSec + "s", 66f, 70f, textPaint);
            textPaint.setTextSize(20f);
            textPaint.setColor(0xFFFFFFFF);
            canvas.drawText("VIVOS NA PISTA: " + engine.activeRacersRemaining + " / 6", 66f, 102f, textPaint);
        } else {
            canvas.drawText("VOLTA  " + p.lap + " / " + KartRaceEngine.TOTAL_LAPS, 66f, 70f, textPaint);
            textPaint.setTextSize(19f);
            textPaint.setColor(0xFF9AB4D8);
            String sub = (engine.selectedMode == KartRaceEngine.MODE_MAYHEM)
                    ? ("⚔️ NOCAUTES: " + p.knockouts)
                    : KartRaceEngine.MODE_NAMES[engine.selectedMode];
            canvas.drawText(sub, 66f, 100f, textPaint);
        }

        textPaint.setTextSize(30f);
        textPaint.setColor(0xFFFFFFFF);
        canvas.drawText(formatMs(engine.raceTimeMs), 66f, 146f, textPaint);

        drawMinimap(canvas, tr, W - 266f, 34f, 224f, 200f);

        if (engine.selectedMode != KartRaceEngine.MODE_TIME_TRIAL) {
            drawPositionBadge(canvas, p.place, engine.activeRacersRemaining, 42f, H - 196f);
        }

        drawSpeedAndDriftHud(canvas, p, W - 442f, H - 172f);

        if (engine.alertTimer > 0f && !engine.alertText.isEmpty()) {
            drawCard(canvas, W * 0.5f - 340f, 212f, 680f, 72f, 0xDD0B1022, engine.alertColor);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTextSize(31f);
            textPaint.setColor(engine.alertColor);
            canvas.drawText(engine.alertText, W * 0.5f, 259f, textPaint);
        }
    }

    private void drawItemBoxHud(Canvas canvas, KartRaceEngine.Kart p) {
        float bx = W * 0.5f - 82f, by = 28f, size = 136f;
        boolean golden = p.goldenTimer > 0f;
        int showItem = golden ? KartRaceEngine.ITEM_GOLDEN_MUSHROOM
                : (p.rouletteTimer > 0f ? p.rouletteDisplayItem : p.heldItem);

        int borderCol = golden ? 0xFFFFD600
                : (p.rouletteTimer > 0f ? 0xFFFF2EC4 : (showItem != 0 ? 0xFFFFEA00 : 0x77FFFFFF));
        drawCard(canvas, bx, by, size, size, 0xCC0D1326, borderCol);

        float cx = bx + size * 0.5f, cy = by + size * 0.5f;
        if (showItem == KartRaceEngine.ITEM_NONE) {
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTextSize(64f);
            textPaint.setColor(0x44FFFFFF);
            canvas.drawText("?", cx, cy + 22f, textPaint);
        } else {
            drawPowerIcon(canvas, showItem, cx, cy);
            if (p.rouletteTimer <= 0f) {
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setTextSize(18f);
                textPaint.setColor(0xFFFFEA00);
                String extra = golden ? String.format(Locale.US, " (%.1fs)", p.goldenTimer)
                        : (p.timeTrialMushrooms > 0 ? (" x" + p.timeTrialMushrooms) : " [L1 / □]");
                canvas.drawText(KartRaceEngine.ITEM_NAMES[showItem] + extra, cx, by + size + 26f, textPaint);
            }
        }
    }

    private void drawPowerIcon(Canvas canvas, int item, float cx, float cy) {
        paint.setStyle(Paint.Style.FILL);
        switch (item) {
            case KartRaceEngine.ITEM_MUSHROOM:
            case KartRaceEngine.ITEM_GOLDEN_MUSHROOM: {
                boolean gold = (item == KartRaceEngine.ITEM_GOLDEN_MUSHROOM);
                paint.setColor(gold ? 0xFFFFECB3 : 0xFFFFF3E0);
                rect.set(cx - 18f, cy + 4f, cx + 18f, cy + 38f);
                canvas.drawRoundRect(rect, 8f, 8f, paint);
                paint.setColor(gold ? 0xFFFFC400 : 0xFFFF2E4C);
                rect.set(cx - 42f, cy - 38f, cx + 42f, cy + 16f);
                canvas.drawArc(rect, 180f, 180f, true, paint);
                paint.setColor(0xFFFFFFFF);
                canvas.drawCircle(cx, cy - 22f, 8f, paint);
                canvas.drawCircle(cx - 21f, cy - 12f, 6.5f, paint);
                canvas.drawCircle(cx + 21f, cy - 12f, 6.5f, paint);
                if (gold) {
                    paint.setColor(0xFFFFEA00);
                    canvas.drawRect(cx - 20f, cy - 48f, cx + 20f, cy - 38f, paint);
                }
                break;
            }
            case KartRaceEngine.ITEM_GREEN_SHELL:
            case KartRaceEngine.ITEM_RED_SHELL:
            case KartRaceEngine.ITEM_BLUE_ORB: {
                int col = item == KartRaceEngine.ITEM_BLUE_ORB ? 0xFF00B0FF
                        : (item == KartRaceEngine.ITEM_RED_SHELL ? 0xFFFF2E55 : 0xFF00E676);
                paint.setColor(col);
                canvas.drawCircle(cx, cy, 34f, paint);
                paint.setColor(0xFFFFFFFF);
                if (item == KartRaceEngine.ITEM_BLUE_ORB) {
                    canvas.drawRect(cx - 48f, cy - 14f, cx - 28f, cy + 8f, paint);
                    canvas.drawRect(cx + 28f, cy - 14f, cx + 48f, cy + 8f, paint);
                }
                rect.set(cx - 36f, cy + 10f, cx + 36f, cy + 22f);
                canvas.drawRoundRect(rect, 6f, 6f, paint);
                break;
            }
            case KartRaceEngine.ITEM_BANANA: {
                paint.setColor(0xFFFFEA00);
                Path bp = new Path();
                bp.moveTo(cx - 22f, cy + 28f);
                bp.quadTo(cx + 34f, cy + 10f, cx + 14f, cy - 36f);
                bp.quadTo(cx - 4f, cy + 2f, cx - 22f, cy + 28f);
                canvas.drawPath(bp, paint);
                break;
            }
            case KartRaceEngine.ITEM_BOMB: {
                paint.setColor(0xFF222836);
                canvas.drawCircle(cx, cy + 6f, 32f, paint);
                paint.setColor(0xFFFFD600);
                canvas.drawRect(cx - 10f, cy - 32f, cx + 10f, cy - 22f, paint);
                paint.setColor(0xFFFF5500);
                canvas.drawCircle(cx + 8f, cy - 38f, 10f, paint);
                break;
            }
            case KartRaceEngine.ITEM_STAR: {
                paint.setColor(0xFFFFD600);
                drawStarShape(canvas, cx, cy, 40f, 18f);
                break;
            }
            case KartRaceEngine.ITEM_LIGHTNING: {
                paint.setColor(0xFFFFEA00);
                Path lp = new Path();
                lp.moveTo(cx + 10f, cy - 40f);
                lp.lineTo(cx - 22f, cy + 4f);
                lp.lineTo(cx + 2f, cy + 4f);
                lp.lineTo(cx - 12f, cy + 42f);
                lp.lineTo(cx + 24f, cy - 6f);
                lp.lineTo(cx, cy - 6f);
                lp.close();
                canvas.drawPath(lp, paint);
                break;
            }
            case KartRaceEngine.ITEM_SHIELD_EMP: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(7f);
                paint.setColor(0xFF00F5FF);
                canvas.drawCircle(cx, cy, 34f, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x5500F5FF);
                canvas.drawCircle(cx, cy, 26f, paint);
                break;
            }
        }
    }

    private void drawStarShape(Canvas canvas, float cx, float cy, float outerR, float innerR) {
        Path sp = new Path();
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2.0 + i * Math.PI / 5.0;
            float r = (i % 2 == 0) ? outerR : innerR;
            float x = cx + (float) Math.cos(ang) * r;
            float y = cy + (float) Math.sin(ang) * r;
            if (i == 0) sp.moveTo(x, y); else sp.lineTo(x, y);
        }
        sp.close();
        canvas.drawPath(sp, paint);
    }

    private void drawPositionBadge(Canvas canvas, int place, int totalActive, float x, float y) {
        int col = place == 1 ? 0xFFFFD600 : (place == 2 ? 0xFFE0E8F0 : (place == 3 ? 0xFFFF9E40 : 0xFF00E5FF));
        if (engine.selectedMode == KartRaceEngine.MODE_KNOCKOUT && place == totalActive) col = 0xFFFF2E55;
        drawCard(canvas, x, y, 215f, 156f, 0xCC0D1326, col);

        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(100f);
        textPaint.setColor(col);
        canvas.drawText(place + "º", x + 22f, y + 112f, textPaint);

        textPaint.setTextSize(26f);
        textPaint.setColor(0xFFB8CBE4);
        canvas.drawText("/ " + totalActive, x + 144f, y + 128f, textPaint);
    }

    private void drawSpeedAndDriftHud(Canvas canvas, KartRaceEngine.Kart p, float x, float y) {
        int border = p.shieldTimer > 0f ? 0xFF00FFFF
                : (p.drifting && p.driftStage > 0
                ? (p.driftStage == 3 ? 0xFFFF2EC4 : (p.driftStage == 2 ? 0xFFFF9100 : 0xFF00E5FF))
                : 0xFF3D5AFE);
        drawCard(canvas, x, y, 400f, 136f, 0xCC0D1326, border);

        int kmh = Math.max(0, Math.round(p.speed * 2.55f));
        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setTextSize(58f);
        textPaint.setColor(p.boostTimer > 0f || p.goldenTimer > 0f ? 0xFFFFEA00 : 0xFFFFFFFF);
        canvas.drawText(String.valueOf(kmh), x + 155f, y + 66f, textPaint);

        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(20f);
        textPaint.setColor(0xFF9AB0D0);
        canvas.drawText("KM/H", x + 165f, y + 64f, textPaint);

        float bx = x + 165f, by = y + 24f, bw = 208f, bh = 16f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF1A2440);
        rect.set(bx, by, bx + bw, by + bh);
        canvas.drawRoundRect(rect, 6f, 6f, paint);

        if (p.drifting) {
            float prog = Math.min(1f, p.driftTimer / 2.85f);
            paint.setColor(p.driftStage == 3 ? 0xFFFF2EC4 : (p.driftStage == 2 ? 0xFFFF9100 : 0xFF00E5FF));
            rect.set(bx, by, bx + bw * prog, by + bh);
            canvas.drawRoundRect(rect, 6f, 6f, paint);
        }

        textPaint.setTextSize(15.5f);
        textPaint.setColor(0xFFD0DEEF);
        canvas.drawText("R2/X Acelera • L2/R1 Drift • L1/□ Poder • △ Câm", x + 20f, y + 110f, textPaint);
    }

    private void drawMinimap(Canvas canvas, Track3D tr, float x, float y, float w, float h) {
        drawCard(canvas, x, y, w, h, 0xAA0B1020, 0x66FFFFFF);

        float pad = 22f;
        float sx = Math.max(1f, tr.maxX - tr.minX);
        float sz = Math.max(1f, tr.maxZ - tr.minZ);
        float sc = Math.min((w - pad * 2f) / sx, (h - pad * 2f) / sz);
        float ox = x + (w - sx * sc) * 0.5f - tr.minX * sc;
        float oy = y + (h - sz * sc) * 0.5f - tr.minZ * sc;

        if (cachedMinimapTrack != tr.id) {
            cachedMinimapTrack = tr.id;
            minimapPath.reset();
            for (int i = 0; i < Track3D.N; i++) {
                if (i == 0) minimapPath.moveTo(tr.cx[i], tr.cz[i]);
                else minimapPath.lineTo(tr.cx[i], tr.cz[i]);
            }
            minimapPath.close();
        }

        canvas.save();
        canvas.translate(ox, oy);
        canvas.scale(sc, sc);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(7f / sc);
        paint.setColor(0x66FFFFFF);
        canvas.drawPath(minimapPath, paint);

        paint.setStyle(Paint.Style.FILL);
        for (int i = KartRaceEngine.KART_COUNT - 1; i >= 0; i--) {
            KartRaceEngine.Kart k = engine.karts[i];
            if (k.eliminated) continue;
            paint.setColor(CarModels.SPECS[k.modelIdx].primaryColor);
            float r = k.isPlayer ? (8.5f / sc) : (5.5f / sc);
            canvas.drawCircle(k.x, k.z, r, paint);
            if (k.isPlayer) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2.2f / sc);
                paint.setColor(0xFFFFFFFF);
                canvas.drawCircle(k.x, k.z, r + 1.5f / sc, paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }
        canvas.restore();
    }

    private void drawCountdown(Canvas canvas) {
        int sec = Math.max(1, (int) Math.ceil(engine.countdownSec));
        int col = sec == 3 ? 0xFFFF2E55 : (sec == 2 ? 0xFFFFB800 : 0xFF00E676);
        drawCard(canvas, W * 0.5f - 105f, H * 0.5f - 125f, 210f, 185f, 0xDD0B1022, col);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(118f);
        textPaint.setColor(col);
        canvas.drawText(String.valueOf(sec), W * 0.5f, H * 0.5f + 12f, textPaint);

        textPaint.setTextSize(20f);
        textPaint.setColor(0xFFFFFFFF);
        canvas.drawText("SEGURE R2 OU X NO '1' PARA LARGADA TURBO!", W * 0.5f, H * 0.5f + 102f, textPaint);
    }

    private void drawFinishPodium(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xB2060916);
        canvas.drawRect(0, 0, W, H, paint);

        KartRaceEngine.Kart p = engine.karts[0];
        String headline = p.eliminated ? ("💀 ELIMINADO — " + p.place + "º LUGAR")
                : (p.place == 1 ? "🏆 1º LUGAR — CAMPEÃO!! 🏆"
                : (p.place <= 3 ? "🎉 PÓDIO: " + p.place + "º LUGAR! 🎉" : "FIM DE PROVA — " + p.place + "º LUGAR"));
        int hCol = (!p.eliminated && p.place == 1) ? 0xFFFFD600 : (p.place <= 3 ? 0xFF00FFA3 : 0xFF00E5FF);

        float pw = 920f, ph = 670f;
        float px = (W - pw) * 0.5f, py = (H - ph) * 0.5f;
        drawCard(canvas, px, py, pw, ph, 0xEE0C1226, hCol);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(44f);
        textPaint.setColor(hCol);
        canvas.drawText(headline, W * 0.5f, py + 70f, textPaint);

        textPaint.setTextSize(23f);
        textPaint.setColor(0xFFD0DEEF);
        canvas.drawText(KartRaceEngine.MODE_NAMES[engine.selectedMode] + "  •  TEMPO: " + formatMs(p.finishTimeMs),
                W * 0.5f, py + 112f, textPaint);

        for (int i = 0; i < KartRaceEngine.KART_COUNT; i++) {
            KartRaceEngine.Kart k = engine.standings[i];
            if (engine.selectedMode == KartRaceEngine.MODE_TIME_TRIAL && !k.isPlayer) continue;

            float ry = py + 142f + i * 56f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(k.isPlayer ? 0x5500E5FF : 0x44162040);
            rect.set(px + 54f, ry, px + pw - 54f, ry + 46f);
            canvas.drawRoundRect(rect, 10f, 10f, paint);

            CarModels.RacerSpec sp = CarModels.SPECS[k.modelIdx];
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setTextSize(22f);
            textPaint.setColor(k.isPlayer ? 0xFFFFEA00 : (k.eliminated ? 0xFF8899B0 : 0xFFFFFFFF));
            canvas.drawText((i + 1) + "º  " + k.name + "  —  " + sp.carName, px + 78f, ry + 31f, textPaint);

            textPaint.setTextAlign(Paint.Align.RIGHT);
            textPaint.setColor(sp.primaryColor);
            String rightTag = (engine.selectedMode == KartRaceEngine.MODE_MAYHEM)
                    ? (k.knockouts + " KOs") : (k.eliminated ? "ELIMINADO" : "");
            canvas.drawText(rightTag, px + pw - 78f, ry + 31f, textPaint);
        }

        String[] btns = {"Jogar Novamente", "Próxima Pista", "Voltar à Garagem 3D"};
        for (int b = 0; b < btns.length; b++) {
            float bx = px + 52f + b * 278f;
            float by = py + ph - 94f;
            boolean sel = engine.finishMenuIdx == b;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(sel ? 0xFFFFD600 : 0xFF1A2544);
            rect.set(bx, by, bx + 258f, by + 56f);
            canvas.drawRoundRect(rect, 12f, 12f, paint);

            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTextSize(21f);
            textPaint.setColor(sel ? 0xFF080C18 : 0xFFFFFFFF);
            canvas.drawText(btns[b], bx + 129f, by + 36f, textPaint);
        }
    }

    private void drawPauseModal(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xB4060814);
        canvas.drawRect(0, 0, W, H, paint);

        float pw = 610f, ph = 480f;
        float px = (W - pw) * 0.5f, py = (H - ph) * 0.5f;
        drawCard(canvas, px, py, pw, ph, 0xEE0C1226, 0xFF00E5FF);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(42f);
        textPaint.setColor(0xFFFFFFFF);
        canvas.drawText("PAUSADO", W * 0.5f, py + 66f, textPaint);

        String[] opts = {
                "Continuar Corrida",
                "Sensibilidade Direção: " + GamepadInput.SENS_NAMES[gamepad.sensitivityPreset],
                "Áudio: " + sound.getAudioModeLabel(),
                "Reiniciar Corrida",
                "Voltar à Garagem 3D"
        };
        for (int i = 0; i < opts.length; i++) {
            float oy = py + 106f + i * 66f;
            boolean sel = engine.pauseIndex == i;
            if (sel) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF00E5FF);
                rect.set(px + 36f, oy, px + pw - 36f, oy + 50f);
                canvas.drawRoundRect(rect, 10f, 10f, paint);
            }
            textPaint.setTextSize(22f);
            textPaint.setColor(sel ? 0xFF060A14 : 0xFFFFFFFF);
            canvas.drawText(opts[i], W * 0.5f, oy + 33f, textPaint);
        }
    }

    private void drawCard(Canvas canvas, float x, float y, float w, float h, int bgCol, int borderCol) {
        rect.set(x, y, x + w, y + h);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(bgCol);
        canvas.drawRoundRect(rect, 18f, 18f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(borderCol);
        canvas.drawRoundRect(rect, 18f, 18f, paint);
    }

    private static String formatMs(int ms) {
        if (ms <= 0) return "--:--.---";
        return String.format(Locale.US, "%d:%02d.%03d", ms / 60000, (ms % 60000) / 1000, ms % 1000);
    }
}
