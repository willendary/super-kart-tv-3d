package com.willian.superkart3d;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Super Kart TV 3D — Simulation Engine with Recalibrated Smooth Steering & Stability!
 */
public class KartRaceEngine {

    public static final int STATE_MENU = 0;
    public static final int STATE_COUNTDOWN = 1;
    public static final int STATE_RACING = 2;
    public static final int STATE_FINISHED = 3;
    public static final int STATE_PAUSED = 4;

    public static final int MODE_GRAND_PRIX = 0;
    public static final int MODE_KNOCKOUT = 1;
    public static final int MODE_MAYHEM = 2;
    public static final int MODE_TIME_TRIAL = 3;

    public static final String[] MODE_NAMES = {
            "COPA GRAND PRIX",
            "ELIMINAÇÃO (KNOCKOUT)",
            "COMBATE 200CC CAOS",
            "CONTRA O RELÓGIO"
    };

    public static final String[] MODE_DESCS = {
            "Corrida clássica de 3 voltas contra os 5 pilotos rivais e todos os 10 poderes!",
            "A cada 22s o último colocado EXPLODE e é eliminado até sobrar 1 campeão!",
            "Velocidade 200cc, caixas instantâneas e pontuação de nocautes!",
            "Pista livre com 3 Cogumelos Turbo por corrida para cravar o recorde absoluto!"
    };

    public static final int ITEM_NONE = 0;
    public static final int ITEM_MUSHROOM = 1;
    public static final int ITEM_GOLDEN_MUSHROOM = 2;
    public static final int ITEM_GREEN_SHELL = 3;
    public static final int ITEM_RED_SHELL = 4;
    public static final int ITEM_BLUE_ORB = 5;
    public static final int ITEM_BANANA = 6;
    public static final int ITEM_BOMB = 7;
    public static final int ITEM_STAR = 8;
    public static final int ITEM_LIGHTNING = 9;
    public static final int ITEM_SHIELD_EMP = 10;

    public static final String[] ITEM_NAMES = {
            "", "COGUMELO TURBO", "COGUMELO DOURADO!", "CASCO VERDE",
            "MÍSSIL TELEGUIADO", "ORBE AZUL CAÇA-LÍDER", "BANANA",
            "BOMBA EXPLOSIVA", "SUPER ESTRELA", "RAIO TROVÃO", "ESCUDO + PULSO EMP"
    };

    public static final int TOTAL_LAPS = 3;
    public static final int KART_COUNT = 6;
    private static final float KNOCKOUT_INTERVAL_SEC = 22.0f;

    public static class Kart {
        public final int id;
        public final boolean isPlayer;
        public int modelIdx;
        public String name;
        public String driverName;

        public float x, y, z;
        public float speed;
        public float yaw;
        public float angVel = 0f;
        public float pitch;
        public float steerInput;
        public float wheelSpinDeg;

        public float hopOffset = 0f, hopVel = 0f;
        public boolean prevDriftBtn = false;
        public boolean drifting = false;
        public float driftDir = 0f, driftTimer = 0f;
        public int driftStage = 0;
        public float driftVisualSlip = 0f;

        public float boostTimer = 0f, boostPower = 0f;
        public float goldenTimer = 0f;
        public float starTimer = 0f;
        public float shieldTimer = 0f;
        public float spinoutTimer = 0f, spinoutAngle = 0f;
        public float invulnTimer = 0f;
        public float shrunkTimer = 0f;
        public float fallingTimer = 0f, fallVelY = 0f;

        public int heldItem = ITEM_NONE;
        public float rouletteTimer = 0f;
        public int rouletteDisplayItem = ITEM_MUSHROOM;
        public float aiItemUseDelay = 0f;
        public int timeTrialMushrooms = 0;

        public int sampleIdx = 0;
        public int lap = 1;
        public boolean passedHalfway = false;
        public boolean passedQuarter3 = false;
        public float totalProgress = 0f;
        public int place = 1;
        public boolean finished = false;
        public boolean eliminated = false;
        public int finishTimeMs = 0;
        public int knockouts = 0;

        public float aiLaneOffset = 0f;
        public float aiBaseSkill = 1.0f;

        public Kart(int id, boolean isPlayer) {
            this.id = id;
            this.isPlayer = isPlayer;
        }
    }

    public static class WorldItem {
        public boolean active = true;
        public int type;
        public int ownerId;
        public float x, y, z;
        public float vx, vy, vz;
        public int sampleIdx;
        public float lifeTimer;
        public float explodingTimer = 0f;
        public float explosionRadius = 1.0f;
    }

    private final SharedPreferences prefs;
    private final Track3D[] tracks;
    private final GamepadInput gamepad;
    private final KartSoundSynth sound;

    public final Kart[] karts = new Kart[KART_COUNT];
    public final Kart[] standings = new Kart[KART_COUNT];
    public final List<WorldItem> activeItems = new ArrayList<>();
    private final Track3D.SampleHit hitTmp = new Track3D.SampleHit();

    public volatile int state = STATE_MENU;
    public volatile int menuRow = 1;
    public volatile int selectedMode = MODE_GRAND_PRIX;
    public volatile int playerCarChoice = 0;
    public volatile int selectedTrackIdx = 0;
    public volatile int camDistMode = 1;
    public volatile int pauseIndex = 0;
    public volatile int finishMenuIdx = 0;

    public volatile float showroomX, showroomY, showroomZ;

    public volatile float countdownSec = 3.2f;
    private int lastBeepInt = 4;
    public volatile int raceTimeMs = 0;
    public volatile float knockoutTimer = KNOCKOUT_INTERVAL_SEC;
    private int lastKnockoutWarnSec = -1;
    public volatile int activeRacersRemaining = KART_COUNT;
    public volatile float lightningFlashAlpha = 0f;
    private float lightningCooldown = 0f;
    private float blueOrbCooldown = 0f;

    public volatile String alertText = "";
    public volatile int alertColor = 0xFFFFEA00;
    public volatile float alertTimer = 0f;

    public volatile float camEyeX, camEyeY, camEyeZ;
    public volatile float camLookX, camLookY, camLookZ;
    private float smoothCamYaw = 0f;
    private int rng = 0x5A3C9E71;

    public KartRaceEngine(Context context, GamepadInput gamepad, KartSoundSynth sound) {
        this.prefs = context.getSharedPreferences("super_kart_3d_v2_prefs", Context.MODE_PRIVATE);
        this.tracks = Track3D.createAllTracks();
        this.gamepad = gamepad;
        this.sound = sound;

        for (int i = 0; i < KART_COUNT; i++) {
            karts[i] = new Kart(i, i == 0);
            standings[i] = karts[i];
        }
        setupGrid(0);
    }

    public Track3D[] getTracks() { return tracks; }
    public Track3D getCurrentTrack() { return tracks[selectedTrackIdx]; }

    public int getBestRaceTimeMs(int trackId, int mode) {
        return prefs.getInt("best_time_" + trackId + "_m" + mode, 0);
    }

    public int getBestRank(int trackId) {
        return prefs.getInt("best_rank_" + trackId, 0);
    }

    public synchronized void startRace(int trackIdx) {
        selectedTrackIdx = trackIdx;
        gamepad.resetHeld();
        setupGrid(trackIdx);
        state = STATE_COUNTDOWN;
        countdownSec = 3.3f;
        lastBeepInt = 4;
    }

    public synchronized void setupGrid(int trackIdx) {
        Track3D tr = tracks[trackIdx];
        activeItems.clear();
        for (Track3D.ItemBoxSpawn box : tr.itemBoxes) box.respawnTimer = 0f;

        showroomX = tr.cx[8];
        showroomY = tr.cy[8] + 0.55f;
        showroomZ = tr.cz[8];

        assignUniqueRoster();

        activeRacersRemaining = (selectedMode == MODE_TIME_TRIAL) ? 1 : KART_COUNT;
        knockoutTimer = KNOCKOUT_INTERVAL_SEC;
        lastKnockoutWarnSec = -1;

        for (int i = 0; i < KART_COUNT; i++) {
            Kart k = karts[i];
            CarModels.RacerSpec spec = CarModels.SPECS[k.modelIdx];
            k.name = k.isPlayer ? ("VOCÊ (" + spec.driverName.split(" ")[0] + ")") : spec.driverName;
            k.driverName = spec.driverName;

            int gridOrder = (i == 0) ? (selectedMode == MODE_TIME_TRIAL ? 0 : 3)
                    : (i <= 3 ? i - 1 : i);
            int backSamples = (Track3D.N - 3 - gridOrder * 3) % Track3D.N;
            float lane = (selectedMode == MODE_TIME_TRIAL) ? 0f : (((gridOrder % 2) == 0) ? -3.8f : 3.8f);

            k.x = tr.cx[backSamples] + tr.rx[backSamples] * lane;
            k.y = tr.cy[backSamples];
            k.z = tr.cz[backSamples] + tr.rz[backSamples] * lane;
            k.yaw = (float) Math.atan2(tr.fz[backSamples], tr.fx[backSamples]);
            k.angVel = 0f;
            k.pitch = 0f;
            k.speed = 0f;
            k.steerInput = 0f;
            k.hopOffset = 0f; k.hopVel = 0f;
            k.drifting = false; k.prevDriftBtn = false;
            k.driftTimer = 0f; k.driftStage = 0; k.driftVisualSlip = 0f;
            k.boostTimer = 0f; k.goldenTimer = 0f; k.starTimer = 0f; k.shieldTimer = 0f;
            k.spinoutTimer = 0f; k.spinoutAngle = 0f; k.invulnTimer = 0f;
            k.shrunkTimer = 0f; k.fallingTimer = 0f;
            k.rouletteTimer = 0f;
            k.knockouts = 0;

            if (selectedMode == MODE_TIME_TRIAL) {
                k.eliminated = !k.isPlayer;
                k.heldItem = k.isPlayer ? ITEM_MUSHROOM : ITEM_NONE;
                k.timeTrialMushrooms = k.isPlayer ? 3 : 0;
            } else {
                k.eliminated = false;
                k.heldItem = ITEM_NONE;
                k.timeTrialMushrooms = 0;
            }

            k.sampleIdx = backSamples;
            k.lap = 1;
            k.passedHalfway = false;
            k.passedQuarter3 = false;
            k.totalProgress = -gridOrder * 3f;
            k.place = gridOrder + 1;
            k.finished = false;
            k.finishTimeMs = 0;
            k.aiLaneOffset = ((i % 2 == 0) ? 1f : -1f) * (1.8f + i * 0.72f);
            k.aiBaseSkill = 0.91f + (i * 0.020f);
        }

        raceTimeMs = 0;
        alertTimer = 0f;
        lightningFlashAlpha = 0f;
        lightningCooldown = 0f;
        blueOrbCooldown = 0f;
        smoothCamYaw = karts[0].yaw;
        snapCameraImmediate();
    }

    private void assignUniqueRoster() {
        karts[0].modelIdx = playerCarChoice;
        int nextModel = 0;
        for (int i = 1; i < KART_COUNT; i++) {
            if (nextModel == playerCarChoice) nextModel++;
            karts[i].modelIdx = nextModel % CarModels.COUNT;
            nextModel++;
        }
    }

    public synchronized void firePlayerItem() {
        if (state != STATE_RACING) return;
        Kart p = karts[0];
        if (p.eliminated || p.spinoutTimer > 0f || p.fallingTimer > 0f || p.rouletteTimer > 0f) return;

        if (p.goldenTimer > 0f) {
            p.boostTimer = 0.95f;
            p.boostPower = 26f;
            sound.playSfx(KartSoundSynth.SFX_BOOST);
            gamepad.rumble(75, 200);
            return;
        }
        if (p.heldItem != ITEM_NONE) useItem(p);
    }

    public synchronized void cycleCamera() {
        camDistMode = (camDistMode + 1) % 3;
        showAlert(camDistMode == 0 ? "CÂMERA PRÓXIMA" : (camDistMode == 1 ? "CÂMERA PADRÃO" : "CÂMERA PANORÂMICA"),
                0xFF00E5FF, 1.1f);
    }

    public synchronized void update(float dt) {
        gamepad.stepSmoothing(dt);
        if (alertTimer > 0f) alertTimer -= dt;
        if (lightningFlashAlpha > 0f) lightningFlashAlpha = Math.max(0f, lightningFlashAlpha - dt * 1.8f);
        if (lightningCooldown > 0f) lightningCooldown = Math.max(0f, lightningCooldown - dt);
        if (blueOrbCooldown > 0f) blueOrbCooldown = Math.max(0f, blueOrbCooldown - dt);

        Track3D tr = tracks[selectedTrackIdx];
        for (int i = 0; i < tr.itemBoxes.size(); i++) {
            Track3D.ItemBoxSpawn b = tr.itemBoxes.get(i);
            if (b.respawnTimer > 0f) b.respawnTimer = Math.max(0f, b.respawnTimer - dt);
        }

        if (state == STATE_MENU) {
            assignUniqueRoster();
            updateShowroomCamera(tr);
            sound.updateState(false, playerCarChoice, 0f, 0f, 0, false, false);
            return;
        }

        if (state == STATE_PAUSED) {
            sound.updateState(false, playerCarChoice, 0f, 0f, 0, false, false);
            return;
        }

        if (state == STATE_COUNTDOWN) {
            countdownSec -= dt;
            int sec = (int) Math.ceil(countdownSec);
            if (sec != lastBeepInt && sec >= 1 && sec <= 3) {
                lastBeepInt = sec;
                sound.playSfx(KartSoundSynth.SFX_COUNTDOWN);
                gamepad.rumble(45, 95);
            }
            updateChaseCamera(karts[0], dt);
            sound.updateState(true, karts[0].modelIdx, 0.08f, gamepad.throttle, 0, false, false);

            if (countdownSec <= 0f) {
                state = STATE_RACING;
                sound.playSfx(KartSoundSynth.SFX_GO);
                if (gamepad.throttle > 0.55f) {
                    karts[0].boostTimer = 1.15f;
                    karts[0].boostPower = 22f;
                    karts[0].speed = 50f;
                    showAlert("LARGADA TURBO!! 🚀", 0xFF00FFA3, 1.5f);
                    gamepad.rumble(100, 210);
                } else {
                    showAlert("VAI!!", 0xFFFFEA00, 1.1f);
                }
            }
            return;
        }

        if (state == STATE_RACING) {
            raceTimeMs += Math.round(dt * 1000f);
            if (selectedMode == MODE_KNOCKOUT) updateKnockoutTimer(dt);
        }

        for (int i = 0; i < KART_COUNT; i++) {
            Kart k = karts[i];
            if (k.eliminated) continue;
            if (k.isPlayer && state == STATE_RACING && !k.finished) {
                updatePlayerControls(k, tr, dt);
            } else {
                updateKartAI(k, tr, dt);
            }
            stepKartMotion(k, tr, dt);
        }

        resolveKartBumperCollisions();
        updateWorldItems(tr, dt);
        updateRankings();
        updateChaseCamera(karts[0], dt);

        Kart p = karts[0];
        if (state == STATE_RACING && !p.eliminated) {
            sound.updateState(true, p.modelIdx, p.speed / 65f, gamepad.throttle,
                    p.drifting ? p.driftStage : 0, p.starTimer > 0f,
                    p.boostTimer > 0f || p.goldenTimer > 0f);
            updatePlayerLightbar(p);
        } else {
            sound.updateState(false, p.modelIdx, 0f, 0f, 0, false, false);
        }
    }

    private void updateKnockoutTimer(float dt) {
        if (activeRacersRemaining <= 1) return;
        knockoutTimer -= dt;
        int secLeft = (int) Math.ceil(knockoutTimer);
        if (secLeft <= 5 && secLeft >= 1 && secLeft != lastKnockoutWarnSec) {
            lastKnockoutWarnSec = secLeft;
            sound.playSfx(KartSoundSynth.SFX_KNOCKOUT_WARN);
            if (karts[0].place == activeRacersRemaining) gamepad.rumble(60, 180);
        }

        if (knockoutTimer <= 0f) {
            updateRankings();
            Kart victim = null;
            for (int r = KART_COUNT - 1; r >= 0; r--) {
                if (!standings[r].eliminated) { victim = standings[r]; break; }
            }
            if (victim != null) {
                spawnExplosionAt(victim.x, victim.y + 1.0f, victim.z, -1, 6.5f);
                victim.eliminated = true;
                victim.finishTimeMs = raceTimeMs;
                activeRacersRemaining--;
                sound.playSfx(KartSoundSynth.SFX_EXPLOSION);

                if (victim.isPlayer) {
                    showAlert("💀 ELIMINADO EM " + (activeRacersRemaining + 1) + "º LUGAR!", 0xFFFF2E55, 2.5f);
                    state = STATE_FINISHED;
                    finishMenuIdx = 0;
                    gamepad.rumble(250, 255);
                    return;
                } else if (activeRacersRemaining == 1) {
                    karts[0].finished = true;
                    karts[0].finishTimeMs = raceTimeMs;
                    karts[0].place = 1;
                    onPlayerFinishedRace(karts[0]);
                    return;
                } else {
                    showAlert("💥 " + victim.name + " ELIMINADO! RESTAM " + activeRacersRemaining, 0xFFFF9100, 2.0f);
                }
            }
            knockoutTimer = KNOCKOUT_INTERVAL_SEC;
            lastKnockoutWarnSec = -1;
        }
    }

    /**
     * SILKY-SMOOTH RECALIBRATED STEERING & DRIFT PHYSICS:
     * - ~50% gentler turn rate than before
     * - Angular velocity inertia (no abrupt frame-1 jerks)
     * - Speed-sensitive attenuation + subtle straight-line stability assist!
     */
    private void updatePlayerControls(Kart k, Track3D tr, float dt) {
        if (k.fallingTimer > 0f || k.spinoutTimer > 0f) {
            k.drifting = false; k.driftStage = 0; k.angVel = 0f;
            k.prevDriftBtn = gamepad.driftHeld;
            return;
        }

        CarModels.RacerSpec spec = CarModels.SPECS[k.modelIdx];
        float modeSpeedFactor = (selectedMode == MODE_MAYHEM) ? 1.15f : 1.0f;
        float sens = gamepad.getSensitivityMultiplier();

        float steer = gamepad.steer;
        float thr = gamepad.throttle;
        boolean driftBtn = gamepad.driftHeld;
        k.steerInput = steer;

        if (driftBtn && !k.prevDriftBtn && k.hopOffset <= 0.02f) {
            k.hopVel = 8.6f;
            sound.playSfx(KartSoundSynth.SFX_HOP);
            gamepad.rumble(30, 75);
            if (Math.abs(steer) > 0.22f && k.speed > 26f) {
                k.drifting = true;
                k.driftDir = Math.signum(steer);
                k.driftTimer = 0f;
                k.driftStage = 0;
            }
        } else if (driftBtn && !k.drifting && k.hopOffset > 0.05f && Math.abs(steer) > 0.24f && k.speed > 26f) {
            k.drifting = true;
            k.driftDir = Math.signum(steer);
            k.driftTimer = 0f;
            k.driftStage = 0;
        }

        if (!driftBtn && k.drifting) {
            if (k.driftStage >= 1) {
                float turboMul = 0.85f + spec.statTurbo * 0.03f;
                float dur = (k.driftStage == 1 ? 0.85f : (k.driftStage == 2 ? 1.50f : 2.30f)) * turboMul;
                float pwr = k.driftStage == 1 ? 17f : (k.driftStage == 2 ? 23f : 28f);
                k.boostTimer = Math.max(k.boostTimer, dur);
                k.boostPower = Math.max(k.boostPower, pwr);
                sound.playSfx(KartSoundSynth.SFX_BOOST);
                gamepad.rumble(80, 200);
                String lbl = k.driftStage == 3 ? "ULTRA MINI-TURBO!!"
                        : (k.driftStage == 2 ? "SUPER MINI-TURBO!" : "MINI-TURBO!");
                int col = k.driftStage == 3 ? 0xFFFF2EC4 : (k.driftStage == 2 ? 0xFFFF9100 : 0xFF00E5FF);
                showAlert(lbl, col, 1.15f);
            }
            k.drifting = false; k.driftStage = 0; k.driftTimer = 0f;
        }
        k.prevDriftBtn = driftBtn;

        float maxSpd = 63f * spec.topSpeedMul * modeSpeedFactor;
        if (k.shrunkTimer > 0f) maxSpd *= 0.75f;
        if (k.starTimer > 0f) maxSpd = 76f * modeSpeedFactor;
        if (k.boostTimer > 0f) maxSpd = Math.max(maxSpd, (63f + k.boostPower) * modeSpeedFactor);

        if (thr > 0.02f || k.boostTimer > 0f) {
            float effThr = k.boostTimer > 0f ? 1f : thr;
            float accel = (k.boostTimer > 0f ? 66f : 37f * spec.accelMul) * effThr * modeSpeedFactor;
            if (k.speed < maxSpd) k.speed = Math.min(maxSpd, k.speed + accel * dt);
            else k.speed -= 22f * dt;
        } else if (gamepad.brakeHeld) {
            k.speed = Math.max(-18f, k.speed - 45f * dt);
        } else {
            k.speed *= (1f - 1.35f * dt);
            if (Math.abs(k.speed) < 0.4f) k.speed = 0f;
        }

        // Feed-forward grip: yaw rate needed to follow the road curve right now.
        float curveYawRate = trackCurvatureYawRate(k, tr);

        // Responsive steering with speed-based authority and curve assist.
        float targetAngVel;
        if (k.drifting) {
            if (k.speed < 18f) {
                k.drifting = false; k.driftStage = 0;
                targetAngVel = 0f;
            } else {
                float intoTurn = steer * k.driftDir; // -1 (wide counter-steer) .. +1 (tight)
                float driftRate = 2.05f + Math.max(0f, intoTurn) * 0.50f;
                if (intoTurn < 0f) driftRate = 1.30f;
                targetAngVel = k.driftDir * driftRate * spec.turnMul * sens;
                if (curveYawRate * k.driftDir > 0f) targetAngVel += curveYawRate * 0.45f;

                float chargeRate = (1.0f + Math.max(0f, intoTurn * 0.40f)) * (0.85f + spec.statTurbo * 0.03f);
                k.driftTimer += dt * chargeRate;
                int prevStage = k.driftStage;
                if (k.driftTimer >= 2.85f) k.driftStage = 3;
                else if (k.driftTimer >= 1.75f) k.driftStage = 2;
                else if (k.driftTimer >= 0.75f) k.driftStage = 1;
                if (k.driftStage > prevStage) gamepad.rumble(30, 110);
            }
        } else {
            float spdFactor = Math.min(1f, Math.abs(k.speed) / 12f) * (k.speed >= 0f ? 1f : -1f);
            float highSpdDamp = 1.0f - 0.12f * Math.min(1f, Math.abs(k.speed) / 70f);
            targetAngVel = steer * 2.35f * sens * spec.turnMul * spdFactor * highSpdDamp;

            if (curveYawRate * steer > 0f) {
                targetAngVel += curveYawRate * (0.25f + 0.35f * Math.abs(steer));
            } else if (Math.abs(steer) < 0.08f && k.speed > 20f) {
                float roadYaw = (float) Math.atan2(tr.fz[k.sampleIdx], tr.fx[k.sampleIdx]);
                float offAngle = wrapAngle(roadYaw - k.yaw);
                if (Math.abs(offAngle) < 0.6f) targetAngVel += offAngle * 1.2f;
            }
        }

        targetAngVel = Math.max(-2.95f, Math.min(2.95f, targetAngVel));
        k.angVel += (targetAngVel - k.angVel) * Math.min(1f, dt * 11f);
        k.yaw = wrapAngle(k.yaw + k.angVel * dt);
    }

    private static float trackCurvatureYawRate(Kart k, Track3D tr) {
        int next = (k.sampleIdx + 1) % Track3D.N;
        float segLen = (float) Math.hypot(tr.cx[next] - tr.cx[k.sampleIdx], tr.cz[next] - tr.cz[k.sampleIdx]);
        if (segLen < 0.01f) return 0f;
        float curv = Math.max(-0.95f, Math.min(0.95f, tr.curvature[k.sampleIdx]));
        return (float) (Math.asin(curv) / (8f * segLen) * k.speed);
    }

    private void updateKartAI(Kart k, Track3D tr, float dt) {
        if (k.fallingTimer > 0f || k.spinoutTimer > 0f) return;

        CarModels.RacerSpec spec = CarModels.SPECS[k.modelIdx];
        float modeSpeedFactor = (selectedMode == MODE_MAYHEM) ? 1.15f : 1.0f;

        int lookIdx = (k.sampleIdx + 7) % Track3D.N;
        float lane = tr.hasWall[lookIdx] ? k.aiLaneOffset : (k.aiLaneOffset * 0.40f);
        float tx = tr.cx[lookIdx] + tr.rx[lookIdx] * lane;
        float tz = tr.cz[lookIdx] + tr.rz[lookIdx] * lane;
        float desiredYaw = (float) Math.atan2(tz - k.z, tx - k.x);
        float diff = wrapAngle(desiredYaw - k.yaw);

        k.steerInput = Math.max(-1f, Math.min(1f, diff * 2.6f));
        float aiTurnRate = 2.7f * (0.82f + 0.18f * Math.min(1f, k.speed / 60f));
        k.yaw = wrapAngle(k.yaw + k.steerInput * aiTurnRate * dt);
        k.drifting = Math.abs(diff) > 0.30f && k.speed > 38f;
        k.driftDir = Math.signum(diff);
        k.driftStage = k.drifting ? 1 : 0;

        float rubberBand = 1.0f;
        if (!k.isPlayer) {
            float gap = karts[0].totalProgress - k.totalProgress;
            if (gap > 18f) rubberBand = 1.04f;
            else if (gap < -24f) rubberBand = 0.90f;
        }

        float targetSpd = 58f * spec.topSpeedMul * k.aiBaseSkill * rubberBand * modeSpeedFactor;
        if (Math.abs(diff) > 0.35f) targetSpd *= Math.max(0.62f, 1f - (Math.abs(diff) - 0.35f) * 0.75f);
        if (k.shrunkTimer > 0f) targetSpd *= 0.74f;
        if (k.starTimer > 0f) targetSpd = 74f * modeSpeedFactor;
        if (k.boostTimer > 0f) targetSpd = (62f + k.boostPower) * modeSpeedFactor;

        k.speed += (targetSpd - k.speed) * Math.min(1f, dt * 3.2f);

        if (k.goldenTimer > 0f && k.boostTimer <= 0.1f) {
            k.boostTimer = 0.8f; k.boostPower = 24f;
        } else if (k.heldItem != ITEM_NONE && k.rouletteTimer <= 0f) {
            k.aiItemUseDelay -= dt;
            if (k.aiItemUseDelay <= 0f) useItem(k);
        }
    }

    private void stepKartMotion(Kart k, Track3D tr, float dt) {
        if (k.boostTimer > 0f) k.boostTimer = Math.max(0f, k.boostTimer - dt);
        if (k.goldenTimer > 0f) k.goldenTimer = Math.max(0f, k.goldenTimer - dt);
        if (k.starTimer > 0f) k.starTimer = Math.max(0f, k.starTimer - dt);
        if (k.shieldTimer > 0f) k.shieldTimer = Math.max(0f, k.shieldTimer - dt);
        if (k.invulnTimer > 0f) k.invulnTimer = Math.max(0f, k.invulnTimer - dt);
        if (k.shrunkTimer > 0f) k.shrunkTimer = Math.max(0f, k.shrunkTimer - dt);

        if (k.rouletteTimer > 0f) {
            int pTick = (int) (k.rouletteTimer * 13f);
            k.rouletteTimer -= dt;
            int nTick = (int) (k.rouletteTimer * 13f);
            if (pTick != nTick) {
                k.rouletteDisplayItem = 1 + (nextRand() % 10);
                if (k.isPlayer && k.rouletteTimer > 0f) sound.playSfx(KartSoundSynth.SFX_ITEM_ROULETTE);
            }
            if (k.rouletteTimer <= 0f) {
                k.rouletteDisplayItem = k.heldItem;
                if (k.isPlayer) sound.playSfx(KartSoundSynth.SFX_ITEM_GOT);
            }
        }

        if (k.spinoutTimer > 0f) {
            k.spinoutTimer -= dt;
            k.spinoutAngle += 14.5f * dt;
            k.speed *= (1f - 3.2f * dt);
            if (k.spinoutTimer <= 0f) k.spinoutAngle = 0f;
        }

        if (k.fallingTimer > 0f) {
            k.fallingTimer -= dt;
            k.fallVelY -= 48f * dt;
            k.y += k.fallVelY * dt;
            k.speed *= 0.92f;
            if (k.fallingTimer <= 0f) {
                k.x = tr.cx[k.sampleIdx];
                k.y = tr.cy[k.sampleIdx] + 3.5f;
                k.z = tr.cz[k.sampleIdx];
                k.yaw = (float) Math.atan2(tr.fz[k.sampleIdx], tr.fx[k.sampleIdx]);
                k.angVel = 0f;
                k.speed = 24f;
                k.hopOffset = 2.0f; k.hopVel = 0f;
            }
            return;
        }

        if (k.hopOffset > 0f || k.hopVel > 0f) {
            k.hopOffset += k.hopVel * dt;
            k.hopVel -= 38f * dt;
            if (k.hopOffset <= 0f) { k.hopOffset = 0f; k.hopVel = 0f; }
        }

        float targetSlip = k.drifting ? (k.driftDir * 0.30f) : 0f;
        k.driftVisualSlip += (targetSlip - k.driftVisualSlip) * Math.min(1f, dt * 8.5f);

        k.x += (float) Math.cos(k.yaw) * k.speed * dt;
        k.z += (float) Math.sin(k.yaw) * k.speed * dt;
        k.wheelSpinDeg = (k.wheelSpinDeg + k.speed * 18f * dt) % 360f;

        int prevSample = k.sampleIdx;
        tr.queryClosest(k.x, k.z, k.sampleIdx, hitTmp);
        k.sampleIdx = hitTmp.index;
        k.y += (hitTmp.roadY - k.y) * Math.min(1f, dt * 18f);
        k.pitch += (hitTmp.slopePitch - k.pitch) * Math.min(1f, dt * 10f);

        if (tr.isBoostPad[k.sampleIdx] && Math.abs(hitTmp.lateral) < tr.halfWidth - 1.0f) {
            if (k.boostTimer < 0.35f) {
                k.boostTimer = 1.05f;
                k.boostPower = 24f;
                if (k.isPlayer && state == STATE_RACING) {
                    sound.playSfx(KartSoundSynth.SFX_BOOST);
                    gamepad.rumble(60, 180);
                }
            }
        }

        float edgeLimit = tr.halfWidth - 1.15f;
        if (tr.hasWall[k.sampleIdx]) {
            if (Math.abs(hitTmp.lateral) > edgeLimit) {
                float sign = Math.signum(hitTmp.lateral);
                float over = Math.abs(hitTmp.lateral) - edgeLimit;
                k.x -= tr.rx[k.sampleIdx] * sign * over;
                k.z -= tr.rz[k.sampleIdx] * sign * over;
                k.speed *= Math.max(0f, 1f - 1.2f * dt);
                k.yaw = wrapAngle(k.yaw + wrapAngle(hitTmp.yaw - k.yaw) * Math.min(1f, dt * 7f));
                k.angVel *= 0.6f;
                if (k.isPlayer) gamepad.rumble(30, 110);
            }
        } else if (Math.abs(hitTmp.lateral) > tr.halfWidth + 2.0f) {
            k.fallingTimer = 1.25f;
            k.fallVelY = -6f;
            if (k.isPlayer) {
                sound.playSfx(KartSoundSynth.SFX_SPINOUT);
                showAlert("CAIU NO ESPAÇO! RESGATANDO...", 0xFFFF5252, 1.4f);
                gamepad.rumble(140, 240);
            }
            return;
        }

        if (selectedMode != MODE_TIME_TRIAL && k.heldItem == ITEM_NONE && k.goldenTimer <= 0f
                && k.rouletteTimer <= 0f && state == STATE_RACING) {
            float respawnSec = (selectedMode == MODE_MAYHEM) ? 1.2f : 6.0f;
            for (int i = 0; i < tr.itemBoxes.size(); i++) {
                Track3D.ItemBoxSpawn box = tr.itemBoxes.get(i);
                if (box.respawnTimer > 0f) continue;
                float dx = k.x - box.x, dz = k.z - box.z;
                if (dx * dx + dz * dz < 7.5f) {
                    box.respawnTimer = respawnSec;
                    k.heldItem = rollPowerForPlace(k.place);
                    k.rouletteTimer = (selectedMode == MODE_MAYHEM) ? 0.65f : 1.05f;
                    k.aiItemUseDelay = (selectedMode == MODE_MAYHEM) ? 1.4f : (3.0f + (nextRand() % 25) * 0.12f);
                    if (k.isPlayer) {
                        sound.playSfx(KartSoundSynth.SFX_ITEM_ROULETTE);
                        gamepad.rumble(40, 110);
                    }
                    break;
                }
            }
        }

        if (state == STATE_RACING || state == STATE_FINISHED) {
            if (k.sampleIdx > Track3D.N * 0.42f && k.sampleIdx < Track3D.N * 0.62f) k.passedHalfway = true;
            if (k.passedHalfway && k.sampleIdx > Track3D.N * 0.72f) k.passedQuarter3 = true;

            if (k.passedHalfway && k.passedQuarter3 && prevSample > Track3D.N - 35 && k.sampleIdx < 35) {
                k.passedHalfway = false;
                k.passedQuarter3 = false;
                if (!k.finished) {
                    if (selectedMode != MODE_KNOCKOUT && k.lap >= TOTAL_LAPS) {
                        k.finished = true;
                        k.finishTimeMs = raceTimeMs;
                        if (k.isPlayer) onPlayerFinishedRace(k);
                    } else {
                        k.lap++;
                        if (k.isPlayer) {
                            if (selectedMode != MODE_KNOCKOUT && k.lap == TOTAL_LAPS) {
                                sound.playSfx(KartSoundSynth.SFX_FINAL_LAP);
                                showAlert("VOLTA FINAL!! (3/3)", 0xFFFF2EC4, 2.2f);
                            } else {
                                sound.playSfx(KartSoundSynth.SFX_ITEM_GOT);
                                showAlert("VOLTA " + k.lap + (selectedMode == MODE_KNOCKOUT ? "" : "/" + TOTAL_LAPS),
                                        0xFF00E5FF, 1.5f);
                            }
                        }
                    }
                }
            }
            k.totalProgress = (k.lap - 1) * Track3D.N + k.sampleIdx;
            if (k.finished) {
                k.totalProgress = 50 * Track3D.N + (1_000_000 - k.finishTimeMs * 0.1f);
            }
        }
    }

    private void onPlayerFinishedRace(Kart player) {
        updateRankings();
        state = STATE_FINISHED;
        finishMenuIdx = 0;
        sound.playSfx(KartSoundSynth.SFX_VICTORY);
        gamepad.rumble(220, 255);

        int prevBest = getBestRaceTimeMs(selectedTrackIdx, selectedMode);
        SharedPreferences.Editor ed = prefs.edit();
        if (player.finishTimeMs > 0 && (prevBest == 0 || player.finishTimeMs < prevBest)) {
            ed.putInt("best_time_" + selectedTrackIdx + "_m" + selectedMode, player.finishTimeMs);
        }
        int prevRank = getBestRank(selectedTrackIdx);
        if (prevRank == 0 || player.place < prevRank) {
            ed.putInt("best_rank_" + selectedTrackIdx, player.place);
        }
        ed.apply();
    }

    private int rollPowerForPlace(int place) {
        int r = nextRand() % 100;
        if (selectedMode == MODE_MAYHEM) {
            if (r < 16) return ITEM_BOMB;
            if (r < 36) return ITEM_RED_SHELL;
            if (r < 50) return ITEM_BLUE_ORB;
            if (r < 68) return ITEM_SHIELD_EMP;
            if (r < 88) return ITEM_STAR;
            return ITEM_LIGHTNING;
        }
        if (place == 1) {
            if (r < 38) return ITEM_BANANA;
            if (r < 68) return ITEM_GREEN_SHELL;
            if (r < 84) return ITEM_SHIELD_EMP;
            if (r < 96) return ITEM_BOMB;
            return ITEM_MUSHROOM;
        } else if (place <= 3) {
            if (r < 26) return ITEM_MUSHROOM;
            if (r < 46) return ITEM_RED_SHELL;
            if (r < 56) return ITEM_BOMB;
            if (r < 76) return ITEM_SHIELD_EMP;
            if (r < 88) return ITEM_GOLDEN_MUSHROOM;
            if (r < 92) return ITEM_BLUE_ORB;
            return ITEM_GREEN_SHELL;
        } else {
            if (r < 16) return ITEM_GOLDEN_MUSHROOM;
            if (r < 40) return ITEM_STAR;
            if (r < 56) return ITEM_BLUE_ORB;
            if (r < 76) return ITEM_RED_SHELL;
            if (r < 86) return ITEM_GREEN_SHELL;
            if (r < 94) return ITEM_BOMB;
            return ITEM_LIGHTNING;
        }
    }

    private void useItem(Kart user) {
        int item = user.heldItem;
        if (selectedMode == MODE_TIME_TRIAL && user.isPlayer && user.timeTrialMushrooms > 1) {
            user.timeTrialMushrooms--;
            user.heldItem = ITEM_MUSHROOM;
        } else {
            user.heldItem = ITEM_NONE;
            if (user.isPlayer) user.timeTrialMushrooms = 0;
        }

        // Global cooldowns keep lightning/blue orb spam under control.
        if (item == ITEM_LIGHTNING && lightningCooldown > 0f) item = ITEM_RED_SHELL;
        if (item == ITEM_BLUE_ORB && blueOrbCooldown > 0f) item = ITEM_RED_SHELL;

        switch (item) {
            case ITEM_MUSHROOM:
                user.boostTimer = 1.65f;
                user.boostPower = 26f;
                if (user.isPlayer) { sound.playSfx(KartSoundSynth.SFX_BOOST); gamepad.rumble(90, 210); }
                break;

            case ITEM_GOLDEN_MUSHROOM:
                user.goldenTimer = 5.2f;
                user.boostTimer = 1.0f;
                user.boostPower = 28f;
                if (user.isPlayer) {
                    sound.playSfx(KartSoundSynth.SFX_BOOST);
                    showAlert("👑 COGUMELO DOURADO! APERTE L1/□ SEM PARAR!", 0xFFFFD600, 2.2f);
                    gamepad.rumble(110, 220);
                }
                break;

            case ITEM_STAR:
                user.starTimer = 7.2f;
                user.shrunkTimer = 0f;
                if (user.isPlayer) {
                    showAlert("⭐ SUPER ESTRELA INVENCÍVEL! ⭐", 0xFFFFEA00, 2.0f);
                    gamepad.rumble(120, 230);
                }
                break;

            case ITEM_SHIELD_EMP:
                user.shieldTimer = 6.5f;
                if (user.isPlayer) {
                    sound.playSfx(KartSoundSynth.SFX_SHIELD_EMP);
                    showAlert("🛡️ ESCUDO MAGNÉTICO + PULSO EMP!", 0xFF00F5FF, 1.8f);
                    gamepad.rumble(80, 190);
                }
                for (Kart other : karts) {
                    if (other.id != user.id && !other.eliminated && distSq(user.x, user.z, other.x, other.z) < 14f * 14f) {
                        hitKartWithOffense(user, other, "ATINGIDO POR PULSO EMP! ⚡");
                    }
                }
                break;

            case ITEM_BANANA: {
                WorldItem b = new WorldItem();
                b.type = ITEM_BANANA;
                b.ownerId = user.id;
                b.x = user.x - (float) Math.cos(user.yaw) * 3.5f;
                b.y = user.y;
                b.z = user.z - (float) Math.sin(user.yaw) * 3.5f;
                b.lifeTimer = 28f;
                activeItems.add(b);
                if (user.isPlayer) sound.playSfx(KartSoundSynth.SFX_HOP);
                break;
            }

            case ITEM_BOMB: {
                WorldItem bm = new WorldItem();
                bm.type = ITEM_BOMB;
                bm.ownerId = user.id;
                bm.x = user.x + (float) Math.cos(user.yaw) * 3.8f;
                bm.y = user.y + 1.2f;
                bm.z = user.z + (float) Math.sin(user.yaw) * 3.8f;
                bm.vx = (float) Math.cos(user.yaw) * (user.speed + 48f);
                bm.vy = 13.5f;
                bm.vz = (float) Math.sin(user.yaw) * (user.speed + 48f);
                bm.sampleIdx = user.sampleIdx;
                bm.lifeTimer = 1.35f;
                activeItems.add(bm);
                if (user.isPlayer) sound.playSfx(KartSoundSynth.SFX_SHELL_SHOOT);
                break;
            }

            case ITEM_GREEN_SHELL:
            case ITEM_RED_SHELL:
            case ITEM_BLUE_ORB: {
                WorldItem s = new WorldItem();
                s.type = item;
                s.ownerId = user.id;
                s.x = user.x + (float) Math.cos(user.yaw) * 3.8f;
                s.y = user.y + 0.25f;
                s.z = user.z + (float) Math.sin(user.yaw) * 3.8f;
                float aimSpread = user.isPlayer ? 0f : ((nextRand() % 100) - 50) * 0.0022f;
                float launchYaw = user.yaw + aimSpread;
                float spd = (item == ITEM_BLUE_ORB) ? 106f : 94f;
                s.vx = (float) Math.cos(launchYaw) * spd;
                s.vz = (float) Math.sin(launchYaw) * spd;
                s.sampleIdx = user.sampleIdx;
                s.lifeTimer = 9.5f;
                activeItems.add(s);
                if (item == ITEM_BLUE_ORB) blueOrbCooldown = 10f;
                if (user.isPlayer) sound.playSfx(KartSoundSynth.SFX_SHELL_SHOOT);
                if (item == ITEM_BLUE_ORB) showAlert("🔵 ORBE AZUL CAÇANDO O 1º COLOCADO!!", 0xFF00B0FF, 1.9f);
                break;
            }

            case ITEM_LIGHTNING: {
                lightningCooldown = 14f;
                lightningFlashAlpha = 0.92f;
                sound.playSfx(KartSoundSynth.SFX_LIGHTNING);
                for (Kart other : karts) {
                    if (other.id != user.id && !other.eliminated) {
                        if (other.shieldTimer > 0f) other.shieldTimer = 0f;
                        else if (other.starTimer <= 0f) {
                            other.shrunkTimer = other.isPlayer ? 3.0f : 5.5f;
                            other.spinoutTimer = other.isPlayer ? 0.5f : 0.75f;
                            if (!other.isPlayer) other.heldItem = ITEM_NONE;
                            user.knockouts++;
                        }
                    }
                }
                showAlert(user.isPlayer ? "⚡ RAIO TROVÃO NOS RIVAIS!" : "⚡ ATINGIDO PELO RAIO!", 0xFFFFEA00, 2.0f);
                if (!user.isPlayer) gamepad.rumble(160, 255);
                break;
            }
        }
    }

    private void spawnExplosionAt(float x, float y, float z, int ownerId, float maxRad) {
        WorldItem ex = new WorldItem();
        ex.type = ITEM_BOMB;
        ex.ownerId = ownerId;
        ex.x = x; ex.y = y; ex.z = z;
        ex.explodingTimer = 0.55f;
        ex.explosionRadius = 1.5f;
        ex.lifeTimer = 0.55f;
        activeItems.add(ex);

        sound.playSfx(KartSoundSynth.SFX_EXPLOSION);
        for (Kart k : karts) {
            if (k.eliminated || k.fallingTimer > 0f) continue;
            if (distSq(x, z, k.x, k.z) < (maxRad + 2.5f) * (maxRad + 2.5f)) {
                Kart attacker = (ownerId >= 0 && ownerId < KART_COUNT) ? karts[ownerId] : null;
                hitKartWithOffense(attacker, k, "ATINGIDO PELA EXPLOSÃO! 💣");
                k.hopVel = 12f;
            }
        }
    }

    private void updateWorldItems(Track3D tr, float dt) {
        for (int i = activeItems.size() - 1; i >= 0; i--) {
            WorldItem wi = activeItems.get(i);
            wi.lifeTimer -= dt;

            if (wi.explodingTimer > 0f) {
                wi.explodingTimer -= dt;
                wi.explosionRadius += 14f * dt;
                if (wi.explodingTimer <= 0f) activeItems.remove(i);
                continue;
            }

            if (!wi.active || wi.lifeTimer <= 0f) {
                if (wi.type == ITEM_BOMB && wi.active) {
                    wi.active = false;
                    spawnExplosionAt(wi.x, wi.y, wi.z, wi.ownerId, 7.5f);
                }
                activeItems.remove(i);
                continue;
            }

            if (wi.type == ITEM_BOMB) {
                wi.x += wi.vx * dt; wi.z += wi.vz * dt;
                wi.vy -= 32f * dt; wi.y += wi.vy * dt;
                tr.queryClosest(wi.x, wi.z, wi.sampleIdx, hitTmp);
                wi.sampleIdx = hitTmp.index;
                if (wi.y <= hitTmp.roadY) {
                    wi.y = hitTmp.roadY;
                    wi.vy = Math.abs(wi.vy) * 0.42f;
                    wi.vx *= 0.65f; wi.vz *= 0.65f;
                }
            } else if (wi.type == ITEM_GREEN_SHELL || wi.type == ITEM_RED_SHELL || wi.type == ITEM_BLUE_ORB) {
                float spd = (wi.type == ITEM_BLUE_ORB) ? 107f : 94f;
                if (wi.type == ITEM_RED_SHELL || wi.type == ITEM_BLUE_ORB) {
                    Kart target = (wi.type == ITEM_BLUE_ORB) ? standings[0] : findNextRivalAhead(wi.ownerId);
                    float tx, tz;
                    float lockRange = (wi.type == ITEM_BLUE_ORB) ? 60f : 34f;
                    if (target != null && !target.eliminated && distSq(wi.x, wi.z, target.x, target.z) < lockRange * lockRange) {
                        tx = target.x; tz = target.z;
                    } else {
                        int ahead = (wi.sampleIdx + 6) % Track3D.N;
                        tx = tr.cx[ahead]; tz = tr.cz[ahead];
                    }
                    float ang = (float) Math.atan2(tz - wi.z, tx - wi.x);
                    wi.vx = (float) Math.cos(ang) * spd;
                    wi.vz = (float) Math.sin(ang) * spd;
                }

                wi.x += wi.vx * dt; wi.z += wi.vz * dt;
                tr.queryClosest(wi.x, wi.z, wi.sampleIdx, hitTmp);
                wi.sampleIdx = hitTmp.index;
                wi.y = hitTmp.roadY + 0.18f;

                if (wi.type == ITEM_GREEN_SHELL && Math.abs(hitTmp.lateral) > tr.halfWidth - 1.0f) {
                    float nx = tr.rx[wi.sampleIdx] * Math.signum(hitTmp.lateral);
                    float nz = tr.rz[wi.sampleIdx] * Math.signum(hitTmp.lateral);
                    float dot = wi.vx * nx + wi.vz * nz;
                    if (dot > 0f) { wi.vx -= 2f * dot * nx; wi.vz -= 2f * dot * nz; }
                }
            }

            for (Kart k : karts) {
                if (k.eliminated || k.fallingTimer > 0f) continue;
                if (wi.ownerId == k.id && wi.lifeTimer > (wi.type == ITEM_BANANA ? 27.3f : 8.9f)) continue;
                if (wi.type == ITEM_BLUE_ORB && k.place != 1) continue;

                if (distSq(wi.x, wi.z, k.x, k.z) < 5.6f) {
                    wi.active = false;
                    if (wi.type == ITEM_BOMB || wi.type == ITEM_BLUE_ORB) {
                        spawnExplosionAt(k.x, k.y + 0.8f, k.z, wi.ownerId, 7.5f);
                    } else {
                        Kart attacker = (wi.ownerId >= 0 && wi.ownerId < KART_COUNT) ? karts[wi.ownerId] : null;
                        hitKartWithOffense(attacker, k,
                                wi.type == ITEM_BANANA ? "ESCORREGOU NA BANANA! 🍌" : "ATINGIDO POR MÍSSIL! 💥");
                    }
                    break;
                }
            }
        }
    }

    private void hitKartWithOffense(Kart attacker, Kart victim, String playerAlert) {
        if (victim.invulnTimer > 0f || victim.spinoutTimer > 0f) return;
        if (victim.shieldTimer > 0f) {
            victim.shieldTimer = 0f;
            if (victim.isPlayer) {
                sound.playSfx(KartSoundSynth.SFX_SHIELD_EMP);
                showAlert("🛡️ ESCUDO BLOQUEOU O ATAQUE!", 0xFF00F5FF, 1.5f);
            }
            return;
        }
        if (victim.starTimer > 0f) return;

        if (attacker != null && attacker.id != victim.id) {
            attacker.knockouts++;
            if (attacker.isPlayer) showAlert("🎯 ACERTOU " + victim.name + "!", 0xFF00FFA3, 1.4f);
        }

        victim.spinoutTimer = victim.isPlayer ? 0.55f : 0.95f;
        victim.invulnTimer = victim.isPlayer ? 2.4f : 0.9f;
        victim.speed *= victim.isPlayer ? 0.50f : 0.35f;
        victim.drifting = false; victim.driftStage = 0;
        if (victim.isPlayer) {
            sound.playSfx(KartSoundSynth.SFX_SPINOUT);
            gamepad.rumble(150, 250);
            if (!playerAlert.isEmpty()) showAlert(playerAlert, 0xFFFF5252, 1.6f);
        }
    }

    private Kart findNextRivalAhead(int ownerId) {
        Kart owner = karts[ownerId];
        int targetPlace = Math.max(1, owner.place - 1);
        for (Kart k : karts) {
            if (!k.eliminated && k.id != ownerId && k.place == targetPlace) return k;
        }
        return null;
    }

    private void resolveKartBumperCollisions() {
        for (int i = 0; i < KART_COUNT; i++) {
            Kart a = karts[i];
            if (a.eliminated || a.fallingTimer > 0f) continue;
            for (int j = i + 1; j < KART_COUNT; j++) {
                Kart b = karts[j];
                if (b.eliminated || b.fallingTimer > 0f) continue;

                float dx = b.x - a.x, dz = b.z - a.z;
                float d2 = dx * dx + dz * dz;
                float minDist = 2.65f;
                if (d2 > 0.0001f && d2 < minDist * minDist) {
                    float d = (float) Math.sqrt(d2);
                    float push = (minDist - d) * 0.5f;
                    float nx = dx / d, nz = dz / d;
                    a.x -= nx * push; a.z -= nz * push;
                    b.x += nx * push; b.z += nz * push;

                    if ((a.starTimer > 0f || a.shieldTimer > 0f) && b.starTimer <= 0f && b.spinoutTimer <= 0f) {
                        hitKartWithOffense(a, b, "");
                    } else if ((b.starTimer > 0f || b.shieldTimer > 0f) && a.starTimer <= 0f && a.spinoutTimer <= 0f) {
                        hitKartWithOffense(b, a, "DERRUBADO POR ESTRELA/ESCUDO!");
                    } else if (a.isPlayer || b.isPlayer) {
                        gamepad.rumble(30, 100);
                    }
                }
            }
        }
    }

    private void updateRankings() {
        System.arraycopy(karts, 0, standings, 0, KART_COUNT);
        Arrays.sort(standings, (a, b) -> {
            if (a.eliminated != b.eliminated) return a.eliminated ? 1 : -1;
            return Float.compare(b.totalProgress, a.totalProgress);
        });
        for (int r = 0; r < KART_COUNT; r++) standings[r].place = r + 1;
    }

    private void snapCameraImmediate() {
        Kart p = karts[0];
        smoothCamYaw = p.yaw;
        camEyeX = p.x - (float) Math.cos(p.yaw) * 11.5f;
        camEyeY = p.y + 5.2f;
        camEyeZ = p.z - (float) Math.sin(p.yaw) * 11.5f;
        camLookX = p.x + (float) Math.cos(p.yaw) * 6f;
        camLookY = p.y + 1.8f;
        camLookZ = p.z + (float) Math.sin(p.yaw) * 6f;
    }

    /**
     * Smoothly damped chase camera yaw so camera doesn't whip side-to-side on small stick inputs!
     */
    private void updateChaseCamera(Kart p, float dt) {
        smoothCamYaw = wrapAngle(smoothCamYaw + wrapAngle(p.yaw - smoothCamYaw) * Math.min(1f, dt * 6.2f));

        float dist = camDistMode == 0 ? 8.8f : (camDistMode == 1 ? 11.6f : 15.6f);
        float height = camDistMode == 0 ? 4.0f : (camDistMode == 1 ? 5.2f : 7.2f);
        if (p.boostTimer > 0f || p.goldenTimer > 0f) dist += 1.5f;

        float tx = p.x - (float) Math.cos(smoothCamYaw) * dist;
        float ty = p.y + height;
        float tz = p.z - (float) Math.sin(smoothCamYaw) * dist;

        float rate = Math.min(1f, dt * 10.0f);
        camEyeX += (tx - camEyeX) * rate;
        camEyeY += (ty - camEyeY) * rate;
        camEyeZ += (tz - camEyeZ) * rate;

        camLookX = p.x + (float) Math.cos(smoothCamYaw) * 7.5f;
        camLookY = p.y + 1.7f;
        camLookZ = p.z + (float) Math.sin(smoothCamYaw) * 7.5f;
    }

    private void updateShowroomCamera(Track3D tr) {
        camEyeX = showroomX - tr.fx[8] * 6.8f + tr.rx[8] * 2.2f;
        camEyeY = showroomY + 2.55f;
        camEyeZ = showroomZ - tr.fz[8] * 6.8f + tr.rz[8] * 2.2f;

        camLookX = showroomX + tr.fx[8] * 1.5f;
        camLookY = showroomY + 1.05f;
        camLookZ = showroomZ + tr.fz[8] * 1.5f;
    }

    private void updatePlayerLightbar(Kart p) {
        if (p.starTimer > 0f) {
            int[] cols = {0xFFFF1744, 0xFFFFEA00, 0xFF00E676, 0xFF00E5FF, 0xFFD500F9};
            gamepad.setLightbar(cols[(raceTimeMs / 180) % cols.length]);
        } else if (p.shieldTimer > 0f) {
            gamepad.setLightbar(0xFF00FFFF);
        } else if (p.drifting && p.driftStage > 0) {
            gamepad.setLightbar(p.driftStage == 3 ? 0xFFFF2EC4 : (p.driftStage == 2 ? 0xFFFF9100 : 0xFF00E5FF));
        } else {
            gamepad.setLightbar(CarModels.SPECS[p.modelIdx].primaryColor);
        }
    }

    public void showAlert(String msg, int color, float sec) {
        this.alertText = msg;
        this.alertColor = color;
        this.alertTimer = sec;
    }

    private int nextRand() {
        rng ^= (rng << 13);
        rng ^= (rng >>> 17);
        rng ^= (rng << 5);
        return rng & 0x7FFFFFFF;
    }

    private static float distSq(float x1, float z1, float x2, float z2) {
        float dx = x2 - x1, dz = z2 - z1;
        return dx * dx + dz * dz;
    }

    private static float wrapAngle(float a) {
        while (a > (float) Math.PI) a -= (float) (Math.PI * 2.0);
        while (a < -(float) Math.PI) a += (float) (Math.PI * 2.0);
        return a;
    }
}
