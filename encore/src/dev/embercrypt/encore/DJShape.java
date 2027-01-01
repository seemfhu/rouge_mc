package dev.embercrypt.encore;

/**
 * Rest mesh for the Encore bandleader. The local origin is the floor directly
 * between his shoes. All bones share this frame before the rig is applied.
 */
public final class DJShape {
    private DJShape() {}

    @FunctionalInterface
    public interface Part {
        void box(String bone, float x, float y, float z, float w, float h, float d, int rgb);
    }

    private static final int
        INK = 0x0C1019, WOOL = 0x1B202B, FOLD = 0x252C39, SATIN = 0x374152,
        SHIRT = 0x10131B, LEATHER = 0x131620, SOLE = 0x080B12,
        GOLD = 0xE5A44E, LIGHT_GOLD = 0xFFDB88, BRONZE = 0x976034,
        SKIN = 0xD99062, CHEEK = 0xECAB79, EAR = 0xB1694A,
        HAIR = 0x18141A, RIDGE = 0x30252A, BEARD = 0x291D1E, STUBBLE = 0x47302B,
        GLASS = 0x070B11, STEEL = 0x4A596B;

    // Centre and full dimensions below are in sixty-fourths of a block.
    private static void add(Part p, String bone, float x, float y, float z,
                            float w, float h, float d, int color) {
        p.box(bone, x / 64, y / 64, z / 64, w / 64, h / 64, d / 64, color);
    }

    public static void build(Part p) {
        for (int s = -1; s <= 1; s += 2) {
            int x = s * 22;
            int z = s * 3;
            add(p, "root", x, 4,  z + 7, 42, 8,  59, SOLE);
            add(p, "root", x, 12, z + 6, 40, 12, 54, LEATHER);
            add(p, "root", x, 13, z + 26, 39, 8, 17, SATIN);
            add(p, "root", x, 67, z, 39, 104, 40, WOOL);
            add(p, "root", x, 21, z, 40, 9, 42, FOLD);
            add(p, "root", x + 9*s, 65, z + 20, 4, 77, 2, FOLD);
            arm(p, s);
        }
        add(p, "root", 0, 111, 0, 81, 22, 41, INK);
        suit(p);
        head(p);
    }

    private static void suit(Part p) {
        String b = "body";
        add(p, b, 0, 167, 0, 84, 116, 46, WOOL);
        add(p, b, 0, 215, -1, 87, 29, 48, FOLD);
        add(p, b, 0, 116, 0, 86, 17, 48, INK);
        add(p, b, 0, 230, -2, 40, 28, 35, EAR);
        add(p, b, 0, 224, 0, 52, 15, 46, INK);
        // Black open collar, chain, pendant and the stepped satin lapels.
        add(p, b, 0, 193, 24, 30, 70, 4, SHIRT);
        add(p, b, 0, 222, 26, 19, 16, 3, SKIN);
        add(p, b, 0, 213, 28, 11, 8, 3, EAR);
        add(p, b, 0, 215, 30, 16, 2, 2, GOLD);
        add(p, b, 0, 212, 30, 4, 5, 3, LIGHT_GOLD);
        for (int s = -1; s <= 1; s += 2) {
            add(p, b, s*18, 222, 27, 16, 17, 5, INK);
            add(p, b, s*22, 211, 28, 16, 18, 6, SATIN);
            add(p, b, s*16, 194, 27, 14, 17, 6, SATIN);
            add(p, b, s*10, 177, 26, 12, 18, 6, SATIN);
            add(p, b, s*5, 163, 25, 9, 11, 6, FOLD);
            add(p, b, s*29, 142, 24, 21, 4, 4, INK);
        }
        add(p, b, 27, 204, 32, 5, 9, 3, GOLD);
        add(p, b, 28, 188, 25, 17, 4, 4, STEEL);
        add(p, b, 0, 153, 24, 5, 5, 4, GOLD);
        add(p, b, 0, 132, 24, 5, 5, 4, BRONZE);
    }

    private static void arm(Part p, int s) {
        String side = s > 0 ? "L" : "R";
        float x = 62.4f*s;  // align the wrist, elbow and shoulder exactly
        add(p, "arm"+side, x, 195, 0, 38, 66, 41, WOOL);
        add(p, "arm"+side, x, 222, 0, 39, 17, 43, FOLD);
        add(p, "fore"+side, x, 143, 0, 36, 57, 39, WOOL);
        add(p, "fore"+side, x, 121, 0, 37, 9, 40, INK);
        add(p, "fore"+side, x, 114, 0, 33, 6, 35, SATIN);
        add(p, "fore"+side, x, 110, 0, 32, 4, 34, s > 0 ? GOLD : BRONZE);
        if (s > 0) {
            add(p, "foreL", x + 16, 111, 0, 5, 12, 14, LIGHT_GOLD);
            add(p, "foreL", x + 19, 111, 0, 2, 9, 10, GLASS);
        }
        add(p, "hand"+side, x, 95, 0, 30, 31, 32, SKIN);
        add(p, "hand"+side, x-12*s, 98, 14, 10, 16, 10, CHEEK);
        add(p, "hand"+side, x, 82, 5, 29, 7, 23, EAR);
        if (s < 0) add(p, "handR", x-15, 90, 4, 3, 6, 8, GOLD);
    }

    private static void head(Part p) {
        String b = "head";
        // Brow and temples. Hair rises in swept ridges toward the tied knot.
        add(p, b, 0, 278, -1, 82, 78, 78, SKIN);
        add(p, b, 0, 305, -37, 84, 43, 14, HAIR);
        add(p, b, 0, 318, -3, 86, 17, 84, HAIR);
        add(p, b, 0, 325, -10, 74, 9, 67, RIDGE);
        add(p, b, 0, 328, -13, 59, 7, 59, HAIR);
        add(p, b, 0, 322, -45, 22, 17, 14, BRONZE);
        add(p, b, 0, 330, -56, 35, 29, 30, HAIR);
        add(p, b, 0, 345, -55, 27, 8, 23, RIDGE);
        // Cropped jaw, lower lip and moustache.
        add(p, b, 0, 246, 0, 83, 22, 79, BEARD);
        add(p, b, 0, 244, 35, 63, 22, 14, BEARD);
        add(p, b, 0, 237, 39, 41, 13, 12, HAIR);
        add(p, b, 0, 248, 42, 23, 8, 5, STUBBLE);
        add(p, b, 0, 257, 40, 20, 5, 6, 0xAD5C48);
        add(p, b, 0, 264, 41, 34, 8, 8, HAIR);
        add(p, b, 0, 275, 42, 12, 16, 10, CHEEK);
        add(p, b, 0, 270, 43, 15, 5, 11, EAR);
        // Metal bridge and padded headphone band.
        add(p, b, 0, 291, 42, 20, 3, 5, LIGHT_GOLD);
        add(p, b, 0, 331, -6, 91, 7, 14, INK);
        add(p, b, 0, 335, -6, 87, 2, 5, GOLD);
        for (int s = -1; s <= 1; s += 2) {
            add(p, b, s*40, 302, -2, 6, 29, 73, HAIR);
            add(p, b, s*34, 309, 35, 13, 10, 9, HAIR);
            add(p, b, s*25, 316, 32, 11, 7, 18, RIDGE);
            add(p, b, s*39, 271, 24, 7, 40, 32, BEARD);
            add(p, b, s*32, 260, 38, 12, 20, 7, STUBBLE);
            add(p, b, s*23, 255, 39, 12, 12, 9, BEARD);
            add(p, b, s*17, 260, 42, 8, 11, 6, HAIR);
            // Separate dark lenses, chamfered lower corners and a single glint.
            int eye = s*21;
            add(p, b, eye, 300, 39, 25, 4, 4, RIDGE);
            add(p, b, eye, 291, 42, 33, 16, 7, GOLD);
            add(p, b, eye, 289, 44, 31, 17, 7, GLASS);
            add(p, b, eye, 281, 44, 23, 7, 6, GLASS);
            add(p, b, eye-7, 294, 48, 8, 3, 2, 0xA0BED1);
            add(p, b, s*39, 294, 27, 7, 5, 35, BRONZE);
            // Ear cups with a recessed driver and a polished rim.
            add(p, b, s*45, 313, -6, 6, 37, 13, INK);
            add(p, b, s*46, 281, -4, 13, 45, 41, INK);
            add(p, b, s*53, 281, -4, 6, 39, 36, GOLD);
            add(p, b, s*57, 281, -4, 5, 32, 29, FOLD);
            add(p, b, s*60, 281, -4, 3, 22, 20, INK);
            add(p, b, s*62, 281, -4, 2, 12, 5, LIGHT_GOLD);
        }
    }
}
