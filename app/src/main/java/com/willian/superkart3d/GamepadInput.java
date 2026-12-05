package com.willian.superkart3d;

import android.hardware.lights.Light;
import android.hardware.lights.LightState;
import android.hardware.lights.LightsManager;
import android.hardware.lights.LightsRequest;
import android.os.Build;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

import java.util.List;

/**
 * Precision DualShock 4 + Android TV Remote controller manager with
 * progressive cubic response curve and temporal steering rack smoothing
 * to eliminate twitchiness on TV screens.
 */
public class GamepadInput {

    // Target raw curved input (-1..+1) and smoothed wheel rack (-1..+1)
    private volatile float targetSteer = 0f;
    public volatile float steer = 0f;
    public volatile float throttle = 0f;
    public volatile boolean brakeHeld = false;
    public volatile boolean driftHeld = false;

    // 0 = Suave (default, 0.90x), 1 = Normal (1.05x), 2 = Rápida (1.20x)
    public volatile int sensitivityPreset = 0;
    public static final String[] SENS_NAMES = {"SUAVE", "NORMAL", "RÁPIDA"};
    private static final float[] SENS_MULTIPLIERS = {0.90f, 1.05f, 1.20f};

    private float stickX = 0f, hatX = 0f;
    private float analogR2 = 0f, analogL2 = 0f;
    private boolean dpadL, dpadR, dpadU, dpadD;
    private boolean crossThrottle, digitalR2;
    private boolean r1Drift, digitalL2;

    private int gamepadDeviceId = -1;
    private String deviceLabel = "Controle TV / PS4";
    private boolean ps4Connected = false;

    private LightsManager.LightsSession lightsSession;
    private Light rgbLight;
    private int lastLedColor = 0;
    private long lastLedMs = 0;
    private long lastRumbleMs = 0;

    public GamepadInput() {
        scanDevices();
    }

    public void cycleSensitivity() {
        sensitivityPreset = (sensitivityPreset + 1) % SENS_NAMES.length;
    }

    public float getSensitivityMultiplier() {
        return SENS_MULTIPLIERS[sensitivityPreset];
    }

    public void scanDevices() {
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice dev = InputDevice.getDevice(id);
            if (dev == null) continue;
            int src = dev.getSources();
            boolean isPad = (src & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
                    || (src & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK;
            String n = dev.getName();
            if (isPad && n != null && !n.contains("virtual") && !n.contains("Xiaomi RC")) {
                bindDevice(dev);
                if (dev.getVendorId() == 0x054c || n.toLowerCase().contains("wireless controller")) {
                    break;
                }
            }
        }
    }

    private void bindDevice(InputDevice dev) {
        if (dev.getId() == gamepadDeviceId) return;
        gamepadDeviceId = dev.getId();
        String n = dev.getName() != null ? dev.getName() : "Gamepad";
        if (dev.getVendorId() == 0x054c || n.toLowerCase().contains("wireless controller")) {
            deviceLabel = "PS4 DualShock 4";
        } else {
            deviceLabel = n;
        }
        ps4Connected = true;
        initLightbar(dev);
    }

    public String getDeviceLabel() { return deviceLabel; }
    public boolean isGamepadConnected() { return ps4Connected; }

    /**
     * Called every physics frame (60Hz) to apply silky-smooth steering rack inertia!
     */
    public void stepSmoothing(float dt) {
        float tgt = targetSteer;
        // Crisp turn-in, fast self-centering when letting go of the stick.
        float rate = (Math.abs(tgt) < Math.abs(steer) || tgt * steer < 0f) ? 11.5f : 7.5f;
        steer += (tgt - steer) * Math.min(1f, dt * rate);
        if (Math.abs(steer) < 0.004f && Math.abs(tgt) < 0.004f) {
            steer = 0f;
        }
    }

    private void recompute() {
        float s = stickX;
        if (Math.abs(hatX) > Math.abs(s)) s = hatX * 0.80f;
        if (dpadL || dpadR) {
            float dp = ((dpadR ? 1f : 0f) - (dpadL ? 1f : 0f)) * 0.80f;
            if (Math.abs(dp) > Math.abs(s)) s = dp;
        }

        // Progressive precision curve: gentle around center, strong at full lock.
        float abs = Math.min(1f, Math.abs(s));
        targetSteer = Math.signum(s) * (0.35f * abs + 0.65f * abs * abs);

        float t = analogR2;
        if (crossThrottle || digitalR2 || dpadU) t = 1f;
        throttle = Math.max(0f, Math.min(1f, t));

        driftHeld = r1Drift || digitalL2 || (analogL2 > 0.28f);
        brakeHeld = dpadD;
    }

    public boolean onMotionEvent(MotionEvent ev) {
        int src = ev.getSource();
        if ((src & InputDevice.SOURCE_JOYSTICK) == 0 && (src & InputDevice.SOURCE_GAMEPAD) == 0) {
            return false;
        }
        InputDevice dev = ev.getDevice();
        if (dev != null) bindDevice(dev);

        // Generous 16% center deadzone prevents unintended micro-twitches
        stickX = deadzone(ev.getAxisValue(MotionEvent.AXIS_X), 0.16f);
        hatX = deadzone(ev.getAxisValue(MotionEvent.AXIS_HAT_X), 0.22f);
        analogR2 = trigDeadzone(Math.max(ev.getAxisValue(MotionEvent.AXIS_RTRIGGER),
                ev.getAxisValue(MotionEvent.AXIS_GAS)), 0.06f);
        analogL2 = trigDeadzone(Math.max(ev.getAxisValue(MotionEvent.AXIS_LTRIGGER),
                ev.getAxisValue(MotionEvent.AXIS_BRAKE)), 0.06f);
        recompute();
        return true;
    }

    public boolean onGameplayKey(KeyEvent ev) {
        InputDevice dev = ev.getDevice();
        if (dev != null && dev.getVendorId() == 0x054c) bindDevice(dev);

        boolean down = ev.getAction() == KeyEvent.ACTION_DOWN;
        switch (ev.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT: dpadL = down; recompute(); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: dpadR = down; recompute(); return true;
            case KeyEvent.KEYCODE_DPAD_UP: dpadU = down; recompute(); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: dpadD = down; recompute(); return true;
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_DPAD_CENTER:
                crossThrottle = down; recompute(); return true;
            case KeyEvent.KEYCODE_BUTTON_R2:
                digitalR2 = down; recompute(); return true;
            case KeyEvent.KEYCODE_BUTTON_R1:
                r1Drift = down; recompute(); return true;
            case KeyEvent.KEYCODE_BUTTON_L2:
                digitalL2 = down; recompute(); return true;
            default:
                return false;
        }
    }

    public void resetHeld() {
        stickX = hatX = analogR2 = analogL2 = 0f;
        dpadL = dpadR = dpadU = dpadD = false;
        crossThrottle = digitalR2 = r1Drift = digitalL2 = false;
        targetSteer = 0f;
        steer = 0f;
        recompute();
    }

    private static float deadzone(float v, float dz) {
        if (Math.abs(v) <= dz) return 0f;
        return Math.signum(v) * ((Math.abs(v) - dz) / (1f - dz));
    }

    private static float trigDeadzone(float v, float dz) {
        if (v <= dz) return 0f;
        return Math.min(1f, (v - dz) / (1f - dz));
    }

    public void rumble(int ms, int amp) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastRumbleMs < 75) return;
        lastRumbleMs = now;
        try {
            InputDevice dev = InputDevice.getDevice(gamepadDeviceId);
            if (dev == null) return;
            VibratorManager vm = dev.getVibratorManager();
            int[] ids = vm.getVibratorIds();
            if (ids.length > 0) {
                Vibrator v = vm.getVibrator(ids[0]);
                if (v.hasVibrator()) {
                    v.vibrate(VibrationEffect.createOneShot(ms, Math.max(1, Math.min(255, amp))));
                }
            }
        } catch (Throwable ignored) {}
    }

    private void initLightbar(InputDevice dev) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        closeLights();
        try {
            LightsManager lm = dev.getLightsManager();
            List<Light> lights = lm.getLights();
            for (Light l : lights) {
                if (l.hasRgbControl()) {
                    rgbLight = l;
                    lightsSession = lm.openSession();
                    break;
                }
            }
        } catch (Throwable ignored) {}
    }

    public void setLightbar(int argb) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        if (lightsSession == null || rgbLight == null || argb == lastLedColor) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastLedMs < 180) return;
        lastLedMs = now;
        lastLedColor = argb;
        try {
            lightsSession.requestLights(new LightsRequest.Builder()
                    .addLight(rgbLight, new LightState.Builder().setColor(argb).build())
                    .build());
        } catch (Throwable ignored) {}
    }

    public void closeLights() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lightsSession != null) {
            try { lightsSession.close(); } catch (Throwable ignored) {}
        }
        lightsSession = null;
        rgbLight = null;
    }
}
