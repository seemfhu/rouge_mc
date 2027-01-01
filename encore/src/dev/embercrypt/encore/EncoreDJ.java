package dev.embercrypt.encore;

/**
 * Stage duck. Local origin is between the soles, +Y up and +Z towards the floor crowd.
 * Each call emits opaque, axis-aligned cuboids. Dimensions are full extents in blocks.
 */
public final class EncoreDJ {
    private EncoreDJ() {}

    @FunctionalInterface
    public interface Boxes {
        void box(float x, float y, float z, float width, float height, float depth, int rgb);
    }

    private static final int BLACK = 0x0C1120, WOOL = 0x1B2232, SATIN = 0x37475E,
            FEATHER = 0xFFF6D8, WHITE = 0xFFFDF1, SHADE = 0xDBCDB4,
            GOLD = 0xFFBE46, HONEY = 0xDA782B, ICE = 0x53E4EB;
    private static final float TAU = (float) (2 * Math.PI);

    /** Beat counts continuously. Zero lift conducts, full lift throws both hands overhead. */
    public static void draw(Boxes boxes, float beat, float lift) {
        float a = (beat % 4f) * TAU;
        float raised = Math.min(1f, Math.max(0f, lift));
        float pulse = 0.5f + 0.5f * (float) Math.cos(a);
        float hit = pulse * pulse;
        float rock = (float) Math.sin(a * 0.5f - 0.42f);
        float sway = rock * (0.074f + 0.064f * raised);
        float dip = -hit * (0.11f + 0.04f * raised);
        for (int side = -1; side <= 1; side += 2) {
            float foot = side * 0.51f;
            float step = side * 0.115f;
            boxes.box(foot, 0.07f, step + 0.15f, 0.75f, 0.14f, 1.13f, BLACK);
            boxes.box(foot, 0.226f, step + 0.13f, 0.71f, 0.225f, 1.02f, WOOL);
            boxes.box(foot, 0.216f, step + 0.556f, 0.72f, 0.135f, 0.28f, SATIN);
            boxes.box(foot, 0.70f, step, 0.609f, 0.84f, 0.693f, BLACK);
            boxes.box(foot, 0.383f, step, 0.645f, 0.127f, 0.72f, SATIN);
            boxes.box(foot * 0.88f + 0.45f * sway, 1.18f + 0.5f * dip, step * 0.6f,
                      0.647f, 0.89f + dip, 0.771f, WOOL);
            arm(boxes, side, sway, dip, a, raised, rock);
        }
        jacket(boxes, sway, dip);
        head(boxes, 1.23f * sway, 1.48f * dip, -0.22f + 0.095f * hit);
    }

    private static void jacket(Boxes b, float x, float y) {
        b.box(x, 2.12f + y, 0, 1.58f, 1.64f, 0.97f, BLACK);
        b.box(x, 2.71f + y, -0.028f, 1.82f, 0.61f, 1.03f, WOOL);
        b.box(x, 1.37f + y, 0, 1.64f, 0.195f, 1.016f, WOOL);
        b.box(x, 3.04f + y, -0.1f, 0.98f, 0.4f, 0.89f, SHADE);
        // Inset shirt and stepped tuxedo lapels.
        for (int row = 0; row < 4; row++) {
            float w = 0.8f - row * 0.2f;
            float h = 2.94f + y - row * 0.224f;
            b.box(x, h, 0.505f, w, 0.227f, 0.101f + row * 0.002f, WHITE);
            for (int side = -1; side <= 1; side += 2) {
                b.box(x + side * (0.11f + w * 0.5f), h, 0.53f,
                      0.243f, 0.226f, 0.143f - row * 0.006f, SATIN);
            }
        }
        b.box(x, 2.692f + y, 0.604f, 0.656f, 0.261f, 0.136f, BLACK);
        b.box(x, 2.693f + y, 0.682f, 0.202f, 0.204f, 0.104f, GOLD);
        b.box(x + 0.543f, 2.42f + y, 0.59f, 0.105f, 0.296f, 0.088f, GOLD);
        b.box(x + 0.648f, 2.448f + y, 0.591f, 0.077f, 0.157f, 0.09f, GOLD);
        b.box(x - 0.558f, 2.27f + y, 0.508f, 0.274f, 0.105f, 0.09f, ICE);
        for (int row = 0; row < 2; row++) {
            b.box(x, 1.985f + y - 0.327f * row, 0.5f, 0.114f, 0.12f, 0.075f, GOLD);
        }
    }

    private static void head(Boxes b, float x, float y, float z) {
        b.box(x, 4.027f + y, z, 2.096f, 1.57f, 1.514f, FEATHER);
        b.box(x, 3.322f + y, z, 1.79f, 0.295f, 1.379f, SHADE);
        b.box(x, 4.782f + y, z, 1.877f, 0.21f, 1.307f, WHITE);
        // Split orange bill, dark mouth and two inset nostrils.
        b.box(x, 3.501f + y, z + 1.021f, 1.17f, 0.164f, 0.69f, 0xF58227);
        b.box(x, 3.6f + y, z + 1.051f, 1.226f, 0.071f, 0.709f, 0x8D3920);
        b.box(x, 3.721f + y, z + 1.083f, 1.38f, 0.182f, 0.802f, 0xFF9E2F);
        b.box(x, 3.808f + y, z + 0.994f, 1.064f, 0.103f, 0.509f, GOLD);
        b.box(x, 4.437f + y, z + 0.804f, 2.247f, 0.194f, 0.194f, BLACK);
        // Headband over the crown.
        b.box(x, 4.923f + y, z - 0.094f, 2.077f, 0.194f, 0.415f, BLACK);
        b.box(x, 5.022f + y, z - 0.094f, 1.961f, 0.035f, 0.123f, GOLD);
        for (int side = -1; side <= 1; side += 2) {
            b.box(x + 0.306f * side, y + 3.852f, z + 1.108f, 0.113f, 0.035f, 0.137f, HONEY);
            // Sunglasses with stepped corners and a diagonal glint in each lens.
            float lens = x + side * 0.546f;
            b.box(lens, 4.266f + y, z + 0.822f, 0.915f, 0.414f, 0.239f, 0x060A11);
            b.box(lens, 4.081f + y, z + 0.812f, 0.736f, 0.196f, 0.222f, 0x060A11);
            b.box(lens - 0.185f, 4.351f + y, z + 0.948f, 0.17f, 0.115f, 0.025f, ICE);
            b.box(lens - 0.069f, 4.246f + y, z + 0.949f, 0.115f, 0.107f, 0.027f, SATIN);
            b.box(x + side * 1.056f, 4.443f + y, z + 0.479f, 0.109f, 0.149f, 0.722f, BLACK);
            // Ear pads with brass rings and a cyan level meter.
            b.box(x + side * 1.055f, 4.71f + y, z - 0.095f, 0.184f, 0.494f, 0.38f, WOOL);
            b.box(x + side * 1.128f, 4.188f + y, z - 0.061f, 0.298f, 1.005f, 0.928f, BLACK);
            b.box(x + side * 1.297f, 4.196f + y, z - 0.062f, 0.171f, 0.897f, 0.833f, GOLD);
            b.box(x + side * 1.391f, 4.196f + y, z - 0.062f, 0.126f, 0.723f, 0.697f, WOOL);
            for (int i = -1; i <= 1; i++) {
                b.box(x + side * 1.451f, 4.182f + y, z - 0.062f + 0.144f * i,
                      0.045f, i == 0 ? 0.467f : 0.248f, 0.082f, ICE);
            }
        }
    }

    private static void arm(Boxes b, int side, float x, float dip, float a, float up, float rock) {
        // The lead hand drops on each beat. The other answers on the offbeat.
        float tap = side * (float) Math.cos(a - 0.15f);
        float arc = 4 * up * (1 - up);
        float shoulderX = x + 0.824f * side;
        float shoulderY = 2.707f + dip;
        float elbowX = x + side * (1.896f + 0.332f * up + 0.19f * arc);
        float elbowY = shoulderY + mix(-0.765f + 0.224f * tap, 1.113f + 0.092f * side * rock, up);
        float elbowZ = mix(0.383f, -0.054f, up);
        float handX = x + side * (mix(1.51f - 0.22f * tap, 2.664f, up) + 0.976f * arc)
                      + rock * up * 0.303f;
        float handY = 1.2f * dip + mix(2.356f + 0.759f * tap,
                           5.571f + 0.148f * side * rock + 0.082f * (float) Math.sin(a), up);
        float handZ = mix(1.531f - 0.059f * tap, -0.046f, up);
        for (int i = 0; i < 6; i++) {
            float t = i * 0.2f;
            float r = 0.735f - 0.104f * t;
            b.box(mix(shoulderX, elbowX, t), mix(shoulderY, elbowY, t), t * elbowZ, r, r, r,
                  i == 0 ? SATIN : WOOL);
        }
        for (int i = 1; i <= 6; i++) {
            float t = i * 0.126f;
            float r = 0.62f - 0.01f * i;
            b.box(mix(elbowX, handX, t), mix(elbowY, handY, t), mix(elbowZ, handZ, t),
                  r, r, r, i == 6 ? GOLD : i == 5 ? SATIN : BLACK);
        }
        b.box(handX, handY, handZ, 0.652f, 0.641f, 0.634f, FEATHER);
        b.box(handX - side * 0.263f, handY - 0.069f, handZ + 0.258f, 0.269f, 0.315f, 0.254f, WHITE);
        // Two folded knuckles fan out into a victory sign as the arm rises.
        for (int finger = -1; finger <= 1; finger += 2) {
            b.box(handX + finger * 0.132f, handY + 0.235f + up * 0.137f, handZ + 0.027f,
                  0.226f, 0.253f + up * 0.104f, 0.339f, FEATHER);
            b.box(handX + finger * (0.132f + 0.096f * up), handY + 0.272f + up * 0.347f,
                  handZ + 0.023f, 0.218f, 0.216f + up * 0.056f, 0.313f, WHITE);
        }
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
