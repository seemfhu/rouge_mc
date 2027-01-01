package io.embercrypt;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/** Permanent, tick-free vanilla geometry in the empty Encore level. */
public final class EncoreStage {
    private EncoreStage() {}

    @FunctionalInterface
    public interface Blocks {
        void put(int x, int y, int z, String id);
    }

    private static final String BLACK = "black_concrete";
    private static final String GREY = "gray_concrete";
    private static final String SLATE = "deepslate_tiles";
    private static final String STEEL = "polished_deepslate";
    private static final String DARK = "polished_blackstone";
    private static final String GILT = "gilded_blackstone";
    private static final String BRONZE = "waxed_exposed_cut_copper";
    private static final String COPPER = "waxed_cut_copper";
    private static final String GOLD = "gold_block";
    private static final String LIGHT = "ochre_froglight";
    private static final String SEAL = "bedrock";
    private static final int SEAL_X = 0, SEAL_Y = 80, SEAL_Z = -54;
    private static final double TAN_33 = Math.tan(Math.toRadians(33));

    /** Called on the server thread. Keep all game linkage out of the layout path. */
    public static void build(ServerLevel level) {
        Construction.build(level);
    }

    private static final class Construction {
        // ServerLevel is per save. Weak keys allow an integrated server to close.
        private static final Set<ServerLevel> READY =
                Collections.newSetFromMap(new WeakHashMap<>());

        private static BlockState state(String id) {
            var block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("minecraft", id));
            return Objects.requireNonNull(block, id).m_49966_();
        }

        static synchronized void build(ServerLevel level) {
            if (!READY.add(level)) return;
            try {
                BlockPos seal = new BlockPos(SEAL_X, SEAL_Y, SEAL_Z);
                BlockState bedrock = state(SEAL);
                if (level.m_8055_(seal) == bedrock) return;
                Map<String, BlockState> palette = new HashMap<>();
                palette.put(SEAL, bedrock);
                layout((x, y, z, id) -> {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState next = palette.computeIfAbsent(id, Construction::state);
                    // UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE. All pieces are inert cubes.
                    // An interrupted build can encounter already-correct blocks.
                    if (!level.m_7731_(pos, next, 18) && level.m_8055_(pos) != next)
                        throw new IllegalStateException("Encore stage placement failed " + pos);
                });
            } catch (RuntimeException | Error e) {
                READY.remove(level);
                throw e;
            }
        }
    }

    /** One write per occupied voxel. Positions are absolute, IDs are vanilla paths. */
    public static void layout(Blocks sink) {
        floor(sink);
        stage(sink);
        for (int side = -1; side <= 1; side += 2) {
            speaker(sink, side * 18, 3);
            speaker(sink, side * 25, 2);
            spectrum(sink, side);
            tower(sink, side * 46);
            stands(sink, side);
        }
        // Hidden inside the DJ dais. Never stamp a partially built stage.
        sink.put(SEAL_X, SEAL_Y, SEAL_Z, SEAL);
    }

    private static boolean playable(int x, int z) {
        return x*x + z*z <= 2352 || (z >= 49 && z <= 71 && Math.abs(x) <= 4);
    }

    private static boolean rim(int x, int z) {
        if (playable(x, z)) return false;
        // Also close diagonal corners. Take the contour of the union so the
        // bridge-to-record seam stays nine blocks wide.
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (playable(x + dx, z + dz)) return true;
        return false;
    }

    private static String record(int x, int z) {
        int d = x*x + z*z;
        if (d <= 42) {
            if (d == 0) return BLACK;
            if (d <= 2 || d >= 34) return COPPER;
            return d <= 12 ? "waxed_copper_block" : BRONZE;
        }
        // Quiet circular grooves. The animated fine lines sit above this plane.
        if (d >= 2256 || d <= 56) return BLACK;
        if (d >= 2116 || (d >= 1870 && d < 1936)) return DARK;
        if ((d >= 1560 && d < 1640) || (d >= 992 && d < 1056)
                || (d >= 506 && d < 552) || (d >= 182 && d < 210)) return SLATE;
        return GREY;
    }

    private static void floor(Blocks out) {
        for (int z = -49; z <= 72; z++) {
            for (int x = -49; x <= 49; x++) {
                if (playable(x, z)) {
                    String id = z < 49 ? record(x, z)
                            : Math.abs(x) == 4 ? DARK : z % 4 == 1 ? SLATE : GREY;
                    out.put(x, 79, z, id);
                } else if (rim(x, z)) {
                    for (int y = 80; y <= 82; y++) out.put(x, y, z, "barrier");
                }
            }
        }
        // Recess the runway lights under the transparent safety rail.
        for (int z = 49; z <= 71; z++) {
            String id = z % 4 == 1 ? LIGHT : z % 2 == 0 ? GILT : BLACK;
            out.put(-5, 79, z, id);
            out.put( 5, 79, z, id);
        }
    }

    private static void stage(Blocks out) {
        for (int z = -64; z <= -49; z++) {
            for (int x = -29; x <= 29; x++) {
                int u = Math.abs(x);
                boolean edge = u == 29 || z == -64 || z == -49;
                // At the centre the invisible disc rim occupies the first row.
                // Recess the luminous fascia by one metre behind it.
                if (z == -49 && rim(x, z)) {
                    out.put(x, 79, z, DARK);
                    continue;
                }
                boolean lip = z == -50 && u <= 7;
                if (edge || lip) {
                    out.put(x, 79, z, BLACK);
                    out.put(x, 80, z, lip ? (u <= 6 ? LIGHT : BRONZE)
                            : z == -49 && u % 4 == 0 ? LIGHT : u % 2 == 0 ? DARK : BLACK);
                }
                out.put(x, 81, z, lip || edge ? GILT : SLATE);
            }
        }
        for (int z = -58; z <= -51; z++) {
            for (int x = -13; x <= 13; x++) {
                int u = Math.abs(x);
                boolean edge = u == 13 || z == -58 || z == -51;
                if (edge) {
                    out.put(x, 82, z, u % 2 == 0 ? DARK : BLACK);
                    out.put(x, 83, z, z == -51 && u % 3 == 0 ? LIGHT : GILT);
                }
                out.put(x, 84, z, edge ? BRONZE : u <= 3 && z % 2 == 0 ? DARK : BLACK);
            }
        }
    }

    // Each cabinet is 7x7. A recessed dark cone sits behind a stepped brass
    // surround, a protruding dust cap and four luminous corner fasteners.
    private static void speaker(Blocks out, int cx, int count) {
        for (int b = 0; b < count; b++) {
            for (int v = -3; v <= 3; v++) {
                int y = 85 + 7*b + v;
                for (int u = -3; u <= 3; u++) {
                    int x = cx + u;
                    int d = u*u + v*v;
                    boolean frame = Math.abs(u) == 3 || Math.abs(v) == 3;
                    out.put(x, y, -56, frame ? DARK : BLACK);
                    if (frame) {
                        for (int z = -55; z <= -53; z++)
                            out.put(x, y, z, d == 18 ? STEEL : BLACK);
                    }
                    out.put(x, y, -52, d == 1 ? GREY : d == 2 ? DARK : BLACK);
                    if (frame) out.put(x, y, -51, d == 18 ? LIGHT : GILT);
                    else if (d == 4 || d == 5)
                        out.put(x, y, -51, d == 4 ? GOLD : COPPER);
                    else if (d == 0) out.put(x, y, -51, COPPER);
                }
            }
        }
    }

    private static void spectrum(Blocks out, int side) {
        for (int i = 0; i < 20; i++) {
            int x = side * (int) Math.round(4.55 + 1.23*i);
            double h = 4 + Math.min(13, 1.1*i) + 2.1*Math.sin(1.2*i);
            int top = 81 + Math.min(18, (int) Math.round(h));
            for (int y = 82; y <= top; y++) {
                out.put(x, y, -62, y == top ? BRONZE : DARK);
                out.put(x, y, -61, y == top ? COPPER : BLACK);
            }
        }
    }

    private static void tower(Blocks out, int cx) {
        for (int u = -2; u <= 2; u++) {
            for (int v = -2; v <= 2; v++) {
                out.put(cx + u, 79, -40 + v, BLACK);
                out.put(cx + u, 80, -40 + v, u*u + v*v == 8 ? BRONZE : SLATE);
            }
        }
        for (int y = 81; y <= 99; y++) {
            for (int u = -1; u <= 1; u++) {
                for (int v = -1; v <= 1; v++) {
                    if (u*v != 0) out.put(cx + u, y, -40 + v, DARK);
                    else if ((y - 81) % 3 == 0 && (u != 0 || v != 0))
                        out.put(cx + u, y, -40 + v, GILT);
                    else if (v == 0 && (y - 81) % 3 == 1
                            && u == Integer.signum(cx) * (y % 2 == 0 ? 1 : -1))
                        out.put(cx + u, y, -40, STEEL);
                }
            }
        }
        for (int u = -2; u <= 2; u++) {
            for (int y = 100; y <= 102; y++) {
                out.put(cx + u, y, -41, DARK);
                out.put(cx + u, y, -40, BLACK);
                out.put(cx + u, y, -39, y == 101 && u % 2 == 0 ? LIGHT : GILT);
            }
        }
    }

    private static boolean inStands(int x, int z) {
        int d = x*x + z*z;
        return d >= 55*55 && d <= 72*72 && Math.abs(z) <= x*TAN_33;
    }

    private static void stands(Blocks out, int side) {
        for (int z = -40; z <= 40; z++) {
            for (int x = 46; x <= 72; x++) {
                if (!inStands(x, z)) continue;
                int row = Math.min(6, (int) Math.round((Math.hypot(x, z) - 56) / 2.42));
                int y = 80 + row;
                boolean edge = !inStands(x - 1, z) || !inStands(x + 1, z)
                        || !inStands(x, z - 1) || !inStands(x, z + 1);
                // Closed visible risers and perimeter, hollow under the tiers.
                if (edge)
                    for (int b = 79; b < y - 1; b++) out.put(side*x, b, z, BLACK);
                out.put(side*x, y - 1, z, edge ? GILT : DARK);
                out.put(side*x, y, z, row % 2 == 0 ? SLATE : GREY);
            }
        }
        for (int row = 0; row < 7; row++) {
            int n = 48 + 2*row, y = 81 + row;
            double radius = 56 + 2.42*row;
            for (int i = 0; i < n; i++) {
                double a = ((i + 0.5)/n - 0.5)*1.149;
                int x = side * (int) Math.round(radius*Math.cos(a));
                int z = (int) Math.round(radius*Math.sin(a));
                if (i % 16 == 0) {
                    out.put(x, y, z, row % 2 == 0 ? LIGHT : BRONZE);
                    continue;
                }
                out.put(x, y, z, (i + 3*row) % 5 == 0 ? DARK : BLACK);
                out.put(x, y + 1, z, (i*17 + row*7) % 5 < 2 ? STEEL : DARK);
            }
        }
    }
}
