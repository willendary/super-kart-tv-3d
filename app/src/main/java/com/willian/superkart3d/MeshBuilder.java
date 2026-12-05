package com.willian.superkart3d;

import android.opengl.GLES20;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Arrays;

/**
 * Smooth-Shaded Curved 3D Geometry Builder for OpenGL ES 2.0!
 * Supports lofted smooth-normal organic hulls (for sleek curved race cars),
 * high-segment lathed tubes/cones/spheres with smooth vertex normals (zero faceted blocks!),
 * and continuous UV mapping.
 */
public class MeshBuilder {

    public static final int FLOATS_PER_VERT = 12;
    public static final int STRIDE_BYTES = FLOATS_PER_VERT * 4;

    private float[] data;
    private int floatCount = 0;

    public static class Mesh {
        public final FloatBuffer buffer;
        public final int vertexCount;

        public Mesh(FloatBuffer buffer, int vertexCount) {
            this.buffer = buffer;
            this.vertexCount = vertexCount;
        }

        public void draw(int posLoc, int normLoc, int colLoc, int uvLoc) {
            if (vertexCount <= 0) return;
            buffer.position(0);
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer);
            GLES20.glEnableVertexAttribArray(posLoc);

            buffer.position(3);
            GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer);
            GLES20.glEnableVertexAttribArray(normLoc);

            buffer.position(6);
            GLES20.glVertexAttribPointer(colLoc, 4, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer);
            GLES20.glEnableVertexAttribArray(colLoc);

            buffer.position(10);
            GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer);
            GLES20.glEnableVertexAttribArray(uvLoc);

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount);
        }
    }

    public MeshBuilder(int initialVertices) {
        data = new float[Math.max(128, initialVertices) * FLOATS_PER_VERT];
    }

    private void ensureCapacity(int extraVerts) {
        int needed = floatCount + extraVerts * FLOATS_PER_VERT;
        if (needed > data.length) {
            data = Arrays.copyOf(data, Math.max(needed, data.length * 2));
        }
    }

    public void addVertex(float x, float y, float z,
                          float nx, float ny, float nz,
                          float r, float g, float b, float a,
                          float u, float v) {
        ensureCapacity(1);
        int i = floatCount;
        data[i] = x;     data[i + 1] = y;  data[i + 2] = z;
        data[i + 3] = nx; data[i + 4] = ny; data[i + 5] = nz;
        data[i + 6] = r;  data[i + 7] = g;  data[i + 8] = b; data[i + 9] = a;
        data[i + 10] = u; data[i + 11] = v;
        floatCount += FLOATS_PER_VERT;
    }

    public void addQuadUV(float x1, float y1, float z1, float u1, float v1,
                          float x2, float y2, float z2, float u2, float v2,
                          float x3, float y3, float z3, float u3, float v3,
                          float x4, float y4, float z4, float u4, float v4,
                          float nx, float ny, float nz,
                          float r, float g, float b, float a) {
        ensureCapacity(6);
        addVertex(x1, y1, z1, nx, ny, nz, r, g, b, a, u1, v1);
        addVertex(x2, y2, z2, nx, ny, nz, r, g, b, a, u2, v2);
        addVertex(x3, y3, z3, nx, ny, nz, r, g, b, a, u3, v3);

        addVertex(x1, y1, z1, nx, ny, nz, r, g, b, a, u1, v1);
        addVertex(x3, y3, z3, nx, ny, nz, r, g, b, a, u3, v3);
        addVertex(x4, y4, z4, nx, ny, nz, r, g, b, a, u4, v4);
    }

    /**
     * Generates a sleek, smooth-shaded organic 3D car hull / fuselage along +X!
     * Each station s has [x, centerY, halfWidthZ, halfHeightY, superellipseExp].
     * Uses continuous smooth per-vertex normals so bodywork gleams like molded fiberglass/metal!
     */
    public void addLoftedHullX(float[][] stations, int ringVerts, int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;

        int ns = stations.length;
        float[][][] pos = new float[ns][ringVerts][3];
        float[][][] nrm = new float[ns][ringVerts][3];

        for (int s = 0; s < ns; s++) {
            float sx = stations[s][0];
            float cy = stations[s][1];
            float hw = Math.max(0.01f, stations[s][2]);
            float hh = Math.max(0.01f, stations[s][3]);
            float pExp = stations[s].length > 4 ? stations[s][4] : 0.72f;

            // Longitudinal slope for X normal component
            float prevX = stations[Math.max(0, s - 1)][0];
            float nextX = stations[Math.min(ns - 1, s + 1)][0];
            float prevR = (stations[Math.max(0, s - 1)][2] + stations[Math.max(0, s - 1)][3]) * 0.5f;
            float nextR = (stations[Math.min(ns - 1, s + 1)][2] + stations[Math.min(ns - 1, s + 1)][3]) * 0.5f;
            float dx = Math.max(0.02f, nextX - prevX);
            float slopeNx = -(nextR - prevR) / dx;

            for (int k = 0; k < ringVerts; k++) {
                double th = (2.0 * Math.PI * k) / ringVerts;
                float ct = (float) Math.cos(th);
                float st = (float) Math.sin(th);

                // Rounded superellipse cross-section (sleek curved automotive fenders & roof!)
                float py = Math.signum(st) * (float) Math.pow(Math.abs(st), pExp) * hh;
                float pz = Math.signum(ct) * (float) Math.pow(Math.abs(ct), pExp) * hw;
                // Slightly flatten underbody so bottom sits cleanly
                if (py < -hh * 0.55f) py = -hh * 0.55f + (py + hh * 0.55f) * 0.25f;

                pos[s][k][0] = sx;
                pos[s][k][1] = cy + py;
                pos[s][k][2] = pz;

                float ny = st / hh;
                float nz = ct / hw;
                float nl = (float) Math.sqrt(slopeNx * slopeNx + ny * ny + nz * nz);
                if (nl < 0.0001f) nl = 1f;
                nrm[s][k][0] = slopeNx / nl;
                nrm[s][k][1] = ny / nl;
                nrm[s][k][2] = nz / nl;
            }
        }

        for (int s = 0; s < ns - 1; s++) {
            for (int k = 0; k < ringVerts; k++) {
                int kn = (k + 1) % ringVerts;
                emitSmoothTri(pos[s][k], nrm[s][k], pos[s + 1][k], nrm[s + 1][k], pos[s + 1][kn], nrm[s + 1][kn], r, g, b, a);
                emitSmoothTri(pos[s][k], nrm[s][k], pos[s + 1][kn], nrm[s + 1][kn], pos[s][kn], nrm[s][kn], r, g, b, a);
            }
        }

        // Smooth front & rear caps
        float[] rearCenter = {stations[0][0], stations[0][1], 0f};
        float[] rearNorm = {-1f, 0f, 0f};
        float[] frontCenter = {stations[ns - 1][0], stations[ns - 1][1], 0f};
        float[] frontNorm = {1f, 0f, 0f};
        for (int k = 0; k < ringVerts; k++) {
            int kn = (k + 1) % ringVerts;
            emitSmoothTri(rearCenter, rearNorm, pos[0][kn], rearNorm, pos[0][k], rearNorm, r * 0.85f, g * 0.85f, b * 0.85f, a);
            emitSmoothTri(frontCenter, frontNorm, pos[ns - 1][k], frontNorm, pos[ns - 1][kn], frontNorm, r, g, b, a);
        }
    }

    private void emitSmoothTri(float[] p1, float[] n1, float[] p2, float[] n2, float[] p3, float[] n3,
                               float r, float g, float b, float a) {
        ensureCapacity(3);
        addVertex(p1[0], p1[1], p1[2], n1[0], n1[1], n1[2], r, g, b, a, 0.5f, 0.5f);
        addVertex(p2[0], p2[1], p2[2], n2[0], n2[1], n2[2], r, g, b, a, 0.5f, 0.5f);
        addVertex(p3[0], p3[1], p3[2], n3[0], n3[1], n3[2], r, g, b, a, 0.5f, 0.5f);
    }

    /**
     * Smooth-shaded rounded cylinder/cone along Y axis (zero hard facets!).
     */
    public void addSmoothCylinderY(float cx, float y0, float cz, float rBot, float rTop, float height,
                                   int sides, int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        float y1 = y0 + height;
        float slopeY = (rBot - rTop) / Math.max(0.01f, Math.abs(height));

        for (int i = 0; i < sides; i++) {
            double a0 = (i * Math.PI * 2.0) / sides;
            double a1 = ((i + 1) * Math.PI * 2.0) / sides;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            float nl = (float) Math.sqrt(1f + slopeY * slopeY);
            float nx0 = c0 / nl, ny0 = slopeY / nl, nz0 = s0 / nl;
            float nx1 = c1 / nl, ny1 = slopeY / nl, nz1 = s1 / nl;

            float x0b = cx + c0 * rBot, z0b = cz + s0 * rBot;
            float x0t = cx + c0 * rTop, z0t = cz + s0 * rTop;
            float x1b = cx + c1 * rBot, z1b = cz + s1 * rBot;
            float x1t = cx + c1 * rTop, z1t = cz + s1 * rTop;

            ensureCapacity(6);
            addVertex(x0b, y0, z0b, nx0, ny0, nz0, r, g, b, a, 0.5f, 0f);
            addVertex(x0t, y1, z0t, nx0, ny0, nz0, r, g, b, a, 0.5f, 1f);
            addVertex(x1t, y1, z1t, nx1, ny1, nz1, r, g, b, a, 0.5f, 1f);

            addVertex(x0b, y0, z0b, nx0, ny0, nz0, r, g, b, a, 0.5f, 0f);
            addVertex(x1t, y1, z1t, nx1, ny1, nz1, r, g, b, a, 0.5f, 1f);
            addVertex(x1b, y0, z1b, nx1, ny1, nz1, r, g, b, a, 0.5f, 0f);

            if (rTop > 0.01f) {
                addVertex(cx, y1, cz, 0f, 1f, 0f, r, g, b, a, 0.5f, 0.5f);
                addVertex(x1t, y1, z1t, 0f, 1f, 0f, r, g, b, a, 0.5f, 0.5f);
                addVertex(x0t, y1, z0t, 0f, 1f, 0f, r, g, b, a, 0.5f, 0.5f);
            }
        }
    }

    /**
     * Smooth-shaded cylinder along X axis (jet exhausts, cannon barrels, axles).
     */
    public void addSmoothCylinderX(float x0, float cy, float cz, float rBack, float rFront, float length,
                                   int sides, int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        float x1 = x0 + length;

        for (int i = 0; i < sides; i++) {
            double a0 = (i * Math.PI * 2.0) / sides;
            double a1 = ((i + 1) * Math.PI * 2.0) / sides;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            ensureCapacity(6);
            addVertex(x0, cy + s0 * rBack, cz + c0 * rBack, 0f, s0, c0, r, g, b, a, 0.5f, 0.5f);
            addVertex(x1, cy + s0 * rFront, cz + c0 * rFront, 0f, s0, c0, r, g, b, a, 0.5f, 0.5f);
            addVertex(x1, cy + s1 * rFront, cz + c1 * rFront, 0f, s1, c1, r, g, b, a, 0.5f, 0.5f);

            addVertex(x0, cy + s0 * rBack, cz + c0 * rBack, 0f, s0, c0, r, g, b, a, 0.5f, 0.5f);
            addVertex(x1, cy + s1 * rFront, cz + c1 * rFront, 0f, s1, c1, r, g, b, a, 0.5f, 0.5f);
            addVertex(x0, cy + s1 * rBack, cz + c1 * rBack, 0f, s1, c1, r, g, b, a, 0.5f, 0.5f);
        }
    }

    /**
     * High-poly 28-segment rounded-shoulder racing tire + 5-spoke alloy rim!
     */
    public void addRoundedWheelZ(float cx, float cy, float cz, float radius, float width, int sides,
                                 int tireArgb, int rimArgb) {
        float tr = ((tireArgb >>> 16) & 0xFF) / 255f;
        float tg = ((tireArgb >>> 8) & 0xFF) / 255f;
        float tb = (tireArgb & 0xFF) / 255f;
        float rr = ((rimArgb >>> 16) & 0xFF) / 255f;
        float rg = ((rimArgb >>> 8) & 0xFF) / 255f;
        float rb = (rimArgb & 0xFF) / 255f;

        float hw = width * 0.5f;
        float bevelW = hw * 0.72f;
        float sideRad = radius * 0.90f;
        float rimRad = radius * 0.62f;

        for (int i = 0; i < sides; i++) {
            double a0 = (i * Math.PI * 2.0) / sides;
            double a1 = ((i + 1) * Math.PI * 2.0) / sides;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            // Center smooth tread band
            emitWheelQuad(cx + c0 * radius, cy + s0 * radius, cz - bevelW, c0, s0, 0f,
                    cx + c1 * radius, cy + s1 * radius, cz - bevelW, c1, s1, 0f,
                    cx + c1 * radius, cy + s1 * radius, cz + bevelW, c1, s1, 0f,
                    cx + c0 * radius, cy + s0 * radius, cz + bevelW, c0, s0, 0f, tr, tg, tb);

            // Rounded outer & inner tire shoulders (eliminates boxy sharp wheel edges!)
            emitWheelQuad(cx + c0 * radius, cy + s0 * radius, cz + bevelW, c0 * 0.8f, s0 * 0.8f, 0.6f,
                    cx + c1 * radius, cy + s1 * radius, cz + bevelW, c1 * 0.8f, s1 * 0.8f, 0.6f,
                    cx + c1 * sideRad, cy + s1 * sideRad, cz + hw, c1 * 0.4f, s1 * 0.4f, 0.9f,
                    cx + c0 * sideRad, cy + s0 * sideRad, cz + hw, c0 * 0.4f, s0 * 0.4f, 0.9f, tr, tg, tb);

            emitWheelQuad(cx + c1 * radius, cy + s1 * radius, cz - bevelW, c1 * 0.8f, s1 * 0.8f, -0.6f,
                    cx + c0 * radius, cy + s0 * radius, cz - bevelW, c0 * 0.8f, s0 * 0.8f, -0.6f,
                    cx + c0 * sideRad, cy + s0 * sideRad, cz - hw, c0 * 0.4f, s0 * 0.4f, -0.9f,
                    cx + c1 * sideRad, cy + s1 * sideRad, cz - hw, c1 * 0.4f, s1 * 0.4f, -0.9f, tr, tg, tb);

            // Sidewall & Alloy Rim Disc
            addVertex(cx, cy, cz + hw, 0f, 0f, 1f, tr, tg, tb, 1f, 0.5f, 0.5f);
            addVertex(cx + c0 * sideRad, cy + s0 * sideRad, cz + hw, 0f, 0f, 1f, tr, tg, tb, 1f, 0.5f, 0.5f);
            addVertex(cx + c1 * sideRad, cy + s1 * sideRad, cz + hw, 0f, 0f, 1f, tr, tg, tb, 1f, 0.5f, 0.5f);

            addVertex(cx, cy, cz - hw, 0f, 0f, -1f, tr, tg, tb, 1f, 0.5f, 0.5f);
            addVertex(cx + c1 * sideRad, cy + s1 * sideRad, cz - hw, 0f, 0f, -1f, tr, tg, tb, 1f, 0.5f, 0.5f);
            addVertex(cx + c0 * sideRad, cy + s0 * sideRad, cz - hw, 0f, 0f, -1f, tr, tg, tb, 1f, 0.5f, 0.5f);

            // Sporty 5-spoke metallic alloy rim pattern!
            boolean spoke = (i % (Math.max(2, sides / 5))) < 2;
            float cr = spoke ? rr : rr * 0.35f;
            float cg = spoke ? rg : rg * 0.35f;
            float cb = spoke ? rb : rb * 0.40f;
            addVertex(cx, cy, cz + hw + 0.015f, 0.1f, 0.1f, 0.98f, rr, rg, rb, 1f, 0.5f, 0.5f);
            addVertex(cx + c0 * rimRad, cy + s0 * rimRad, cz + hw + 0.015f, c0 * 0.2f, s0 * 0.2f, 0.96f, cr, cg, cb, 1f, 0.5f, 0.5f);
            addVertex(cx + c1 * rimRad, cy + s1 * rimRad, cz + hw + 0.015f, c1 * 0.2f, s1 * 0.2f, 0.96f, cr, cg, cb, 1f, 0.5f, 0.5f);

            addVertex(cx, cy, cz - hw - 0.015f, 0.1f, 0.1f, -0.98f, rr, rg, rb, 1f, 0.5f, 0.5f);
            addVertex(cx + c1 * rimRad, cy + s1 * rimRad, cz - hw - 0.015f, c1 * 0.2f, s1 * 0.2f, -0.96f, cr, cg, cb, 1f, 0.5f, 0.5f);
            addVertex(cx + c0 * rimRad, cy + s0 * rimRad, cz - hw - 0.015f, c0 * 0.2f, s0 * 0.2f, -0.96f, cr, cg, cb, 1f, 0.5f, 0.5f);
        }
    }

    private void emitWheelQuad(float x1, float y1, float z1, float nx1, float ny1, float nz1,
                               float x2, float y2, float z2, float nx2, float ny2, float nz2,
                               float x3, float y3, float z3, float nx3, float ny3, float nz3,
                               float x4, float y4, float z4, float nx4, float ny4, float nz4,
                               float r, float g, float b) {
        ensureCapacity(6);
        addVertex(x1, y1, z1, nx1, ny1, nz1, r, g, b, 1f, 0.5f, 0.5f);
        addVertex(x2, y2, z2, nx2, ny2, nz2, r, g, b, 1f, 0.5f, 0.5f);
        addVertex(x3, y3, z3, nx3, ny3, nz3, r, g, b, 1f, 0.5f, 0.5f);
        addVertex(x1, y1, z1, nx1, ny1, nz1, r, g, b, 1f, 0.5f, 0.5f);
        addVertex(x3, y3, z3, nx3, ny3, nz3, r, g, b, 1f, 0.5f, 0.5f);
        addVertex(x4, y4, z4, nx4, ny4, nz4, r, g, b, 1f, 0.5f, 0.5f);
    }

    /**
     * Smooth ellipsoid / sphere (zero facets when rings >= 14, sectors >= 20!).
     */
    public void addSmoothEllipsoid(float cx, float cy, float cz, float rx, float ry, float rz,
                                   int rings, int sectors, int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;

        for (int lat = 0; lat < rings; lat++) {
            double phi0 = Math.PI * ((double) lat / rings - 0.5);
            double phi1 = Math.PI * ((double) (lat + 1) / rings - 0.5);
            float y0 = (float) Math.sin(phi0), rc0 = (float) Math.cos(phi0);
            float y1 = (float) Math.sin(phi1), rc1 = (float) Math.cos(phi1);

            for (int lon = 0; lon < sectors; lon++) {
                double th0 = 2.0 * Math.PI * lon / sectors;
                double th1 = 2.0 * Math.PI * (lon + 1) / sectors;

                float nx00 = rc0 * (float) Math.cos(th0), nz00 = rc0 * (float) Math.sin(th0);
                float nx10 = rc0 * (float) Math.cos(th1), nz10 = rc0 * (float) Math.sin(th1);
                float nx01 = rc1 * (float) Math.cos(th0), nz01 = rc1 * (float) Math.sin(th0);
                float nx11 = rc1 * (float) Math.cos(th1), nz11 = rc1 * (float) Math.sin(th1);

                ensureCapacity(6);
                addVertex(cx + nx00 * rx, cy + y0 * ry, cz + nz00 * rz, nx00, y0, nz00, r, g, b, a, 0.5f, 0.5f);
                addVertex(cx + nx10 * rx, cy + y0 * ry, cz + nz10 * rz, nx10, y0, nz10, r, g, b, a, 0.5f, 0.5f);
                addVertex(cx + nx11 * rx, cy + y1 * ry, cz + nz11 * rz, nx11, y1, nz11, r, g, b, a, 0.5f, 0.5f);

                addVertex(cx + nx00 * rx, cy + y0 * ry, cz + nz00 * rz, nx00, y0, nz00, r, g, b, a, 0.5f, 0.5f);
                addVertex(cx + nx11 * rx, cy + y1 * ry, cz + nz11 * rz, nx11, y1, nz11, r, g, b, a, 0.5f, 0.5f);
                addVertex(cx + nx01 * rx, cy + y1 * ry, cz + nz01 * rz, nx01, y1, nz01, r, g, b, a, 0.5f, 0.5f);
            }
        }
    }

    public void addSphereApprox(float cx, float cy, float cz, float radius, int rings, int sectors, int argb) {
        addSmoothEllipsoid(cx, cy, cz, radius, radius, radius, Math.max(12, rings), Math.max(18, sectors), argb);
    }

    public void addFlatDiscY(float cx, float y, float cz, float radius, int sides, int centerArgb, int edgeArgb) {
        float ca = ((centerArgb >>> 24) & 0xFF) / 255f;
        float cr = ((centerArgb >>> 16) & 0xFF) / 255f;
        float cg = ((centerArgb >>> 8) & 0xFF) / 255f;
        float cb = (centerArgb & 0xFF) / 255f;
        float ea = ((edgeArgb >>> 24) & 0xFF) / 255f;
        float er = ((edgeArgb >>> 16) & 0xFF) / 255f;
        float eg = ((edgeArgb >>> 8) & 0xFF) / 255f;
        float eb = (edgeArgb & 0xFF) / 255f;

        for (int i = 0; i < sides; i++) {
            double a0 = (i * Math.PI * 2.0) / sides;
            double a1 = ((i + 1) * Math.PI * 2.0) / sides;
            ensureCapacity(3);
            addVertex(cx, y, cz, 0f, 1f, 0f, cr, cg, cb, ca, 0.5f, 0.5f);
            addVertex(cx + (float) Math.cos(a0) * radius, y, cz + (float) Math.sin(a0) * radius, 0f, 1f, 0f, er, eg, eb, ea, 0.5f, 0.5f);
            addVertex(cx + (float) Math.cos(a1) * radius, y, cz + (float) Math.sin(a1) * radius, 0f, 1f, 0f, er, eg, eb, ea, 0.5f, 0.5f);
        }
    }

    /** Curved airfoil wing / blade (smooth normal curved top & bottom). */
    public void addCurvedWingZ(float cx, float cy, float spanZ, float chordX, float thickY, float sweepBack, int argb) {
        int segs = 10;
        float[][] stations = new float[5][5];
        stations[0] = new float[]{cx - chordX * 0.5f, cy + thickY * 0.35f, spanZ * 0.5f, thickY * 0.25f, 0.85f};
        stations[1] = new float[]{cx - chordX * 0.15f, cy + thickY * 0.15f, spanZ * 0.5f, thickY * 0.55f, 0.85f};
        stations[2] = new float[]{cx + chordX * 0.20f, cy, spanZ * 0.5f, thickY * 0.50f, 0.85f};
        stations[3] = new float[]{cx + chordX * 0.42f, cy - thickY * 0.10f, spanZ * 0.49f, thickY * 0.28f, 0.85f};
        stations[4] = new float[]{cx + chordX * 0.52f + sweepBack * 0.01f, cy - thickY * 0.15f, spanZ * 0.47f, 0.02f, 0.90f};
        addLoftedHullX(stations, segs, argb);
    }

    public Mesh build() {
        int verts = floatCount / FLOATS_PER_VERT;
        ByteBuffer bb = ByteBuffer.allocateDirect(floatCount * 4).order(ByteOrder.nativeOrder());
        FloatBuffer fb = bb.asFloatBuffer();
        fb.put(data, 0, floatCount);
        fb.position(0);
        return new Mesh(fb, verts);
    }
}
