package com.willian.superkart3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Multi-Batch High-Resolution Smooth 3D Landscapes & Spline Circuits!
 * Replaces low-poly pyramids/boxes with continuous smooth-normal rolling 3D hills,
 * smooth curved palm trunks, rounded canopies, and dedicated 512x512 GL_REPEAT textures!
 */
public class Track3D {

    public static final int N = 420;

    public static final int THEME_TROPICAL = 0;
    public static final int THEME_LAVA = 1;
    public static final int THEME_RAINBOW = 2;

    public final int id;
    public final int theme;
    public final String cupName;
    public final String trackName;
    public final String description;
    public final float halfWidth;
    public final int skyZenithColor;
    public final int skyHorizonColor;
    public final int fogColor;

    public final float[] cx = new float[N];
    public final float[] cy = new float[N];
    public final float[] cz = new float[N];
    public final float[] fx = new float[N];
    public final float[] fy = new float[N];
    public final float[] fz = new float[N];
    public final float[] rx = new float[N];
    public final float[] rz = new float[N];
    public final float[] cumDist = new float[N + 1];
    public final boolean[] hasWall = new boolean[N];
    public final boolean[] isBoostPad = new boolean[N];
    public final float[] curvature = new float[N];

    public float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
    public float minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;

    public static class ItemBoxSpawn {
        public final float x, y, z;
        public float respawnTimer = 0f;
        public ItemBoxSpawn(float x, float y, float z) { this.x = x; this.y = y; this.z = z; }
    }

    public static class WorldMeshes {
        public MeshBuilder.Mesh sky;
        public MeshBuilder.Mesh liquid;   // Ocean / Lava
        public MeshBuilder.Mesh terrain;  // Smooth Rolling 3D Hills!
        public MeshBuilder.Mesh road;     // Continuous GL_REPEAT Asphalt / Rainbow Glass
        public MeshBuilder.Mesh checker;  // Start/Finish line
        public MeshBuilder.Mesh boostPads;// Glowing boost arrows
        public MeshBuilder.Mesh props;    // Smooth trees, curbs, bridges, lighthouse, boats, portals
    }

    public final List<ItemBoxSpawn> itemBoxes = new ArrayList<>();

    public static class SampleHit {
        public int index;
        public float lateral;
        public float roadY;
        public float slopePitch;
        public float yaw;
    }

    private static final int[] RAINBOW_PALETTE = {
            0xFFFF2E55, 0xFFFF8A00, 0xFFFFE600, 0xFF00E676,
            0xFF00E5FF, 0xFF3D5AFE, 0xFFD500F9
    };

    public static Track3D[] createAllTracks() {
        return new Track3D[]{
                new Track3D(
                        0, THEME_TROPICAL,
                        "COPA ESMERALDA",
                        "BAÍA TROPICAL 3D",
                        "Colinas verdes suaves, mar cristalino, farol, barcos, palmeiras curvas e pontes!",
                        13.0f, 0xFF0D47A1, 0xFF81D4FA, 0xFF8BE0FF,
                        new float[][]{
                                {0, 2, 0}, {110, 3, 0}, {195, 11, 40}, {225, 18, 125},
                                {180, 9, 210}, {95, 3, 225}, {35, 12, 165}, {-35, 16, 205},
                                {-125, 6, 195}, {-175, 2, 115}, {-145, 8, 25}, {-75, 2, -5}
                        }
                ),
                new Track3D(
                        1, THEME_LAVA,
                        "COPA MAGMA",
                        "FORTALEZA DO VULCÃO",
                        "Montanhas vulcânicas arredondadas, lua rubra, braseiros acesos e rio de magma!",
                        12.2f, 0xFF160512, 0xFF7F1D1D, 0xFF6A1B1E,
                        new float[][]{
                                {0, 6, 0}, {115, 8, -5}, {195, 22, 35}, {185, 28, 105},
                                {95, 14, 115}, {75, 10, 175}, {170, 24, 205}, {195, 32, 275},
                                {105, 18, 315}, {-20, 8, 290}, {-95, 15, 220}, {-50, 22, 150},
                                {-130, 12, 100}, {-140, 6, 25}, {-70, 6, -2}
                        }
                ),
                new Track3D(
                        2, THEME_RAINBOW,
                        "COPA GALÁXIA",
                        "ESTRADA ARCO-ÍRIS",
                        "Pista de cristal suave no espaço com planeta gigante com anéis e portais!",
                        12.5f, 0xFF040310, 0xFF1A0B42, 0xFF140936,
                        new float[][]{
                                {0, 10, 0}, {125, 14, 0}, {215, 32, 35}, {245, 42, 115},
                                {185, 26, 165}, {130, 18, 130}, {85, 28, 185}, {125, 38, 255},
                                {65, 22, 305}, {-35, 12, 280}, {-70, 26, 205}, {-140, 34, 215},
                                {-195, 20, 140}, {-165, 12, 45}, {-85, 10, 2}
                        }
                )
        };
    }

    private Track3D(int id, int theme, String cupName, String trackName, String description,
                    float halfWidth, int skyZenithColor, int skyHorizonColor, int fogColor, float[][] cp) {
        this.id = id;
        this.theme = theme;
        this.cupName = cupName;
        this.trackName = trackName;
        this.description = description;
        this.halfWidth = halfWidth;
        this.skyZenithColor = skyZenithColor;
        this.skyHorizonColor = skyHorizonColor;
        this.fogColor = fogColor;

        generateSpline(cp);
        populateFeatures();
    }

    private void generateSpline(float[][] cp) {
        int m = cp.length;
        for (int i = 0; i < N; i++) {
            float gt = (i / (float) N) * m;
            int seg = ((int) gt) % m;
            float t = gt - (int) gt;

            float[] p0 = cp[(seg - 1 + m) % m];
            float[] p1 = cp[seg];
            float[] p2 = cp[(seg + 1) % m];
            float[] p3 = cp[(seg + 2) % m];

            cx[i] = catmull(p0[0], p1[0], p2[0], p3[0], t);
            cy[i] = catmull(p0[1], p1[1], p2[1], p3[1], t);
            cz[i] = catmull(p0[2], p1[2], p2[2], p3[2], t);

            if (cx[i] < minX) minX = cx[i];
            if (cx[i] > maxX) maxX = cx[i];
            if (cz[i] < minZ) minZ = cz[i];
            if (cz[i] > maxZ) maxZ = cz[i];
        }

        cumDist[0] = 0f;
        for (int i = 0; i < N; i++) {
            int prev = (i - 1 + N) % N;
            int next = (i + 1) % N;
            float dx = cx[next] - cx[prev], dy = cy[next] - cy[prev], dz = cz[next] - cz[prev];
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 0.0001f) len = 1f;
            fx[i] = dx / len; fy[i] = dy / len; fz[i] = dz / len;

            float hLen = (float) Math.hypot(fx[i], fz[i]);
            if (hLen < 0.0001f) hLen = 1f;
            rx[i] = -fz[i] / hLen;
            rz[i] = fx[i] / hLen;

            float sdx = cx[next] - cx[i], sdy = cy[next] - cy[i], sdz = cz[next] - cz[i];
            cumDist[i + 1] = cumDist[i] + (float) Math.sqrt(sdx * sdx + sdy * sdy + sdz * sdz);
        }

        for (int i = 0; i < N; i++) {
            int prev = (i - 4 + N) % N;
            int next = (i + 4) % N;
            curvature[i] = fx[prev] * fz[next] - fz[prev] * fx[next];
        }
    }

    private void populateFeatures() {
        for (int i = 0; i < N; i++) {
            if (theme == THEME_RAINBOW) {
                hasWall[i] = Math.abs(curvature[i]) > 0.20f || i < 20 || i > N - 16;
            } else {
                hasWall[i] = true;
            }
        }

        int[] padSpots = {48, 132, 218, 304, 376};
        for (int s : padSpots) {
            for (int k = -2; k <= 2; k++) isBoostPad[(s + k + N) % N] = true;
        }

        int[] boxRows = {28, 98, 175, 258, 338};
        float[] lanes = {-7.4f, -2.5f, 2.5f, 7.4f};
        for (int rowIdx : boxRows) {
            for (float lane : lanes) {
                itemBoxes.add(new ItemBoxSpawn(
                        cx[rowIdx] + rx[rowIdx] * lane,
                        cy[rowIdx] + 2.0f,
                        cz[rowIdx] + rz[rowIdx] * lane));
            }
        }
    }

    public void queryClosest(float x, float z, int hintIdx, SampleHit out) {
        int best = 0;
        float bestD2 = Float.MAX_VALUE;

        if (hintIdx >= 0 && hintIdx < N) {
            for (int d = -28; d <= 28; d++) {
                int idx = (hintIdx + d + N) % N;
                float dx = x - cx[idx], dz = z - cz[idx];
                float d2 = dx * dx + dz * dz;
                if (d2 < bestD2) { bestD2 = d2; best = idx; }
            }
        }

        if (hintIdx < 0 || bestD2 > (halfWidth * 3.4f) * (halfWidth * 3.4f)) {
            for (int i = 0; i < N; i++) {
                float dx = x - cx[i], dz = z - cz[i];
                float d2 = dx * dx + dz * dz;
                if (d2 < bestD2) { bestD2 = d2; best = i; }
            }
        }

        int next = (best + 1) % N;
        float segDx = cx[next] - cx[best], segDz = cz[next] - cz[best];
        float segLenSq = Math.max(0.001f, segDx * segDx + segDz * segDz);
        float relX = x - cx[best], relZ = z - cz[best];
        float frac = Math.max(0f, Math.min(1f, (relX * segDx + relZ * segDz) / segLenSq));

        out.index = best;
        out.lateral = relX * rx[best] + relZ * rz[best];
        out.roadY = cy[best] + (cy[next] - cy[best]) * frac;
        out.slopePitch = (float) Math.asin(Math.max(-0.6f, Math.min(0.6f, fy[best])));
        out.yaw = (float) Math.atan2(fz[best], fx[best]);
    }

    public WorldMeshes buildAllMeshes() {
        WorldMeshes wm = new WorldMeshes();
        wm.sky = buildSkyDomeMesh();

        MeshBuilder roadMb = new MeshBuilder(6000);
        MeshBuilder checkMb = new MeshBuilder(120);
        MeshBuilder boostMb = new MeshBuilder(600);
        MeshBuilder propsMb = new MeshBuilder(24000);
        MeshBuilder liqMb = new MeshBuilder(600);
        MeshBuilder terrMb = new MeshBuilder(12000);

        // 1. Liquid plane (Ocean or Lava)
        if (theme != THEME_RAINBOW) {
            liqMb.addQuadUV(-800, -7f, -800, 0f, 0f,
                            -800, -7f,  800, 0f, 24f,
                             800, -7f,  800, 24f, 24f,
                             800, -7f, -800, 24f, 0f,
                            0f, 1f, 0f, 1f, 1f, 1f, 1f);
        }
        wm.liquid = liqMb.build();

        // 2. Smooth Continuous Rolling 3D Terrain & Rounded Horizon Hills!
        if (theme != THEME_RAINBOW) {
            buildSmoothRollingTerrain(terrMb);
        }
        wm.terrain = terrMb.build();

        // 3. Continuous UV-mapped Road + Curbs + Guardrails
        float curbW = 1.65f;
        for (int i = 0; i < N; i++) {
            int j = (i + 1) % N;
            float v0 = cumDist[i] * 0.055f;
            float v1 = cumDist[i + 1] * 0.055f;

            float lx0 = cx[i] - rx[i] * halfWidth, lz0 = cz[i] - rz[i] * halfWidth, y0 = cy[i];
            float rx0 = cx[i] + rx[i] * halfWidth, rz0_ = cz[i] + rz[i] * halfWidth;
            float lx1 = cx[j] - rx[j] * halfWidth, lz1 = cz[j] - rz[j] * halfWidth, y1 = cy[j];
            float rx1 = cx[j] + rx[j] * halfWidth, rz1_ = cz[j] + rz[j] * halfWidth;

            if (i < 3) {
                checkMb.addQuadUV(lx0, y0 + 0.03f, lz0, 0f, i / 3f,
                                  lx1, y1 + 0.03f, lz1, 0f, (i + 1) / 3f,
                                  rx1, y1 + 0.03f, rz1_, 1f, (i + 1) / 3f,
                                  rx0, y0 + 0.03f, rz0_, 1f, i / 3f,
                                  0f, 1f, 0f, 1f, 1f, 1f, 1f);
            } else if (isBoostPad[i]) {
                boostMb.addQuadUV(lx0, y0 + 0.04f, lz0, 0f, v0 * 0.6f,
                                  lx1, y1 + 0.04f, lz1, 0f, v1 * 0.6f,
                                  rx1, y1 + 0.04f, rz1_, 1f, v1 * 0.6f,
                                  rx0, y0 + 0.04f, rz0_, 1f, v0 * 0.6f,
                                  0f, 1f, 0f, 1f, 1f, 1f, 1f);
            } else {
                float alpha = theme == THEME_RAINBOW ? 0.94f : 1.0f;
                roadMb.addQuadUV(lx0, y0, lz0, 0f, v0,
                                 lx1, y1, lz1, 0f, v1,
                                 rx1, y1, rz1_, 1f, v1,
                                 rx0, y0, rz0_, 1f, v0,
                                 0f, 1f, 0f, 1f, 1f, 1f, alpha);
            }

            // Smooth rounded Curbs & Guardrail Barriers
            boolean alt = ((i / 2) % 2) == 0;
            float cr = 1f, cg = alt ? 0.20f : 0.96f, cb = alt ? 0.24f : 0.96f;
            if (theme == THEME_LAVA) { cg = alt ? 0.60f : 0.16f; cb = 0.06f; }
            if (theme == THEME_RAINBOW) { cg = alt ? 0.88f : 1f; cb = alt ? 0.22f : 1f; }

            float clx0 = lx0 - rx[i] * curbW, clz0 = lz0 - rz[i] * curbW;
            float clx1 = lx1 - rx[j] * curbW, clz1 = lz1 - rz[j] * curbW;
            float crx0 = rx0 + rx[i] * curbW, crz0 = rz0_ + rz[i] * curbW;
            float crx1 = rx1 + rx[j] * curbW, crz1 = rz1_ + rz[j] * curbW;

            propsMb.addQuadUV(clx0, y0 + 0.14f, clz0, 0, 0, clx1, y1 + 0.14f, clz1, 0, 1,
                              lx1, y1 + 0.14f, lz1, 1, 1, lx0, y0 + 0.14f, lz0, 1, 0,
                              0f, 1f, 0f, cr, cg, cb, 1f);
            propsMb.addQuadUV(rx0, y0 + 0.14f, rz0_, 0, 0, rx1, y1 + 0.14f, rz1_, 0, 1,
                              crx1, y1 + 0.14f, crz1, 1, 1, crx0, y0 + 0.14f, crz0, 1, 0,
                              0f, 1f, 0f, cr, cg, cb, 1f);

            if (hasWall[i]) {
                float wallH = 1.25f;
                propsMb.addQuadUV(clx0, y0, clz0, 0, 0, clx0, y0 + wallH, clz0, 0, 1,
                                  clx1, y1 + wallH, clz1, 1, 1, clx1, y1, clz1, 1, 0,
                                  rx[i], 0.2f, rz[i], cr, cg, cb, 1f);
                propsMb.addQuadUV(crx1, y1, crz1, 0, 0, crx1, y1 + wallH, crz1, 0, 1,
                                  crx0, y0 + wallH, crz0, 1, 1, crx0, y0, crz0, 1, 0,
                                  -rx[i], 0.2f, -rz[i], cr, cg, cb, 1f);
            }

            if (theme != THEME_RAINBOW && (i % 18 == 0) && y0 > 5.0f) {
                float pH = y0 + 8.5f;
                propsMb.addSmoothCylinderY(cx[i] - rx[i] * (halfWidth * 0.6f), -8f,
                        cz[i] - rz[i] * (halfWidth * 0.6f), 1.3f, 1.1f, pH, 14, 0xFF8C96A6);
                propsMb.addSmoothCylinderY(cx[i] + rx[i] * (halfWidth * 0.6f), -8f,
                        cz[i] + rz[i] * (halfWidth * 0.6f), 1.3f, 1.1f, pH, 14, 0xFF8C96A6);
            }
        }

        buildSmoothGantryArch(propsMb, 0, 0xFFFFD600, 0xFFFF2E55);
        buildSmoothGantryArch(propsMb, N / 2, 0xFF00E5FF, 0xFF651FFF);
        populateSmoothProps(propsMb);

        wm.road = roadMb.build();
        wm.checker = checkMb.build();
        wm.boostPads = boostMb.build();
        wm.props = propsMb.build();
        return wm;
    }

    private void buildSmoothRollingTerrain(MeshBuilder mb) {
        int grid = 34;
        float xStart = minX - 240f, xEnd = maxX + 240f;
        float zStart = minZ - 240f, zEnd = maxZ + 240f;
        float dx = (xEnd - xStart) / grid;
        float dz = (zEnd - zStart) / grid;

        float[][] h = new float[grid + 1][grid + 1];
        for (int ix = 0; ix <= grid; ix++) {
            float wx = xStart + ix * dx;
            for (int iz = 0; iz <= grid; iz++) {
                float wz = zStart + iz * dz;
                h[ix][iz] = sampleTerrainHeight(wx, wz);
            }
        }

        float[][][] nrm = new float[grid + 1][grid + 1][3];
        for (int ix = 0; ix <= grid; ix++) {
            for (int iz = 0; iz <= grid; iz++) {
                float hl = h[Math.max(0, ix - 1)][iz];
                float hr = h[Math.min(grid, ix + 1)][iz];
                float hd = h[ix][Math.max(0, iz - 1)];
                float hu = h[ix][Math.min(grid, iz + 1)];
                float nx = (hl - hr) / (2f * dx);
                float ny = 1f;
                float nz = (hd - hu) / (2f * dz);
                float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                nrm[ix][iz][0] = nx / len;
                nrm[ix][iz][1] = ny / len;
                nrm[ix][iz][2] = nz / len;
            }
        }

        float tr = theme == THEME_LAVA ? 0.36f : 1.0f;
        float tg = theme == THEME_LAVA ? 0.22f : 1.0f;
        float tb = theme == THEME_LAVA ? 0.26f : 1.0f;

        for (int ix = 0; ix < grid; ix++) {
            for (int iz = 0; iz < grid; iz++) {
                float x0 = xStart + ix * dx, x1 = x0 + dx;
                float z0 = zStart + iz * dz, z1 = z0 + dz;
                float u0 = ix * 0.5f, u1 = (ix + 1) * 0.5f;
                float v0 = iz * 0.5f, v1 = (iz + 1) * 0.5f;

                mb.addVertex(x0, h[ix][iz], z0, nrm[ix][iz][0], nrm[ix][iz][1], nrm[ix][iz][2], tr, tg, tb, 1f, u0, v0);
                mb.addVertex(x0, h[ix][iz + 1], z1, nrm[ix][iz + 1][0], nrm[ix][iz + 1][1], nrm[ix][iz + 1][2], tr, tg, tb, 1f, u0, v1);
                mb.addVertex(x1, h[ix + 1][iz + 1], z1, nrm[ix + 1][iz + 1][0], nrm[ix + 1][iz + 1][1], nrm[ix + 1][iz + 1][2], tr, tg, tb, 1f, u1, v1);

                mb.addVertex(x0, h[ix][iz], z0, nrm[ix][iz][0], nrm[ix][iz][1], nrm[ix][iz][2], tr, tg, tb, 1f, u0, v0);
                mb.addVertex(x1, h[ix + 1][iz + 1], z1, nrm[ix + 1][iz + 1][0], nrm[ix + 1][iz + 1][1], nrm[ix + 1][iz + 1][2], tr, tg, tb, 1f, u1, v1);
                mb.addVertex(x1, h[ix + 1][iz], z0, nrm[ix + 1][iz][0], nrm[ix + 1][iz][1], nrm[ix + 1][iz][2], tr, tg, tb, 1f, u1, v0);
            }
        }
    }

    private float sampleTerrainHeight(float wx, float wz) {
        // Keep terrain safely dipped beneath road trackbed, rising into lush smooth hills away from road!
        float minDistSq = Float.MAX_VALUE;
        for (int i = 0; i < N; i += 4) {
            float dx = wx - cx[i], dz = wz - cz[i];
            float d2 = dx * dx + dz * dz;
            if (d2 < minDistSq) minDistSq = d2;
        }
        float dist = (float) Math.sqrt(minDistSq);
        if (dist < halfWidth + 14f) {
            return theme == THEME_LAVA ? -12f : -2.6f;
        }
        float hillBlend = Math.min(1f, (dist - (halfWidth + 14f)) / 85f);
        float waves = (float) (Math.sin(wx * 0.022) * Math.cos(wz * 0.022) * 26.0
                + Math.sin(wx * 0.048 + 1.3) * 11.0);
        float base = theme == THEME_LAVA ? -9f : -2.2f;
        return base + Math.max(-4f, waves + 14f) * hillBlend * hillBlend;
    }

    private MeshBuilder.Mesh buildSkyDomeMesh() {
        MeshBuilder mb = new MeshBuilder(2400);
        float zr = ((skyZenithColor >>> 16) & 0xFF) / 255f;
        float zg = ((skyZenithColor >>> 8) & 0xFF) / 255f;
        float zb = (skyZenithColor & 0xFF) / 255f;
        float hr = ((skyHorizonColor >>> 16) & 0xFF) / 255f;
        float hg = ((skyHorizonColor >>> 8) & 0xFF) / 255f;
        float hb = (skyHorizonColor & 0xFF) / 255f;

        float rad = 450f;
        int sectors = 32;
        for (int s = 0; s < sectors; s++) {
            double a0 = 2.0 * Math.PI * s / sectors;
            double a1 = 2.0 * Math.PI * (s + 1) / sectors;
            float x0 = (float) Math.cos(a0) * rad, z0 = (float) Math.sin(a0) * rad;
            float x1 = (float) Math.cos(a1) * rad, z1 = (float) Math.sin(a1) * rad;

            mb.addVertex(0f, 260f, 0f, 0, -1, 0, zr, zg, zb, 1f, 0.5f, 0.5f);
            mb.addVertex(x0 * 0.85f, 90f, z0 * 0.85f, 0, -1, 0, (zr + hr) * 0.5f, (zg + hg) * 0.5f, (zb + hb) * 0.5f, 1f, 0.5f, 0.5f);
            mb.addVertex(x1 * 0.85f, 90f, z1 * 0.85f, 0, -1, 0, (zr + hr) * 0.5f, (zg + hg) * 0.5f, (zb + hb) * 0.5f, 1f, 0.5f, 0.5f);

            mb.addVertex(x0 * 0.85f, 90f, z0 * 0.85f, 0, -1, 0, (zr + hr) * 0.5f, (zg + hg) * 0.5f, (zb + hb) * 0.5f, 1f, 0.5f, 0.5f);
            mb.addVertex(x0, -55f, z0, 0, -1, 0, hr, hg, hb, 1f, 0.5f, 0.5f);
            mb.addVertex(x1, -55f, z1, 0, -1, 0, hr, hg, hb, 1f, 0.5f, 0.5f);

            mb.addVertex(x0 * 0.85f, 90f, z0 * 0.85f, 0, -1, 0, (zr + hr) * 0.5f, (zg + hg) * 0.5f, (zb + hb) * 0.5f, 1f, 0.5f, 0.5f);
            mb.addVertex(x1, -55f, z1, 0, -1, 0, hr, hg, hb, 1f, 0.5f, 0.5f);
            mb.addVertex(x1 * 0.85f, 90f, z1 * 0.85f, 0, -1, 0, (zr + hr) * 0.5f, (zg + hg) * 0.5f, (zb + hb) * 0.5f, 1f, 0.5f, 0.5f);
        }

        if (theme == THEME_TROPICAL) {
            // Ultra-round 24x32 Sun + Soft Rounded Clouds!
            mb.addSmoothEllipsoid(230f, 155f, 185f, 26f, 26f, 26f, 20, 28, 0xFFFFF9C4);
            for (int c = 0; c < 10; c++) {
                double ang = c * Math.PI * 2.0 / 10.0;
                float cxp = (float) Math.cos(ang) * 310f;
                float czp = (float) Math.sin(ang) * 310f;
                float cyp = 82f + (c % 3) * 16f;
                mb.addSmoothEllipsoid(cxp, cyp, czp, 26f, 11f, 18f, 14, 18, 0xFFFFFFFF);
                mb.addSmoothEllipsoid(cxp + 18f, cyp - 3f, czp + 8f, 18f, 9f, 14f, 12, 16, 0xFFF4FAFF);
            }
        } else if (theme == THEME_LAVA) {
            mb.addSmoothEllipsoid(210f, 145f, 220f, 34f, 34f, 34f, 20, 28, 0xFFFF5252);
        } else {
            float px = 195f, py = 130f, pz = 215f;
            mb.addSmoothEllipsoid(px, py, pz, 38f, 38f, 38f, 22, 30, 0xFF9C27B0);
            for (int s = 0; s < 32; s++) {
                double a0 = 2.0 * Math.PI * s / 32.0;
                double a1 = 2.0 * Math.PI * (s + 1) / 32.0;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                mb.addQuadUV(px + c0 * 52f, py + c0 * 12f, pz + s0 * 52f, 0, 0,
                             px + c0 * 78f, py + c0 * 18f, pz + s0 * 78f, 0, 1,
                             px + c1 * 78f, py + c1 * 18f, pz + s1 * 78f, 1, 1,
                             px + c1 * 52f, py + c1 * 12f, pz + s1 * 52f, 1, 0,
                             0, 1, 0, 0f, 0.92f, 1f, 0.72f);
            }
        }
        return mb.build();
    }

    private void populateSmoothProps(MeshBuilder mb) {
        if (theme == THEME_TROPICAL) {
            // Smooth Striped Lighthouse
            float lx = maxX + 68f, lz = minZ + 35f;
            mb.addSmoothCylinderY(lx, -3f, lz, 7.2f, 6.0f, 10f, 20, 0xFFFF2E4C);
            mb.addSmoothCylinderY(lx, 7f, lz, 6.0f, 4.8f, 10f, 20, 0xFFFFFFFF);
            mb.addSmoothCylinderY(lx, 17f, lz, 4.8f, 3.8f, 10f, 20, 0xFFFF2E4C);
            mb.addSmoothCylinderY(lx, 27f, lz, 3.6f, 3.6f, 5f, 20, 0xFFFFF59D);
            mb.addSmoothCylinderY(lx, 32f, lz, 4.8f, 0.1f, 5.5f, 20, 0xFFD50000);
        }

        int seed = 445566 + id * 9973;
        for (int i = 6; i < N - 6; i += 8) {
            seed = seed * 1103515245 + 12345;
            float side = ((seed & 0x100) != 0) ? 1f : -1f;
            float dist = halfWidth + 13f + ((seed >>> 10) & 0x23);
            float sx = cx[i] + rx[i] * side * dist;
            float sz = cz[i] + rz[i] * side * dist;

            boolean clear = true;
            for (int k = 0; k < N; k += 5) {
                float dx = sx - cx[k], dz = sz - cz[k];
                if (dx * dx + dz * dz < (halfWidth + 10f) * (halfWidth + 10f)) {
                    clear = false; break;
                }
            }
            if (!clear) continue;

            float groundY = (theme == THEME_RAINBOW) ? cy[i] : sampleTerrainHeight(sx, sz);

            if (theme == THEME_TROPICAL) {
                addSmoothPalmOrLushTree(mb, sx, groundY - 0.3f, sz, (i % 5) * 0.4f);
            } else if (theme == THEME_LAVA) {
                // Smooth volcanic basalt column + glowing magma crystal dome
                mb.addSmoothCylinderY(sx, groundY - 2f, sz, 5.5f, 1.8f, 18f + (i % 10), 14, 0xFF3A242B);
                mb.addSmoothEllipsoid(sx, groundY + 16f + (i % 10), sz, 2.2f, 3.2f, 2.2f, 12, 16, 0xFFFF6D00);
            } else {
                int col = RAINBOW_PALETTE[i % RAINBOW_PALETTE.length];
                mb.addSmoothEllipsoid(sx, cy[i], sz, 2.4f, 4.5f, 2.4f, 12, 16, col);
            }
        }
    }

    private void addSmoothPalmOrLushTree(MeshBuilder mb, float x, float baseY, float z, float lean) {
        // Smooth 14-sided curved trunk + lush rounded organic leaf clusters (zero pointy polygons!)
        float tx = x, ty = baseY, tz = z;
        for (int s = 0; s < 4; s++) {
            float nx = tx + (float) Math.cos(lean) * 0.55f;
            float nz = tz + (float) Math.sin(lean) * 0.55f;
            mb.addSmoothCylinderY((tx + nx) * 0.5f, ty, (tz + nz) * 0.5f,
                    0.90f - s * 0.12f, 0.78f - s * 0.12f, 3.1f, 14, 0xFF8D5524);
            tx = nx; tz = nz; ty += 3.0f;
        }
        // Soft rounded canopy foliage crown!
        mb.addSmoothEllipsoid(tx, ty + 1.2f, tz, 4.6f, 2.2f, 4.6f, 12, 16, 0xFF26B848);
        mb.addSmoothEllipsoid(tx + 2.2f, ty + 0.4f, tz + 1.2f, 3.2f, 1.6f, 3.2f, 10, 14, 0xFF32CC56);
        mb.addSmoothEllipsoid(tx - 2.0f, ty + 0.3f, tz - 1.4f, 3.2f, 1.6f, 3.2f, 10, 14, 0xFF1F9E3D);
    }

    private void buildSmoothGantryArch(MeshBuilder mb, int idx, int pillarCol, int bannerCol) {
        float lx = cx[idx] - rx[idx] * (halfWidth + 1.9f);
        float lz = cz[idx] - rz[idx] * (halfWidth + 1.9f);
        float rxp = cx[idx] + rx[idx] * (halfWidth + 1.9f);
        float rzp = cz[idx] + rz[idx] * (halfWidth + 1.9f);
        float y = cy[idx];
        float h = 11.2f;

        mb.addSmoothCylinderY(lx, y, lz, 1.05f, 0.85f, h, 18, pillarCol);
        mb.addSmoothCylinderY(rxp, y, rzp, 1.05f, 0.85f, h, 18, pillarCol);
        mb.addSmoothEllipsoid((lx + rxp) * 0.5f, y + h + 0.6f, (lz + rzp) * 0.5f,
                halfWidth + 2.5f, 1.4f, 1.4f, 12, 20, bannerCol);
    }

    private static float catmull(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t, t3 = t2 * t;
        return 0.5f * ((2f * p1) + (-p0 + p2) * t
                + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2
                + (-p0 + 3f * p1 - 3f * p2 + p3) * t3);
    }
}
