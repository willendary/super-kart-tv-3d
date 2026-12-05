package com.willian.superkart3d;

/**
 * 6 Smooth-Sculpted Curved 3D Vehicles + 6 Smooth 3D Drivers!
 * Built with multi-station lofted superellipse fuselages, curved glass canopies,
 * airfoil wings, rounded tires, and smooth high-poly spheres/ellipsoids (ZERO boxy bricks!).
 */
public class CarModels {

    public static final int COUNT = 6;

    public static class RacerSpec {
        public final int id;
        public final String carName;
        public final String driverName;
        public final String roleTag;
        public final int primaryColor;
        public final int secondaryColor;
        public final int statSpeed;
        public final int statAccel;
        public final int statHandling;
        public final int statTurbo;
        public final float topSpeedMul;
        public final float accelMul;
        public final float turnMul;
        public final float wheelScale;
        public final boolean hoverPod;

        public RacerSpec(int id, String carName, String driverName, String roleTag,
                         int primaryColor, int secondaryColor,
                         int statSpeed, int statAccel, int statHandling, int statTurbo,
                         float topSpeedMul, float accelMul, float turnMul,
                         float wheelScale, boolean hoverPod) {
            this.id = id;
            this.carName = carName;
            this.driverName = driverName;
            this.roleTag = roleTag;
            this.primaryColor = primaryColor;
            this.secondaryColor = secondaryColor;
            this.statSpeed = statSpeed;
            this.statAccel = statAccel;
            this.statHandling = statHandling;
            this.statTurbo = statTurbo;
            this.topSpeedMul = topSpeedMul;
            this.accelMul = accelMul;
            this.turnMul = turnMul;
            this.wheelScale = wheelScale;
            this.hoverPod = hoverPod;
        }
    }

    public static final RacerSpec[] SPECS = {
            new RacerSpec(0, "CYBER VIPER GT", "KAI (Ninja Cyber)", "SUPERCARRO EQUILIBRADO",
                    0xFF00D8FF, 0xFFFF2EC4, 8, 8, 9, 8, 1.02f, 1.03f, 1.00f, 1.00f, false),
            new RacerSpec(1, "V8 MUSCLE BLITZ", "REX (Rebelde V8)", "VELOCIDADE BRUTA & PESO",
                    0xFFE61E38, 0xFFFFFFFF, 10, 7, 7, 8, 1.07f, 0.96f, 0.92f, 1.06f, false),
            new RacerSpec(2, "APEX FORMULA-X", "LUNA (Ás da F1)", "ALTA PRECISÃO & ARRANCADA",
                    0xFFFF3399, 0xFFFFFFFF, 8, 10, 10, 8, 1.00f, 1.10f, 1.05f, 0.96f, false),
            new RacerSpec(3, "TITAN 4X4 MONSTER", "BRUTUS (Viking)", "OFF-ROAD & IMPACTO PESADO",
                    0xFF24D45E, 0xFFFF9100, 9, 7, 7, 9, 1.03f, 0.98f, 0.94f, 1.35f, false),
            new RacerSpec(4, "NEBULA HOVER-POD", "NOVA (Androide)", "NAVE FLUTUANTE & SUPER TURBO",
                    0xFF7C2AE8, 0xFF00F5FF, 9, 9, 8, 10, 1.05f, 1.05f, 0.98f, 0.90f, true),
            new RacerSpec(5, "ROYAL ROADSTER", "REI GOLD (Monarca)", "CLÁSSICO REAL & MINI-TURBO",
                    0xFFFFC400, 0xFF651FFF, 8, 9, 9, 10, 1.02f, 1.05f, 1.00f, 1.02f, false)
    };

    public static MeshBuilder.Mesh buildVehicleMesh(int idx) {
        switch (idx) {
            case 0: return buildCyberViper();
            case 1: return buildMuscleV8();
            case 2: return buildFormulaApex();
            case 3: return buildMonster4x4();
            case 4: return buildPlasmaHoverPod();
            default: return buildRoyalRoadster();
        }
    }

    /** 0: Smooth Sculpted GT Supercar + Kai */
    private static MeshBuilder.Mesh buildCyberViper() {
        MeshBuilder mb = new MeshBuilder(2400);
        // Sculpted curved supercar body [x, centerY, halfWidthZ, halfHeightY, roundness]
        mb.addLoftedHullX(new float[][]{
                {-2.05f, 0.50f, 0.92f, 0.24f, 0.75f},
                {-1.45f, 0.54f, 1.06f, 0.32f, 0.72f},
                {-0.45f, 0.52f, 0.98f, 0.30f, 0.75f},
                { 0.55f, 0.50f, 1.04f, 0.30f, 0.72f},
                { 1.45f, 0.42f, 0.96f, 0.24f, 0.78f},
                { 2.08f, 0.32f, 0.78f, 0.14f, 0.85f},
                { 2.22f, 0.28f, 0.45f, 0.06f, 0.90f}
        }, 18, 0xFF00C8FF);

        // Smooth tinted aerodynamic teardrop cockpit bubble
        mb.addSmoothEllipsoid(-0.22f, 0.76f, 0f, 0.95f, 0.34f, 0.62f, 14, 20, 0xFF101828);
        // Sleek curved airfoil rear wing + twin curved pylons
        mb.addSmoothCylinderY(-1.75f, 0.62f, -0.55f, 0.08f, 0.06f, 0.56f, 10, 0xFF1C2232);
        mb.addSmoothCylinderY(-1.75f, 0.62f,  0.55f, 0.08f, 0.06f, 0.56f, 10, 0xFF1C2232);
        mb.addCurvedWingZ(-1.80f, 1.18f, 2.05f, 0.52f, 0.11f, 0.2f, 0xFFFF2EC4);
        // Twin chrome exhausts
        mb.addSmoothCylinderX(-2.18f, 0.38f, -0.34f, 0.12f, 0.12f, 0.35f, 12, 0xFFE4ECF5);
        mb.addSmoothCylinderX(-2.18f, 0.38f,  0.34f, 0.12f, 0.12f, 0.35f, 12, 0xFFE4ECF5);
        // Kai Smooth Cyber Helmet + Wrap-Around Cyan Visor
        mb.addSmoothEllipsoid(-0.18f, 1.26f, 0f, 0.42f, 0.42f, 0.40f, 16, 22, 0xFF161B29);
        mb.addSmoothEllipsoid( 0.06f, 1.27f, 0f, 0.26f, 0.14f, 0.36f, 12, 18, 0xFF00FFFF);
        return mb.build();
    }

    /** 1: Sculpted Fastback Muscle V8 + Chrome Blower + Rex */
    private static MeshBuilder.Mesh buildMuscleV8() {
        MeshBuilder mb = new MeshBuilder(2600);
        mb.addLoftedHullX(new float[][]{
                {-2.05f, 0.58f, 0.98f, 0.32f, 0.62f},
                {-1.25f, 0.62f, 1.04f, 0.36f, 0.64f},
                {-0.20f, 0.60f, 1.00f, 0.35f, 0.65f},
                { 0.95f, 0.58f, 1.02f, 0.34f, 0.64f},
                { 1.85f, 0.52f, 0.96f, 0.30f, 0.65f},
                { 2.15f, 0.46f, 0.88f, 0.24f, 0.70f}
        }, 18, 0xFFE61E38);

        // Rounded Chrome V8 Supercharger Scoop on hood!
        mb.addSmoothEllipsoid(1.05f, 0.98f, 0f, 0.46f, 0.24f, 0.38f, 12, 18, 0xFFE8EEF5);
        mb.addSmoothCylinderX(1.18f, 1.06f, -0.14f, 0.10f, 0.11f, 0.36f, 12, 0xFFFF1744);
        mb.addSmoothCylinderX(1.18f, 1.06f,  0.14f, 0.10f, 0.11f, 0.36f, 12, 0xFFFF1744);
        // Chrome side pipes & round headlights
        mb.addSmoothCylinderX(-0.95f, 0.30f, -1.04f, 0.10f, 0.10f, 1.45f, 12, 0xFFE0E8F0);
        mb.addSmoothCylinderX(-0.95f, 0.30f,  1.04f, 0.10f, 0.10f, 1.45f, 12, 0xFFE0E8F0);
        mb.addSmoothEllipsoid(2.12f, 0.52f, -0.62f, 0.10f, 0.15f, 0.15f, 10, 14, 0xFFFFF9C4);
        mb.addSmoothEllipsoid(2.12f, 0.52f,  0.62f, 0.10f, 0.15f, 0.15f, 10, 14, 0xFFFFF9C4);
        // Cockpit + Rex with curved golden-yellow Mohawk crest!
        mb.addSmoothEllipsoid(-0.35f, 0.84f, 0f, 0.85f, 0.28f, 0.65f, 12, 18, 0xFF141822);
        mb.addSmoothEllipsoid(-0.30f, 1.32f, 0f, 0.40f, 0.40f, 0.38f, 16, 22, 0xFFFFCCAA);
        mb.addSmoothEllipsoid(-0.06f, 1.34f, 0f, 0.22f, 0.12f, 0.34f, 10, 16, 0xFF11131A);
        mb.addSmoothEllipsoid(-0.32f, 1.72f, 0f, 0.36f, 0.22f, 0.08f, 12, 16, 0xFFFFEA00);
        return mb.build();
    }

    /** 2: Needle-Nose Formula 1 Single-Seater + Luna */
    private static MeshBuilder.Mesh buildFormulaApex() {
        MeshBuilder mb = new MeshBuilder(2500);
        // Sleek needle F1 monocoque
        mb.addLoftedHullX(new float[][]{
                {-1.95f, 0.48f, 0.42f, 0.24f, 0.85f},
                {-1.05f, 0.56f, 0.88f, 0.30f, 0.80f},
                { 0.05f, 0.54f, 0.82f, 0.28f, 0.82f},
                { 0.95f, 0.46f, 0.36f, 0.22f, 0.88f},
                { 1.85f, 0.36f, 0.22f, 0.15f, 0.92f},
                { 2.38f, 0.28f, 0.10f, 0.07f, 0.95f}
        }, 18, 0xFFF8FAFF);

        // Curved F1 Sidepods + Overhead Airbox
        mb.addSmoothEllipsoid(-0.35f, 0.48f, -0.72f, 0.88f, 0.24f, 0.32f, 12, 16, 0xFFFF3399);
        mb.addSmoothEllipsoid(-0.35f, 0.48f,  0.72f, 0.88f, 0.24f, 0.32f, 12, 16, 0xFFFF3399);
        mb.addSmoothEllipsoid(-0.85f, 0.96f,  0f,    0.65f, 0.32f, 0.20f, 12, 16, 0xFFFF3399);
        // Swept F1 Front & Rear Airfoil Wings
        mb.addCurvedWingZ( 2.12f, 0.22f, 2.10f, 0.48f, 0.09f, 0.3f, 0xFFFF3399);
        mb.addSmoothCylinderY(-1.85f, 0.55f, 0f, 0.10f, 0.08f, 0.72f, 10, 0xFF202430);
        mb.addCurvedWingZ(-1.90f, 1.28f, 1.92f, 0.50f, 0.11f, 0.2f, 0xFFFF3399);
        // Luna Smooth Pearl Helmet + Rounded Cat Ears + Gold Mirror Visor
        mb.addSmoothEllipsoid(-0.08f, 1.16f, 0f, 0.39f, 0.39f, 0.38f, 16, 22, 0xFFFFFFFF);
        mb.addSmoothEllipsoid( 0.15f, 1.17f, 0f, 0.24f, 0.13f, 0.33f, 10, 16, 0xFFFFD600);
        mb.addSmoothCylinderY(-0.10f, 1.44f, -0.20f, 0.13f, 0.01f, 0.26f, 12, 0xFFFF3399);
        mb.addSmoothCylinderY(-0.10f, 1.44f,  0.20f, 0.13f, 0.01f, 0.26f, 12, 0xFFFF3399);
        return mb.build();
    }

    /** 3: Rounded Baja Monster 4x4 Trophy Truck + Brutus */
    private static MeshBuilder.Mesh buildMonster4x4() {
        MeshBuilder mb = new MeshBuilder(2600);
        // High lifted curved Baja Trophy Truck shell
        mb.addLoftedHullX(new float[][]{
                {-1.85f, 0.98f, 0.92f, 0.32f, 0.72f},
                {-0.95f, 1.06f, 0.98f, 0.38f, 0.72f},
                { 0.15f, 1.04f, 0.96f, 0.36f, 0.74f},
                { 1.25f, 0.98f, 0.92f, 0.32f, 0.76f},
                { 1.98f, 0.88f, 0.78f, 0.22f, 0.82f}
        }, 18, 0xFF22CC58);

        // Tubular Rollbar + 4 Round Roof Rally Spotlights
        mb.addSmoothCylinderY(-0.62f, 1.25f, -0.68f, 0.08f, 0.08f, 0.56f, 10, 0xFF262C3A);
        mb.addSmoothCylinderY(-0.62f, 1.25f,  0.68f, 0.08f, 0.08f, 0.56f, 10, 0xFF262C3A);
        for (float lz = -0.48f; lz <= 0.49f; lz += 0.32f) {
            mb.addSmoothEllipsoid(-0.56f, 1.86f, lz, 0.10f, 0.14f, 0.14f, 10, 14, 0xFFFFF59D);
        }
        // Orange tubular front bullbar
        mb.addSmoothEllipsoid(2.02f, 0.82f, 0f, 0.14f, 0.18f, 0.82f, 10, 16, 0xFFFF9100);
        // Brutus Viking Helmet with Smooth Curved Ivory Horns!
        mb.addSmoothEllipsoid(-0.05f, 1.62f, 0f, 0.44f, 0.44f, 0.42f, 16, 22, 0xFFFFB300);
        mb.addSmoothCylinderY(-0.05f, 1.82f, -0.42f, 0.14f, 0.02f, 0.44f, 14, 0xFFFFF8E1);
        mb.addSmoothCylinderY(-0.05f, 1.82f,  0.42f, 0.14f, 0.02f, 0.44f, 14, 0xFFFFF8E1);
        return mb.build();
    }

    /** 4: Sleek Organic Anti-Gravity Sci-Fi Craft + Nova */
    private static MeshBuilder.Mesh buildPlasmaHoverPod() {
        MeshBuilder mb = new MeshBuilder(2500);
        mb.addLoftedHullX(new float[][]{
                {-1.95f, 0.66f, 0.72f, 0.28f, 0.88f},
                {-0.95f, 0.72f, 0.92f, 0.34f, 0.86f},
                { 0.25f, 0.68f, 0.78f, 0.28f, 0.88f},
                { 1.45f, 0.60f, 0.45f, 0.20f, 0.92f},
                { 2.38f, 0.52f, 0.12f, 0.08f, 0.96f}
        }, 18, 0xFF7C2AE8);

        // Swept delta hover wings + glowing cyan plasma core
        mb.addCurvedWingZ(-0.25f, 0.60f, 2.25f, 1.25f, 0.12f, 0.4f, 0xFF00E5FF);
        mb.addSmoothEllipsoid(-1.35f, 1.15f, 0f, 0.55f, 0.38f, 0.06f, 12, 16, 0xFFFF2EC4);
        // Nova Chrome Robot Dome + Glowing Antenna Orb
        mb.addSmoothEllipsoid(-0.15f, 1.22f, 0f, 0.38f, 0.38f, 0.36f, 16, 22, 0xFFE4ECF5);
        mb.addSmoothEllipsoid( 0.08f, 1.24f, 0f, 0.22f, 0.11f, 0.31f, 10, 16, 0xFF00FF99);
        mb.addSmoothCylinderY(-0.15f, 1.55f, 0f, 0.04f, 0.03f, 0.32f, 10, 0xFFE4ECF5);
        mb.addSmoothEllipsoid(-0.15f, 1.92f, 0f, 0.10f, 0.10f, 0.10f, 10, 14, 0xFFFF2EC4);
        return mb.build();
    }

    /** 5: Classic Streamlined Cigar Grand Prix Roadster + King Gold */
    private static MeshBuilder.Mesh buildRoyalRoadster() {
        MeshBuilder mb = new MeshBuilder(2500);
        // Classic 1950s/60s rounded cigar Grand Prix fuselage!
        mb.addLoftedHullX(new float[][]{
                {-2.05f, 0.58f, 0.52f, 0.26f, 0.94f},
                {-1.20f, 0.66f, 0.78f, 0.36f, 0.92f},
                { 0.00f, 0.68f, 0.82f, 0.38f, 0.92f},
                { 1.25f, 0.64f, 0.72f, 0.34f, 0.94f},
                { 2.12f, 0.56f, 0.46f, 0.26f, 0.96f},
                { 2.30f, 0.52f, 0.28f, 0.18f, 0.98f}
        }, 20, 0xFFFFC400);

        // Long Chrome Side Exhaust Pipe + Imperial Purple Nose Band
        mb.addSmoothCylinderX(-1.35f, 0.52f, 0.84f, 0.09f, 0.09f, 2.55f, 12, 0xFFFFF8E1);
        mb.addSmoothEllipsoid(1.55f, 0.65f, 0f, 0.42f, 0.36f, 0.68f, 14, 18, 0xFF651FFF);
        // King Gold Helmet + Smooth Golden Crown!
        mb.addSmoothEllipsoid(-0.22f, 1.28f, 0f, 0.40f, 0.40f, 0.38f, 16, 22, 0xFFFFFFFF);
        mb.addSmoothEllipsoid( 0.02f, 1.29f, 0f, 0.24f, 0.13f, 0.33f, 10, 16, 0xFF651FFF);
        mb.addSmoothCylinderY(-0.22f, 1.58f, 0f, 0.26f, 0.30f, 0.22f, 16, 0xFFFFD600);
        for (int p = 0; p < 5; p++) {
            double a = p * 2.0 * Math.PI / 5.0;
            mb.addSmoothCylinderY(-0.22f + (float) Math.cos(a) * 0.24f, 1.78f,
                    (float) Math.sin(a) * 0.24f, 0.08f, 0.01f, 0.20f, 10, 0xFFFFEA00);
        }
        return mb.build();
    }

    public static MeshBuilder.Mesh buildHoverThrusterMesh() {
        MeshBuilder mb = new MeshBuilder(280);
        mb.addSmoothCylinderY(0f, -0.20f, 0f, 0.44f, 0.34f, 0.34f, 18, 0xFF283048);
        mb.addFlatDiscY(0f, -0.21f, 0f, 0.41f, 18, 0xFF00FFFF, 0xFF7C2AE8);
        return mb.build();
    }

    public static MeshBuilder.Mesh buildShowroomPedestalMesh() {
        MeshBuilder mb = new MeshBuilder(420);
        // 36-segment ultra-round circular turntable!
        mb.addSmoothCylinderY(0f, -0.42f, 0f, 3.60f, 3.32f, 0.42f, 36, 0xFF1A2236);
        mb.addSmoothCylinderY(0f, -0.01f, 0f, 3.34f, 3.34f, 0.04f, 36, 0xFF00D8FF);
        return mb.build();
    }
}
