package com.willian.superkart3d;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/**
 * Warm, Deep, Low-Pass Filtered 4-Stroke Engine & Musical Stereo/Mono Audio Synthesizer!
 * Eliminates harsh square/sawtooth buzzing completely by using pure band-limited sine
 * harmonics (38-115 Hz deep purr) + simulated 5-speed automatic transmission + 2-pole filter!
 */
public class KartSoundSynth {

    private static final int SAMPLE_RATE = 22050;
    private static final int CHUNK = 512;

    public static final int AUDIO_FULL = 0;
    public static final int AUDIO_SFX_ONLY = 1;
    public static final int AUDIO_MUTED = 2;
    public static final String[] AUDIO_MODE_NAMES = {"COMPLETO", "SÓ EFEITOS", "MUDO"};

    public static final int SFX_HOP = 1;
    public static final int SFX_BOOST = 2;
    public static final int SFX_ITEM_ROULETTE = 3;
    public static final int SFX_ITEM_GOT = 4;
    public static final int SFX_SHELL_SHOOT = 5;
    public static final int SFX_SPINOUT = 6;
    public static final int SFX_LIGHTNING = 7;
    public static final int SFX_COUNTDOWN = 8;
    public static final int SFX_GO = 9;
    public static final int SFX_FINAL_LAP = 10;
    public static final int SFX_VICTORY = 11;
    public static final int SFX_MENU = 12;
    public static final int SFX_EXPLOSION = 13;
    public static final int SFX_SHIELD_EMP = 14;
    public static final int SFX_KNOCKOUT_WARN = 15;

    private volatile boolean running = false;
    private volatile int audioMode = AUDIO_FULL;
    private volatile boolean racingActive = false;
    private volatile int carModelIdx = 0;
    private volatile float speedNorm = 0f;
    private volatile float throttle = 0f;
    private volatile float driftStageNorm = 0f;
    private volatile boolean starMusic = false;
    private volatile boolean boosting = false;

    private volatile int sfxId = 0;
    private volatile int sfxPos = 0;

    private Thread thread;

    public void start() {
        if (running) return;
        running = true;
        thread = new Thread(this::loop, "SuperKartSmoothAudio");
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        running = false;
        if (thread != null) {
            try { thread.join(250); } catch (InterruptedException ignored) {}
            thread = null;
        }
    }

    public void cycleAudioMode() {
        audioMode = (audioMode + 1) % 3;
    }

    public int getAudioMode() { return audioMode; }
    public String getAudioModeLabel() { return AUDIO_MODE_NAMES[audioMode]; }
    public boolean isMuted() { return audioMode == AUDIO_MUTED; }

    public void updateState(boolean active, int modelIdx, float speedNorm, float throttle,
                            int driftStage, boolean star, boolean boost) {
        this.racingActive = active;
        this.carModelIdx = modelIdx;
        this.speedNorm = Math.max(0f, Math.min(1.5f, speedNorm));
        this.throttle = Math.max(0f, Math.min(1f, throttle));
        this.driftStageNorm = driftStage / 3f;
        this.starMusic = star;
        this.boosting = boost;
    }

    public void playSfx(int id) {
        this.sfxPos = 0;
        this.sfxId = id;
    }

    private void loop() {
        int minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack track;
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(Math.max(minBuf, CHUNK * 4))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            track.play();
        } catch (Throwable t) {
            return;
        }

        short[] buf = new short[CHUNK];
        double engPhase = 0.0;
        double sfxPhase1 = 0.0, sfxPhase2 = 0.0;
        int rng = 0x54321ABC;

        float smoothHz = 45f;
        float smoothVol = 0f;
        // 2-pole low-pass filter state for ultra-warm muffled exhaust & air whoosh
        float lp1 = 0f, lp2 = 0f;
        float noiseLp = 0f;

        while (running) {
            int mode = audioMode;
            if (mode == AUDIO_MUTED) {
                for (int i = 0; i < CHUNK; i++) buf[i] = 0;
                track.write(buf, 0, CHUNK);
                continue;
            }

            boolean act = racingActive && (mode == AUDIO_FULL);
            int model = carModelIdx;
            float spd = speedNorm;
            float thr = throttle;
            boolean bst = boosting;

            // Realistic 5-speed automatic transmission RPM curve (deep 38 Hz idle -> 112 Hz redline!)
            float gearFloat = spd * 3.8f;
            int gear = Math.min(4, (int) gearFloat);
            float inGearRpm = (gearFloat - gear) * 0.65f + gear * 0.08f + thr * 0.16f;
            if (bst) inGearRpm += 0.22f;

            float basePitch = (model == 1 || model == 3) ? 34f : (model == 2 ? 52f : (model == 4 ? 68f : 42f));
            float targetHz = basePitch + inGearRpm * 62f;
            float targetVol = act ? (0.018f + thr * 0.038f + spd * 0.018f + (bst ? 0.025f : 0f)) : 0f;

            // Warm low-pass cutoff coefficient (0.08..0.22 keeps sound deep & velvety, zero harshness!)
            float lpAlpha = 0.08f + thr * 0.10f + (bst ? 0.06f : 0f);

            for (int i = 0; i < CHUNK; i++) {
                rng ^= (rng << 13);
                rng ^= (rng >>> 17);
                rng ^= (rng << 5);
                float white = (rng & 0xFFFF) / 32768f - 1f;
                noiseLp += (white - noiseLp) * 0.09f; // soft air whoosh instead of harsh static!

                float out = 0f;

                smoothVol += (targetVol - smoothVol) * 0.003f;
                if (smoothVol > 0.001f) {
                    smoothHz += (targetHz - smoothHz) * 0.0035f;
                    engPhase += smoothHz / SAMPLE_RATE;
                    if (engPhase >= 1.0) engPhase -= 1.0;

                    double w = engPhase * Math.PI * 2.0;
                    float rawEng;
                    if (model == 4) {
                        // Smooth Futuristic Hover Hum (pure warm chord!)
                        rawEng = (float) (Math.sin(w) * 0.70 + Math.sin(w * 1.5) * 0.30);
                    } else {
                        // Band-limited 4-cylinder / V8 warm harmonic purr (ZERO aliased edges!)
                        rawEng = (float) (Math.sin(w) * 0.52
                                + Math.sin(w * 2.0) * 0.34
                                + Math.sin(w * 3.0) * 0.16
                                + Math.sin(w * 4.0) * 0.07)
                                + noiseLp * 0.25f;
                    }

                    // 2-pole warm muffler low-pass filter
                    lp1 += (rawEng - lp1) * lpAlpha;
                    lp2 += (lp1 - lp2) * lpAlpha;
                    out += lp2 * smoothVol * 1.45f;

                    if (bst) {
                        // Soft jet air rush
                        out += noiseLp * 0.065f;
                    }
                }

                // Warm Musical Sine/Chord SFX
                int cur = sfxId;
                if (cur != 0) {
                    int p = sfxPos++;
                    int dur = sfxDuration(cur);
                    double hz = sfxFreq(cur, p);
                    sfxPhase1 += hz / SAMPLE_RATE;
                    if (sfxPhase1 >= 1.0) sfxPhase1 -= 1.0;
                    sfxPhase2 += (hz * 1.5) / SAMPLE_RATE;
                    if (sfxPhase2 >= 1.0) sfxPhase2 -= 1.0;

                    // Smooth attack (first 180 samples) + smooth exponential release (no clicks!)
                    float attack = Math.min(1f, p / 180f);
                    float release = (float) Math.pow(Math.max(0f, 1f - (p / (float) dur)), 1.6);
                    float env = attack * release;

                    if (cur == SFX_LIGHTNING || cur == SFX_EXPLOSION) {
                        out += (noiseLp * 0.85f + (float) Math.sin(sfxPhase1 * Math.PI * 2.0) * 0.25f) * env * 0.30f;
                    } else if (cur == SFX_BOOST) {
                        out += (noiseLp * 0.65f + (float) Math.sin(sfxPhase1 * Math.PI * 2.0) * 0.35f) * env * 0.22f;
                    } else {
                        float warmTone = (float) (Math.sin(sfxPhase1 * Math.PI * 2.0) * 0.78
                                + Math.sin(sfxPhase2 * Math.PI * 2.0) * 0.22);
                        out += warmTone * env * 0.18f;
                    }
                    if (p >= dur) sfxId = 0;
                }

                if (out > 0.88f) out = 0.88f;
                if (out < -0.88f) out = -0.88f;
                buf[i] = (short) (out * 28000f);
            }
            track.write(buf, 0, CHUNK);
        }

        try { track.stop(); track.release(); } catch (Throwable ignored) {}
    }

    private int sfxDuration(int id) {
        switch (id) {
            case SFX_HOP: return SAMPLE_RATE / 9;
            case SFX_BOOST: return (int) (SAMPLE_RATE * 0.38f);
            case SFX_ITEM_ROULETTE: return SAMPLE_RATE / 20;
            case SFX_ITEM_GOT: return SAMPLE_RATE / 4;
            case SFX_SHELL_SHOOT: return SAMPLE_RATE / 6;
            case SFX_SPINOUT: return (int) (SAMPLE_RATE * 0.42f);
            case SFX_LIGHTNING: return (int) (SAMPLE_RATE * 0.50f);
            case SFX_EXPLOSION: return (int) (SAMPLE_RATE * 0.58f);
            case SFX_SHIELD_EMP: return (int) (SAMPLE_RATE * 0.32f);
            case SFX_KNOCKOUT_WARN: return SAMPLE_RATE / 7;
            case SFX_COUNTDOWN: return SAMPLE_RATE / 6;
            case SFX_GO: return (int) (SAMPLE_RATE * 0.35f);
            case SFX_FINAL_LAP: return (int) (SAMPLE_RATE * 0.55f);
            case SFX_VICTORY: return (int) (SAMPLE_RATE * 0.85f);
            default: return SAMPLE_RATE / 18;
        }
    }

    private double sfxFreq(int id, int p) {
        switch (id) {
            case SFX_HOP: return 240.0 + p * 0.12;
            case SFX_BOOST: return 150.0 + p * 0.035;
            case SFX_ITEM_ROULETTE: return 587.33;
            case SFX_ITEM_GOT: return p < 2400 ? 523.25 : 783.99;
            case SFX_SHELL_SHOOT: return Math.max(160.0, 680.0 - p * 0.16);
            case SFX_SPINOUT: return 420.0 - (p % 3000) * 0.07;
            case SFX_LIGHTNING: return 95.0;
            case SFX_EXPLOSION: return Math.max(45.0, 130.0 - p * 0.009);
            case SFX_SHIELD_EMP: return 240.0 + (p % 2200) * 0.16;
            case SFX_KNOCKOUT_WARN: return 659.25;
            case SFX_COUNTDOWN: return 440.0;
            case SFX_GO: return p < 2500 ? 523.25 : 783.99;
            case SFX_FINAL_LAP:
            case SFX_VICTORY:
                if (p < 3200) return 440.00;
                if (p < 6400) return 554.37;
                if (p < 9600) return 659.25;
                return 880.00;
            default: return 480.0;
        }
    }
}
