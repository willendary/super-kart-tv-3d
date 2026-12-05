package com.willian.superkart3d;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Smooth Anti-Aliased OpenGL ES 2.0 Renderer with:
 * - Dedicated 512x512 GL_REPEAT Mipmapped Textures (zero pixelated low-res tiles!)
 * - Automotive Clear-Coat Environment Sky Reflection + Blinn-Phong Specular Shader
 * - High-poly Smooth-Normal Lofted Cars & 28-segment Rounded Racing Tires
 */
public class KartRenderer implements GLSurfaceView.Renderer {

    private static final String VERTEX_SHADER =
            "uniform mat4 uMVPMatrix;\n" +
            "uniform mat4 uModelMatrix;\n" +
            "attribute vec3 aPosition;\n" +
            "attribute vec3 aNormal;\n" +
            "attribute vec4 aColor;\n" +
            "attribute vec2 aUV;\n" +
            "varying vec4 vColor;\n" +
            "varying vec3 vWorldNormal;\n" +
            "varying vec3 vWorldPos;\n" +
            "varying vec2 vUV;\n" +
            "varying float vEyeDist;\n" +
            "void main() {\n" +
            "    vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);\n" +
            "    vec4 glPos = uMVPMatrix * vec4(aPosition, 1.0);\n" +
            "    gl_Position = glPos;\n" +
            "    vWorldPos = worldPos.xyz;\n" +
            "    vEyeDist = glPos.w;\n" +
            "    vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);\n" +
            "    vColor = aColor;\n" +
            "    vUV = aUV;\n" +
            "}\n";

    private static final String FRAGMENT_SHADER =
            "precision mediump float;\n" +
            "uniform sampler2D uTex;\n" +
            "uniform vec4 uTint;\n" +
            "uniform float uUnlit;\n" +
            "uniform float uSpecular;\n" +
            "uniform float uCoat;\n" +
            "uniform vec3 uCamPos;\n" +
            "uniform vec3 uSkyZenith;\n" +
            "uniform vec3 uSkyHorizon;\n" +
            "uniform vec3 uFogColor;\n" +
            "varying vec4 vColor;\n" +
            "varying vec3 vWorldNormal;\n" +
            "varying vec3 vWorldPos;\n" +
            "varying vec2 vUV;\n" +
            "varying float vEyeDist;\n" +
            "void main() {\n" +
            "    vec4 texel = texture2D(uTex, vUV);\n" +
            "    vec3 baseRgb = vColor.rgb * texel.rgb * uTint.rgb;\n" +
            "    vec3 N = normalize(vWorldNormal);\n" +
            "    vec3 L = normalize(vec3(0.42, 0.84, 0.34));\n" +
            "    vec3 V = normalize(uCamPos - vWorldPos);\n" +
            "    vec3 H = normalize(L + V);\n" +
            "    vec3 R = reflect(-V, N);\n" +
            "    float hemi = 0.44 + 0.24 * (N.y * 0.5 + 0.5);\n" +
            "    float diff = max(dot(N, L), 0.0) * 0.58;\n" +
            "    float spec = pow(max(dot(N, H), 0.0), 42.0) * uSpecular;\n" +
            "    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.6);\n" +
            "    vec3 envCol = mix(uSkyHorizon * 0.45, mix(uSkyHorizon, uSkyZenith, clamp(R.y, 0.0, 1.0)), smoothstep(-0.2, 0.35, R.y));\n" +
            "    vec3 lit = baseRgb * (hemi + diff) + envCol * (uCoat * (0.18 + 0.65 * fresnel)) + vec3(spec);\n" +
            "    vec3 shaded = mix(lit, baseRgb * 1.08, uUnlit);\n" +
            "    float fog = clamp((vEyeDist - 185.0) / 370.0, 0.0, 0.82) * (1.0 - uUnlit * 0.85);\n" +
            "    vec3 finalRgb = mix(shaded, uFogColor, fog);\n" +
            "    gl_FragColor = vec4(finalRgb, vColor.a * texel.a * uTint.a);\n" +
            "}\n";

    private final KartRaceEngine engine;

    private int programId;
    private ProceduralTextures.TexSet tex;
    private int uMVPLoc, uModelLoc, uTintLoc, uUnlitLoc, uSpecLoc, uCoatLoc;
    private int uCamPosLoc, uZenithLoc, uHorizonLoc, uFogLoc, uTexLoc;
    private int aPosLoc, aNormLoc, aColLoc, aUVLoc;

    private Track3D.WorldMeshes[] worldMeshes;
    private MeshBuilder.Mesh[] carMeshes;
    private MeshBuilder.Mesh wheelMesh;
    private MeshBuilder.Mesh hoverThrusterMesh;
    private MeshBuilder.Mesh pedestalMesh;
    private MeshBuilder.Mesh shadowDiscMesh;
    private MeshBuilder.Mesh itemBoxMesh;
    private MeshBuilder.Mesh greenShellMesh;
    private MeshBuilder.Mesh redShellMesh;
    private MeshBuilder.Mesh blueOrbMesh;
    private MeshBuilder.Mesh bananaMesh;
    private MeshBuilder.Mesh bombMesh;
    private MeshBuilder.Mesh sphereEffectMesh;
    private MeshBuilder.Mesh boostFlameMesh;

    private final float[] projMatrix = new float[16];
    private final float[] viewMatrix = new float[16];
    private final float[] vpMatrix = new float[16];
    private final float[] modelMatrix = new float[16];
    private final float[] mvpMatrix = new float[16];

    private long lastTimeNs = 0;
    private float animTime = 0f;

    public KartRenderer(KartRaceEngine engine) {
        this.engine = engine;
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthFunc(GLES20.GL_LEQUAL);
        GLES20.glDisable(GLES20.GL_CULL_FACE);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);

        int vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER);
        int fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER);
        programId = GLES20.glCreateProgram();
        GLES20.glAttachShader(programId, vs);
        GLES20.glAttachShader(programId, fs);
        GLES20.glLinkProgram(programId);

        uMVPLoc = GLES20.glGetUniformLocation(programId, "uMVPMatrix");
        uModelLoc = GLES20.glGetUniformLocation(programId, "uModelMatrix");
        uTintLoc = GLES20.glGetUniformLocation(programId, "uTint");
        uUnlitLoc = GLES20.glGetUniformLocation(programId, "uUnlit");
        uSpecLoc = GLES20.glGetUniformLocation(programId, "uSpecular");
        uCoatLoc = GLES20.glGetUniformLocation(programId, "uCoat");
        uCamPosLoc = GLES20.glGetUniformLocation(programId, "uCamPos");
        uZenithLoc = GLES20.glGetUniformLocation(programId, "uSkyZenith");
        uHorizonLoc = GLES20.glGetUniformLocation(programId, "uSkyHorizon");
        uFogLoc = GLES20.glGetUniformLocation(programId, "uFogColor");
        uTexLoc = GLES20.glGetUniformLocation(programId, "uTex");

        aPosLoc = GLES20.glGetAttribLocation(programId, "aPosition");
        aNormLoc = GLES20.glGetAttribLocation(programId, "aNormal");
        aColLoc = GLES20.glGetAttribLocation(programId, "aColor");
        aUVLoc = GLES20.glGetAttribLocation(programId, "aUV");

        tex = ProceduralTextures.createAllTextures();
        buildAllMeshes();
        lastTimeNs = System.nanoTime();
    }

    private void buildAllMeshes() {
        Track3D[] tracks = engine.getTracks();
        worldMeshes = new Track3D.WorldMeshes[tracks.length];
        for (int i = 0; i < tracks.length; i++) {
            worldMeshes[i] = tracks[i].buildAllMeshes();
        }

        carMeshes = new MeshBuilder.Mesh[CarModels.COUNT];
        for (int i = 0; i < CarModels.COUNT; i++) {
            carMeshes[i] = CarModels.buildVehicleMesh(i);
        }

        // 28-segment rounded-shoulder tire + 5-spoke alloy rim!
        MeshBuilder wmb = new MeshBuilder(1600);
        wmb.addRoundedWheelZ(0f, 0f, 0f, 0.48f, 0.46f, 28, 0xFF1A1E26, 0xFFE8EEF5);
        wheelMesh = wmb.build();

        hoverThrusterMesh = CarModels.buildHoverThrusterMesh();
        pedestalMesh = CarModels.buildShowroomPedestalMesh();

        MeshBuilder shmb = new MeshBuilder(96);
        shmb.addFlatDiscY(0f, 0.05f, 0f, 2.05f, 24, 0xAA000000, 0x00000000);
        shadowDiscMesh = shmb.build();

        // Smooth Glowing Crystal Orb for Item Pickups!
        MeshBuilder imb = new MeshBuilder(600);
        imb.addSmoothEllipsoid(0f, 0f, 0f, 1.15f, 1.15f, 1.15f, 14, 20, 0xCC00E5FF);
        imb.addSmoothEllipsoid(0f, 0f, 0f, 0.68f, 0.68f, 0.68f, 10, 14, 0xFFFFEA00);
        itemBoxMesh = imb.build();

        greenShellMesh = buildSmoothShell(0xFF00E676, false);
        redShellMesh = buildSmoothShell(0xFFFF2E55, false);
        blueOrbMesh = buildSmoothShell(0xFF00B0FF, true);

        MeshBuilder bmb = new MeshBuilder(240);
        bmb.addSmoothCylinderY(0f, 0f, 0f, 0.72f, 0.08f, 1.90f, 16, 0xFFFFEA00);
        bananaMesh = bmb.build();

        MeshBuilder bombMb = new MeshBuilder(420);
        bombMb.addSmoothEllipsoid(0f, 0.95f, 0f, 0.92f, 0.92f, 0.92f, 14, 20, 0xFF1C202B);
        bombMb.addSmoothCylinderY(0f, 1.78f, 0f, 0.24f, 0.24f, 0.24f, 12, 0xFFFFD600);
        bombMb.addSmoothEllipsoid(0f, 2.18f, 0f, 0.22f, 0.22f, 0.22f, 10, 14, 0xFFFF5500);
        bombMesh = bombMb.build();

        MeshBuilder efMb = new MeshBuilder(640);
        efMb.addSmoothEllipsoid(0f, 0f, 0f, 1.0f, 1.0f, 1.0f, 16, 24, 0xFFFFFFFF);
        sphereEffectMesh = efMb.build();

        MeshBuilder flMb = new MeshBuilder(220);
        flMb.addSmoothCylinderX(-2.0f, 0f, 0f, 0.03f, 0.24f, 2.0f, 14, 0xFFFFFFFF);
        boostFlameMesh = flMb.build();
    }

    private MeshBuilder.Mesh buildSmoothShell(int col, boolean winged) {
        MeshBuilder mb = new MeshBuilder(480);
        mb.addSmoothEllipsoid(0f, 0.56f, 0f, 0.88f, 0.62f, 0.88f, 14, 20, col);
        mb.addSmoothCylinderY(0f, 0.36f, 0f, 0.95f, 0.95f, 0.16f, 18, 0xFFFFF8E1);
        if (winged) {
            mb.addCurvedWingZ(0f, 0.88f, 2.35f, 0.55f, 0.12f, 0.2f, 0xFFFFFFFF);
        }
        return mb.build();
    }

    private void bindTex(int texId) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId);
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
        float aspect = Math.max(0.5f, width / (float) Math.max(1, height));
        Matrix.perspectiveM(projMatrix, 0, 54f, aspect, 1.0f, 640f);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = (now - lastTimeNs) / 1_000_000_000f;
        lastTimeNs = now;
        if (dt <= 0f || dt > 0.05f) dt = 1f / 60f;
        animTime += dt;

        engine.update(dt);
        Track3D tr = engine.getCurrentTrack();
        Track3D.WorldMeshes wm = worldMeshes[tr.id];

        float hr = ((tr.skyHorizonColor >>> 16) & 0xFF) / 255f;
        float hg = ((tr.skyHorizonColor >>> 8) & 0xFF) / 255f;
        float hb = (tr.skyHorizonColor & 0xFF) / 255f;
        GLES20.glClearColor(hr, hg, hb, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);

        GLES20.glUseProgram(programId);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glUniform1i(uTexLoc, 0);

        GLES20.glUniform3f(uZenithLoc,
                ((tr.skyZenithColor >>> 16) & 0xFF) / 255f,
                ((tr.skyZenithColor >>> 8) & 0xFF) / 255f,
                (tr.skyZenithColor & 0xFF) / 255f);
        GLES20.glUniform3f(uHorizonLoc, hr, hg, hb);
        GLES20.glUniform3f(uFogLoc,
                ((tr.fogColor >>> 16) & 0xFF) / 255f,
                ((tr.fogColor >>> 8) & 0xFF) / 255f,
                (tr.fogColor & 0xFF) / 255f);
        GLES20.glUniform3f(uCamPosLoc, engine.camEyeX, engine.camEyeY, engine.camEyeZ);

        Matrix.setLookAtM(viewMatrix, 0,
                engine.camEyeX, engine.camEyeY, engine.camEyeZ,
                engine.camLookX, engine.camLookY, engine.camLookZ,
                0f, 1f, 0f);
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0);

        // 1. SkyDome
        GLES20.glDepthMask(false);
        bindTex(tex.white);
        Matrix.setIdentityM(modelMatrix, 0);
        Matrix.translateM(modelMatrix, 0, engine.camEyeX, engine.camEyeY - 25f, engine.camEyeZ);
        Matrix.rotateM(modelMatrix, 0, animTime * 1.0f, 0f, 1f, 0f);
        setUniforms(1f, 1f, 1f, 1f, 1.0f, 0f, 0f);
        wm.sky.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
        GLES20.glDepthMask(true);

        // 2. Multi-Texture Smooth Landscape & Road!
        Matrix.setIdentityM(modelMatrix, 0);
        if (wm.liquid.vertexCount > 0) {
            bindTex(tr.theme == Track3D.THEME_LAVA ? tex.lava : tex.water);
            setUniforms(1f, 1f, 1f, 1f, tr.theme == Track3D.THEME_LAVA ? 0.55f : 0.05f, 0.65f, 0.35f);
            wm.liquid.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
        }
        if (wm.terrain.vertexCount > 0) {
            bindTex(tex.grass);
            setUniforms(1f, 1f, 1f, 1f, 0f, 0.05f, 0f);
            wm.terrain.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
        }

        bindTex(tr.theme == Track3D.THEME_RAINBOW ? tex.roadRainbow : tex.roadAsphalt);
        setUniforms(1f, 1f, 1f, 1f,
                tr.theme == Track3D.THEME_RAINBOW ? 0.35f : 0f,
                tr.theme == Track3D.THEME_RAINBOW ? 0.65f : 0.18f,
                tr.theme == Track3D.THEME_RAINBOW ? 0.30f : 0.06f);
        wm.road.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);

        bindTex(tex.startChecker);
        setUniforms(1f, 1f, 1f, 1f, 0f, 0.2f, 0f);
        wm.checker.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);

        bindTex(tex.boostPad);
        setUniforms(1f, 1f, 1f, 1f, 0.65f, 0.5f, 0.2f);
        wm.boostPads.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);

        bindTex(tex.white);
        setUniforms(1f, 1f, 1f, 1f, 0f, 0.22f, 0.05f);
        wm.props.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);

        // 3. Garage Showroom Turntable
        if (engine.state == KartRaceEngine.STATE_MENU) {
            drawShowroomShowcase();
            return;
        }

        // 4. Smooth Glowing Item Orbs
        for (int i = 0; i < tr.itemBoxes.size(); i++) {
            Track3D.ItemBoxSpawn box = tr.itemBoxes.get(i);
            if (box.respawnTimer > 0f) continue;
            float bob = (float) Math.sin(animTime * 3.6f + i) * 0.32f;
            Matrix.setIdentityM(modelMatrix, 0);
            Matrix.translateM(modelMatrix, 0, box.x, box.y + bob, box.z);
            Matrix.rotateM(modelMatrix, 0, animTime * 110f + i * 35f, 0f, 1f, 0f);
            setUniforms(1f, 1f, 1f, 0.88f, 0.55f, 0.9f, 0.45f);
            itemBoxMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
        }

        // 5. Active Projectiles & Explosions
        for (int i = 0; i < engine.activeItems.size(); i++) {
            KartRaceEngine.WorldItem wi = engine.activeItems.get(i);
            if (!wi.active) continue;
            Matrix.setIdentityM(modelMatrix, 0);
            Matrix.translateM(modelMatrix, 0, wi.x, wi.y, wi.z);

            if (wi.explodingTimer > 0f) {
                float rad = wi.explosionRadius;
                Matrix.scaleM(modelMatrix, 0, rad, rad, rad);
                setUniforms(1.0f, 0.50f, 0.08f, 0.68f, 1.0f, 0.5f, 0f);
                sphereEffectMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
            } else if (wi.type == KartRaceEngine.ITEM_BANANA) {
                setUniforms(1f, 1f, 1f, 1f, 0.1f, 0.45f, 0.1f);
                bananaMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
            } else if (wi.type == KartRaceEngine.ITEM_BOMB) {
                float pulse = 1f + 0.10f * (float) Math.sin(animTime * 22f);
                Matrix.scaleM(modelMatrix, 0, pulse, pulse, pulse);
                setUniforms(1f, 1f, 1f, 1f, 0.05f, 0.85f, 0.35f);
                bombMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
            } else if (wi.type == KartRaceEngine.ITEM_BLUE_ORB) {
                Matrix.translateM(modelMatrix, 0, 0f, 1.1f + 0.28f * (float) Math.sin(animTime * 12f), 0f);
                Matrix.rotateM(modelMatrix, 0, animTime * 580f, 0f, 1f, 0f);
                setUniforms(1f, 1f, 1f, 0.95f, 0.55f, 0.9f, 0.4f);
                blueOrbMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
            } else {
                Matrix.rotateM(modelMatrix, 0, animTime * 520f, 0f, 1f, 0f);
                setUniforms(1f, 1f, 1f, 1f, 0.15f, 0.8f, 0.35f);
                if (wi.type == KartRaceEngine.ITEM_RED_SHELL) redShellMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
                else greenShellMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
            }
        }

        // 6. Soft Contact Shadows
        GLES20.glDepthMask(false);
        for (KartRaceEngine.Kart k : engine.karts) {
            if (k.eliminated || k.fallingTimer > 0f) continue;
            float sc = k.shrunkTimer > 0f ? 0.62f : 1.06f;
            Matrix.setIdentityM(modelMatrix, 0);
            Matrix.translateM(modelMatrix, 0, k.x, k.y, k.z);
            Matrix.scaleM(modelMatrix, 0, sc * 1.15f, 1f, sc * 0.90f);
            setUniforms(1f, 1f, 1f, 0.78f, 1.0f, 0f, 0f);
            shadowDiscMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
        }
        GLES20.glDepthMask(true);

        // 7. Smooth Clear-Coat Vehicles!
        for (KartRaceEngine.Kart k : engine.karts) {
            if (!k.eliminated) drawRacer3D(k);
        }
    }

    private void drawShowroomShowcase() {
        float px = engine.showroomX, py = engine.showroomY, pz = engine.showroomZ;
        int carIdx = engine.playerCarChoice;
        CarModels.RacerSpec spec = CarModels.SPECS[carIdx];

        Matrix.setIdentityM(modelMatrix, 0);
        Matrix.translateM(modelMatrix, 0, px, py, pz);
        Matrix.rotateM(modelMatrix, 0, animTime * 32f, 0f, 1f, 0f);
        setUniforms(1f, 1f, 1f, 1f, 0.05f, 0.75f, 0.30f);
        pedestalMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);

        Matrix.setIdentityM(modelMatrix, 0);
        Matrix.translateM(modelMatrix, 0, px, py + 0.04f, pz);
        Matrix.scaleM(modelMatrix, 0, 1.25f, 1f, 0.95f);
        setUniforms(1f, 1f, 1f, 0.75f, 1.0f, 0f, 0f);
        shadowDiscMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);

        float hoverBob = spec.hoverPod ? (0.22f + 0.09f * (float) Math.sin(animTime * 4f)) : 0.04f;
        Matrix.setIdentityM(modelMatrix, 0);
        Matrix.translateM(modelMatrix, 0, px, py + hoverBob, pz);
        Matrix.rotateM(modelMatrix, 0, animTime * 32f, 0f, 1f, 0f);
        // Glossy automotive clear-coat reflection = 0.48!
        setUniforms(1f, 1f, 1f, 1f, 0f, 0.95f, 0.48f);
        carMeshes[carIdx].draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);

        drawWheels(px, py + hoverBob, pz, -(float) Math.toRadians(animTime * 32f),
                0f, 1f, (float) Math.sin(animTime * 1.8f) * 0.32f, animTime * 100f, spec, 1f, 1f, 1f);
    }

    private void drawRacer3D(KartRaceEngine.Kart k) {
        CarModels.RacerSpec spec = CarModels.SPECS[k.modelIdx];
        float scale = k.shrunkTimer > 0f ? 0.58f : 1.0f;
        float visualYaw = k.yaw + k.driftVisualSlip + k.spinoutAngle;
        float hoverExtra = spec.hoverPod ? (0.22f + 0.08f * (float) Math.sin(animTime * 6f + k.id)) : 0f;

        float tr = 1f, tg = 1f, tb = 1f, unlit = 0f;
        if (k.starTimer > 0f) {
            float h = (animTime * 6.5f) % 3f;
            tr = h < 1f ? 1f : (h < 2f ? 0.35f : 0.45f);
            tg = h < 1f ? 0.35f : (h < 2f ? 1f : 0.45f);
            tb = h < 1f ? 0.45f : (h < 2f ? 0.35f : 1f);
            unlit = 0.55f;
        }

        float wy = k.y + k.hopOffset + hoverExtra;
        Matrix.setIdentityM(modelMatrix, 0);
        Matrix.translateM(modelMatrix, 0, k.x, wy, k.z);
        Matrix.rotateM(modelMatrix, 0, -(float) Math.toDegrees(visualYaw), 0f, 1f, 0f);
        Matrix.rotateM(modelMatrix, 0, (float) Math.toDegrees(k.pitch), 0f, 0f, 1f);
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale);

        setUniforms(tr, tg, tb, 1f, unlit, 0.92f, 0.45f);
        carMeshes[k.modelIdx].draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);

        drawWheels(k.x, wy, k.z, visualYaw, k.pitch, scale,
                k.steerInput, k.wheelSpinDeg, spec, tr, tg, tb);

        // Smooth Spherical Drift Sparks!
        if (k.drifting && k.driftStage > 0) {
            float sr = k.driftStage == 1 ? 0.0f : 1.0f;
            float sg = k.driftStage == 1 ? 0.88f : (k.driftStage == 2 ? 0.55f : 0.15f);
            float sb = k.driftStage == 1 ? 1.0f : (k.driftStage == 2 ? 0.0f : 0.88f);
            float pulse = 0.24f + 0.18f * (float) Math.abs(Math.sin(animTime * 24f));

            for (int side = -1; side <= 1; side += 2) {
                Matrix.setIdentityM(modelMatrix, 0);
                Matrix.translateM(modelMatrix, 0, k.x, k.y + 0.34f, k.z);
                Matrix.rotateM(modelMatrix, 0, -(float) Math.toDegrees(visualYaw), 0f, 1f, 0f);
                Matrix.translateM(modelMatrix, 0, -1.65f, 0f, side * 1.12f);
                Matrix.scaleM(modelMatrix, 0, pulse * (1.2f + k.driftStage * 0.25f), pulse, pulse);
                setUniforms(sr, sg, sb, 0.92f, 1.0f, 0f, 0f);
                sphereEffectMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
            }
        }

        // Smooth Conical Jet Flames
        if (k.boostTimer > 0f || k.starTimer > 0f || k.goldenTimer > 0f) {
            float len = 0.9f + 0.40f * (float) Math.sin(animTime * 40f);
            float fr = k.goldenTimer > 0f ? 1.0f : 0.15f;
            float fg = k.goldenTimer > 0f ? 0.85f : 0.85f;
            float fb = k.goldenTimer > 0f ? 0.0f : 1.0f;
            for (int side = -1; side <= 1; side += 2) {
                Matrix.setIdentityM(modelMatrix, 0);
                Matrix.translateM(modelMatrix, 0, k.x, wy, k.z);
                Matrix.rotateM(modelMatrix, 0, -(float) Math.toDegrees(visualYaw), 0f, 1f, 0f);
                Matrix.scaleM(modelMatrix, 0, scale, scale, scale);
                Matrix.translateM(modelMatrix, 0, -1.92f, 0.48f, side * 0.36f);
                Matrix.scaleM(modelMatrix, 0, len, 1f, 1f);
                setUniforms(fr, fg, fb, 0.88f, 1.0f, 0f, 0f);
                boostFlameMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
            }
        }

        if (k.shieldTimer > 0f) {
            GLES20.glDepthMask(false);
            Matrix.setIdentityM(modelMatrix, 0);
            Matrix.translateM(modelMatrix, 0, k.x, wy + 0.85f, k.z);
            Matrix.scaleM(modelMatrix, 0, 2.55f * scale, 1.80f * scale, 2.00f * scale);
            setUniforms(0.0f, 0.92f, 1.0f, 0.30f, 0.6f, 0.95f, 0.6f);
            sphereEffectMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
            GLES20.glDepthMask(true);
        }
    }

    private void drawWheels(float kx, float ky, float kz,
                            float yawRad, float pitchRad, float scale,
                            float steer, float wheelSpinDeg,
                            CarModels.RacerSpec spec,
                            float tr, float tg, float tb) {
        float ws = spec.wheelScale;
        float wy = 0.46f * ws;
        float[][] offsets = {
                {1.26f, wy, -1.08f}, {1.26f, wy, 1.08f},
                {-1.22f, wy, -1.12f}, {-1.22f, wy, 1.12f}
        };

        for (int w = 0; w < 4; w++) {
            Matrix.setIdentityM(modelMatrix, 0);
            Matrix.translateM(modelMatrix, 0, kx, ky, kz);
            Matrix.rotateM(modelMatrix, 0, -(float) Math.toDegrees(yawRad), 0f, 1f, 0f);
            Matrix.rotateM(modelMatrix, 0, (float) Math.toDegrees(pitchRad), 0f, 0f, 1f);
            Matrix.scaleM(modelMatrix, 0, scale, scale, scale);
            Matrix.translateM(modelMatrix, 0, offsets[w][0], offsets[w][1], offsets[w][2]);

            if (spec.hoverPod) {
                Matrix.rotateM(modelMatrix, 0, (w % 2 == 0) ? -22f : 22f, 1f, 0f, 0f);
                setUniforms(tr, tg, tb, 1f, 0.4f, 0.85f, 0.3f);
                hoverThrusterMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
            } else {
                if (w < 2) Matrix.rotateM(modelMatrix, 0, -steer * 24f, 0f, 1f, 0f);
                Matrix.rotateM(modelMatrix, 0, -wheelSpinDeg, 0f, 0f, 1f);
                Matrix.scaleM(modelMatrix, 0, ws, ws, ws);
                setUniforms(tr, tg, tb, 1f, 0f, 0.55f, 0.15f);
                wheelMesh.draw(aPosLoc, aNormLoc, aColLoc, aUVLoc);
            }
        }
    }

    private void setUniforms(float r, float g, float b, float a, float unlit, float specular, float coat) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0);
        GLES20.glUniformMatrix4fv(uMVPLoc, 1, false, mvpMatrix, 0);
        GLES20.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0);
        GLES20.glUniform4f(uTintLoc, r, g, b, a);
        GLES20.glUniform1f(uUnlitLoc, unlit);
        GLES20.glUniform1f(uSpecLoc, specular);
        GLES20.glUniform1f(uCoatLoc, coat);
    }

    private static int compileShader(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        return s;
    }
}
