package com.willian.superkart3d;

import android.app.Activity;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;

import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLDisplay;

public class MainActivity extends Activity {

    private GLSurfaceView glView;
    private KartHudView hudView;
    private GamepadInput gamepad;
    private KartSoundSynth sound;
    private KartRaceEngine engine;

    private long lastNavMs = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        gamepad = new GamepadInput();
        sound = new KartSoundSynth();
        engine = new KartRaceEngine(this, gamepad, sound);

        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        // Enable 4x MSAA Hardware Anti-Aliasing with graceful fallback!
        glView.setEGLConfigChooser(new MultisampleConfigChooser());
        glView.setRenderer(new KartRenderer(engine));
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);

        hudView = new KartHudView(this, engine, gamepad, sound);

        FrameLayout root = new FrameLayout(this);
        root.addView(glView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(hudView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        setContentView(root);
        hideBars();
    }

    /**
     * Requests 4x MSAA (or 2x MSAA, or standard 16-bit depth) so 3D edges are crisp & smooth!
     */
    private static class MultisampleConfigChooser implements GLSurfaceView.EGLConfigChooser {
        @Override
        public EGLConfig chooseConfig(EGL10 egl, EGLDisplay display) {
            int[][] specs = {
                    {
                            EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                            EGL10.EGL_ALPHA_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16,
                            EGL10.EGL_RENDERABLE_TYPE, 4,
                            EGL10.EGL_SAMPLE_BUFFERS, 1, EGL10.EGL_SAMPLES, 4,
                            EGL10.EGL_NONE
                    },
                    {
                            EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                            EGL10.EGL_ALPHA_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16,
                            EGL10.EGL_RENDERABLE_TYPE, 4,
                            EGL10.EGL_SAMPLE_BUFFERS, 1, EGL10.EGL_SAMPLES, 2,
                            EGL10.EGL_NONE
                    },
                    {
                            EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                            EGL10.EGL_ALPHA_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16,
                            EGL10.EGL_RENDERABLE_TYPE, 4,
                            EGL10.EGL_NONE
                    }
            };
            EGLConfig[] configs = new EGLConfig[1];
            int[] num = new int[1];
            for (int[] spec : specs) {
                if (egl.eglChooseConfig(display, spec, configs, 1, num) && num[0] > 0) {
                    return configs[0];
                }
            }
            return null;
        }
    }

    private void hideBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController ic = getWindow().getInsetsController();
            if (ic != null) {
                ic.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                ic.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            //noinspection deprecation
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideBars();
        gamepad.scanDevices();
        sound.start();
        glView.onResume();
        hudView.resumeHud();
    }

    @Override
    protected void onPause() {
        hudView.pauseHud();
        glView.onPause();
        sound.updateState(false, 0, 0f, 0f, 0, false, false);
        if (engine.state == KartRaceEngine.STATE_RACING || engine.state == KartRaceEngine.STATE_COUNTDOWN) {
            engine.state = KartRaceEngine.STATE_PAUSED;
            engine.pauseIndex = 0;
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        sound.stop();
        gamepad.closeLights();
        super.onDestroy();
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent ev) {
        long now = SystemClock.uptimeMillis();
        float ax = Math.abs(ev.getAxisValue(MotionEvent.AXIS_HAT_X)) > Math.abs(ev.getAxisValue(MotionEvent.AXIS_X))
                ? ev.getAxisValue(MotionEvent.AXIS_HAT_X) : ev.getAxisValue(MotionEvent.AXIS_X);
        float ay = Math.abs(ev.getAxisValue(MotionEvent.AXIS_HAT_Y)) > Math.abs(ev.getAxisValue(MotionEvent.AXIS_Y))
                ? ev.getAxisValue(MotionEvent.AXIS_HAT_Y) : ev.getAxisValue(MotionEvent.AXIS_Y);

        if (engine.state == KartRaceEngine.STATE_MENU && now - lastNavMs > 215) {
            if (Math.abs(ay) > 0.55f) {
                lastNavMs = now;
                engine.menuRow = (engine.menuRow + (ay > 0 ? 1 : 2)) % 3;
                sound.playSfx(KartSoundSynth.SFX_MENU);
            } else if (Math.abs(ax) > 0.55f) {
                lastNavMs = now;
                adjustMenuRowOption(ax > 0 ? 1 : -1);
            }
        } else if (engine.state == KartRaceEngine.STATE_FINISHED && Math.abs(ax) > 0.55f && now - lastNavMs > 220) {
            lastNavMs = now;
            engine.finishMenuIdx = (engine.finishMenuIdx + (ax > 0 ? 1 : 2)) % 3;
            sound.playSfx(KartSoundSynth.SFX_MENU);
        } else if (engine.state == KartRaceEngine.STATE_PAUSED && Math.abs(ay) > 0.55f && now - lastNavMs > 210) {
            lastNavMs = now;
            engine.pauseIndex = (engine.pauseIndex + (ay > 0 ? 1 : 4)) % 5;
            sound.playSfx(KartSoundSynth.SFX_MENU);
        }

        if (gamepad.onMotionEvent(ev)) return true;
        return super.dispatchGenericMotionEvent(ev);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent ev) {
        int code = ev.getKeyCode();
        boolean firstDown = ev.getAction() == KeyEvent.ACTION_DOWN && ev.getRepeatCount() == 0;

        if (engine.state == KartRaceEngine.STATE_MENU) {
            if (firstDown) {
                switch (code) {
                    case KeyEvent.KEYCODE_DPAD_UP:
                        engine.menuRow = (engine.menuRow + 2) % 3;
                        sound.playSfx(KartSoundSynth.SFX_MENU);
                        return true;
                    case KeyEvent.KEYCODE_DPAD_DOWN:
                        engine.menuRow = (engine.menuRow + 1) % 3;
                        sound.playSfx(KartSoundSynth.SFX_MENU);
                        return true;
                    case KeyEvent.KEYCODE_DPAD_LEFT:
                    case KeyEvent.KEYCODE_BUTTON_L1:
                        adjustMenuRowOption(-1);
                        return true;
                    case KeyEvent.KEYCODE_DPAD_RIGHT:
                    case KeyEvent.KEYCODE_BUTTON_R1:
                        adjustMenuRowOption(1);
                        return true;
                    case KeyEvent.KEYCODE_BUTTON_Y:
                        engine.menuRow = 1;
                        adjustMenuRowOption(1);
                        return true;
                    case KeyEvent.KEYCODE_BUTTON_B: // Circle = Quick Sensitivity Preset!
                        gamepad.cycleSensitivity();
                        sound.playSfx(KartSoundSynth.SFX_MENU);
                        return true;
                    case KeyEvent.KEYCODE_BUTTON_SELECT: // Share = Cycle Audio Mode!
                        sound.cycleAudioMode();
                        if (!sound.isMuted()) sound.playSfx(KartSoundSynth.SFX_MENU);
                        return true;
                    case KeyEvent.KEYCODE_BUTTON_A:
                    case KeyEvent.KEYCODE_BUTTON_START:
                    case KeyEvent.KEYCODE_DPAD_CENTER:
                    case KeyEvent.KEYCODE_ENTER:
                        engine.startRace(engine.selectedTrackIdx);
                        return true;
                }
            }
            return code != KeyEvent.KEYCODE_BACK && code != KeyEvent.KEYCODE_VOLUME_UP
                    && code != KeyEvent.KEYCODE_VOLUME_DOWN && code != KeyEvent.KEYCODE_VOLUME_MUTE;
        }

        if (engine.state == KartRaceEngine.STATE_FINISHED) {
            if (firstDown) {
                switch (code) {
                    case KeyEvent.KEYCODE_DPAD_LEFT:
                        engine.finishMenuIdx = (engine.finishMenuIdx + 2) % 3;
                        sound.playSfx(KartSoundSynth.SFX_MENU);
                        return true;
                    case KeyEvent.KEYCODE_DPAD_RIGHT:
                        engine.finishMenuIdx = (engine.finishMenuIdx + 1) % 3;
                        sound.playSfx(KartSoundSynth.SFX_MENU);
                        return true;
                    case KeyEvent.KEYCODE_BUTTON_A:
                    case KeyEvent.KEYCODE_BUTTON_START:
                    case KeyEvent.KEYCODE_DPAD_CENTER:
                    case KeyEvent.KEYCODE_ENTER:
                        if (engine.finishMenuIdx == 0) engine.startRace(engine.selectedTrackIdx);
                        else if (engine.finishMenuIdx == 1) {
                            int next = (engine.selectedTrackIdx + 1) % engine.getTracks().length;
                            engine.startRace(next);
                        } else {
                            engine.setupGrid(engine.selectedTrackIdx);
                            engine.state = KartRaceEngine.STATE_MENU;
                        }
                        return true;
                    case KeyEvent.KEYCODE_BACK:
                        engine.setupGrid(engine.selectedTrackIdx);
                        engine.state = KartRaceEngine.STATE_MENU;
                        return true;
                }
            }
            return true;
        }

        if (engine.state == KartRaceEngine.STATE_PAUSED) {
            if (firstDown) {
                switch (code) {
                    case KeyEvent.KEYCODE_DPAD_UP:
                        engine.pauseIndex = (engine.pauseIndex + 4) % 5;
                        sound.playSfx(KartSoundSynth.SFX_MENU);
                        return true;
                    case KeyEvent.KEYCODE_DPAD_DOWN:
                        engine.pauseIndex = (engine.pauseIndex + 1) % 5;
                        sound.playSfx(KartSoundSynth.SFX_MENU);
                        return true;
                    case KeyEvent.KEYCODE_BUTTON_START:
                    case KeyEvent.KEYCODE_BUTTON_B:
                    case KeyEvent.KEYCODE_BACK:
                        engine.state = KartRaceEngine.STATE_RACING;
                        sound.playSfx(KartSoundSynth.SFX_MENU);
                        return true;
                    case KeyEvent.KEYCODE_BUTTON_A:
                    case KeyEvent.KEYCODE_DPAD_CENTER:
                    case KeyEvent.KEYCODE_ENTER:
                        executePauseSelection();
                        return true;
                }
            }
            return true;
        }

        if (firstDown) {
            if (code == KeyEvent.KEYCODE_BUTTON_START || code == KeyEvent.KEYCODE_BACK) {
                engine.state = KartRaceEngine.STATE_PAUSED;
                engine.pauseIndex = 0;
                gamepad.resetHeld();
                sound.playSfx(KartSoundSynth.SFX_MENU);
                return true;
            }
            if (code == KeyEvent.KEYCODE_BUTTON_L1
                    || code == KeyEvent.KEYCODE_BUTTON_X
                    || code == KeyEvent.KEYCODE_BUTTON_B) {
                engine.firePlayerItem();
                return true;
            }
            if (code == KeyEvent.KEYCODE_BUTTON_Y) {
                engine.cycleCamera();
                return true;
            }
            if (code == KeyEvent.KEYCODE_BUTTON_SELECT) {
                sound.cycleAudioMode();
                engine.showAlert("ÁUDIO: " + sound.getAudioModeLabel(), 0xFF00E5FF, 1.2f);
                return true;
            }
        }

        if (gamepad.onGameplayKey(ev)) return true;
        return super.dispatchKeyEvent(ev);
    }

    private void adjustMenuRowOption(int delta) {
        if (engine.menuRow == 0) {
            engine.selectedMode = (engine.selectedMode + delta + 4) % 4;
        } else if (engine.menuRow == 1) {
            engine.playerCarChoice = (engine.playerCarChoice + delta + CarModels.COUNT) % CarModels.COUNT;
            gamepad.setLightbar(CarModels.SPECS[engine.playerCarChoice].primaryColor);
        } else {
            int n = engine.getTracks().length;
            engine.selectedTrackIdx = (engine.selectedTrackIdx + delta + n) % n;
        }
        engine.setupGrid(engine.selectedTrackIdx);
        sound.playSfx(KartSoundSynth.SFX_MENU);
    }

    private void executePauseSelection() {
        switch (engine.pauseIndex) {
            case 0:
                engine.state = KartRaceEngine.STATE_RACING;
                sound.playSfx(KartSoundSynth.SFX_MENU);
                break;
            case 1:
                gamepad.cycleSensitivity();
                sound.playSfx(KartSoundSynth.SFX_MENU);
                break;
            case 2:
                sound.cycleAudioMode();
                if (!sound.isMuted()) sound.playSfx(KartSoundSynth.SFX_MENU);
                break;
            case 3:
                engine.startRace(engine.selectedTrackIdx);
                break;
            case 4:
                gamepad.resetHeld();
                engine.setupGrid(engine.selectedTrackIdx);
                engine.state = KartRaceEngine.STATE_MENU;
                sound.playSfx(KartSoundSynth.SFX_MENU);
                break;
        }
    }
}
