package io.embercrypt.client;

import io.embercrypt.Arena;
import io.embercrypt.Expedition;
import io.embercrypt.Journey;
import io.embercrypt.Moon;
import io.embercrypt.Navigation;
import io.embercrypt.VaultNet;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.ModList;

/** Client-only render offsets. The level, navigation and collision never move. */
public final class QuayRise {
    private static final Window CITY = new Window();
    private static boolean enabled = true, checked, external, armed;
    private static double eyeX, eyeY, eyeZ;
    private static long drawn;

    private QuayRise() {}

    private static boolean compatible() {
        if (!checked) {
            ModList mods = ModList.get();
            external = mods.isLoaded("chunkanimator") || mods.isLoaded("embeddium")
                    || mods.isLoaded("rubidium") || mods.isLoaded("oculus")
                    || mods.isLoaded("sodium") || mods.isLoaded("iris")
                    || mods.isLoaded("optifine") || mods.isLoaded("vulkanmod");
            checked = true;
        }
        return !external;
    }

    static void toggle() {
        enabled = compatible() && !enabled;
        reset();
        var player = Minecraft.m_91087_().f_91074_;
        if (player != null) {
            String message = external ? "已有区块渲染模组 · 水城升降已停用"
                    : enabled ? "区块升降 · 仅探索远景" : "区块升降 · 关闭";
            player.m_5661_(Component.m_237113_(message), true);
        }
    }

    public static void reset() {
        armed = false;
        drawn = 0;
        CITY.valid = false;
    }

    /** Called by VaultCamera after the final camera (including shake) is known. */
    public static void frame(Navigation.Camera camera, double x, double y, double z) {
        armed = false;
        drawn = 0;
        if (!enabled || !compatible()) return;
        var scene = FloorTide.scene();
        if (scene == null || !Moon.series(scene.seed()) || scene.room() < 0 || scene.room() >= 24
                || VaultView.ground() != Arena.height(scene.room()) + 1 || FloorTide.pauseEffects()) {
            CITY.valid = false;
            return;
        }
        eyeX = x;
        eyeY = y;
        eyeZ = z;
        armed = CITY.prepare(scene, camera, System.nanoTime());
    }

    /** Keep the renderer's uniform clear and non-terrain writes intact. */
    public static float offset(float x, float y, float z) {
        if (!armed || (x == 0 && y == 0 && z == 0)) return y;
        int column = CITY.section(x + eyeX, y + eyeY, z + eyeZ);
        if (column < 0) return y;
        drawn |= 1L << column;
        return y + CITY.dy[column];
    }

    /** Water, baked light, reflections and ground overlays follow the actual draw. */
    static float shift(int x, int z) {
        if (!armed) return 0;
        int column = CITY.column(x, z);
        return column < 0 || (drawn & (1L << column)) == 0 ? 0 : CITY.dy[column];
    }

    static final class Window {
        private static final double K = Math.sqrt(.5);
        private static final double SIN = Math.sin(Math.toRadians(Navigation.PITCH));
        private static final double COT = Math.cos(Math.toRadians(Navigation.PITCH)) / SIN;
        private static final double DROP = 2.5, RISE_SECONDS = .38, SINK_SECONDS = .32;
        private static final double LEAD = .65, EXIT_PAD = 2.25, HOLD_SECONDS = .35;
        private static final double SAFE_RADIUS = 8, SAFE_OVERLAP = 6;
        private final boolean[] hidden = new boolean[64];
        private final double[] outside = new double[64], progress = new double[64];
        private final float[] dy = new float[64];
        private boolean valid;
        private int seed, origin, deck, z0;
        private long last;
        private double cx, cy, cz, width, height;

        // Project a whole 16x16 column into the camera's rotated ground plane.
        // The signed separating-axis distance includes the diagonal corner case.
        private static double overlap(double u, double v, double halfW, double halfH) {
            double a = halfW - u, b = halfH - Math.abs(v);
            return Math.min(Math.min(a, b) + 16 * K, K * (a + b + 16 * K));
        }

        boolean prepare(VaultNet.Frame scene, Navigation.Camera camera, long now) {
            boolean explore = scene.offer() == 0
                    && (scene.phase() == Journey.Phase.OPEN.ordinal() || scene.atEntry());
            if (!valid && !explore) return false;
            double w = camera.halfHeight() * camera.aspect(), h = camera.halfHeight() / SIN;
            int floor = Arena.height(scene.room());
            boolean reset = !valid || scene.seed() != seed || scene.origin() != origin || floor != deck
                    || now < last || Math.abs(camera.x() - cx) > 10 || Math.abs(camera.z() - cz) > 10
                    || Math.abs(camera.y() - cy) > 5 || Math.abs(width - w) > 1 || Math.abs(height - h) > 1;
            if (reset) {
                seed = scene.seed();
                origin = scene.origin();
                deck = floor;
                z0 = Math.floorDiv(origin + Expedition.center(scene.atlas()) - 53, 16) * 16;
            }
            double dt = reset ? 0 : Math.min(now - last, 75_000_000L) * 1e-9;
            last = now;
            cx = camera.x();
            cy = camera.y();
            cz = camera.z();
            width = w;
            height = h;

            // Include the entire swept range of the sections we can offset.
            // Even a tower or a low quay lip still on screen keeps the column up.
            int lo = (deck - 4) & ~15;
            int hi = ((deck + 16) & ~15) + 16;
            double center = ((lo + hi - DROP) * .5 - cy) * COT;
            double span = h + (hi - lo + DROP) * .5 * COT;
            double ground = (deck + 1 - cy) * COT;
            boolean moving = false;
            for (int i = 0; i < 64; i++) {
                double dx = (i & 7) * 16 - 56 - cx, dz = (i >> 3) * 16 + z0 + 8 - cz;
                double u = Math.abs((dx - dz) * K), v = (dx + dz) * K;
                double hull = overlap(u, v - center, w, span);
                double deckOverlap = overlap(u, v - ground, w, h);
                double ax = Math.max(0, Math.abs(dx) - 8), az = Math.max(0, Math.abs(dz) - 8);
                double distance2 = ax * ax + az * az;
                boolean safe = distance2 <= SAFE_RADIUS * SAFE_RADIUS || deckOverlap >= SAFE_OVERLAP;
                dy[i] = 0;
                if (reset) {
                    // A new floor, warp or resize never replays visible scenery.
                    hidden[i] = !safe && hull < -EXIT_PAD;
                    outside[i] = 0;
                    progress[i] = hidden[i] ? 1 : 0;
                    continue;
                }
                if (!explore || hull >= -EXIT_PAD || safe) {
                    outside[i] = 0;
                    if (!explore || hull >= -LEAD || safe) hidden[i] = false;
                } else if (!hidden[i]) {
                    outside[i] += dt;
                    if (outside[i] >= HOLD_SECONDS) hidden[i] = true;
                }
                // Once promoted, a column always finishes rising, even if the
                // player reverses. Camera velocity never requests a retreat.
                double p = hidden[i] ? Math.min(1, progress[i] + dt / SINK_SECONDS)
                        : Math.max(0, progress[i] - dt / RISE_SECONDS);
                if (safe) p = 0;
                if (p > 0 && !hidden[i]) {
                    // Fast sprints cannot carry a moving seam into the play area.
                    p = Math.min(p, (SAFE_OVERLAP - deckOverlap) / SAFE_OVERLAP);
                    if (distance2 < 144) p = Math.min(p, (Math.sqrt(distance2) - SAFE_RADIUS) * .25);
                }
                progress[i] = p;
                if (!hidden[i] && p > 0 && hull >= -EXIT_PAD) {
                    dy[i] = (float)(-DROP * p * p * p * (10 + p * (6 * p - 15)));
                    moving = true;
                }
            }
            // On combat/choice transitions, finish the last visible rise first.
            valid = explore || moving;
            return moving;
        }

        private int column(int x, int z) {
            if (x < -64 || x >= 64 || z < z0 || z >= z0 + 128) return -1;
            return ((z - z0) >> 4) * 8 + ((x + 64) >> 4);
        }

        private int section(double x, double y, double z) {
            int bx = (int)Math.round(x), by = (int)Math.round(y), bz = (int)Math.round(z);
            if (((bx | by | bz) & 15) != 0 || Math.abs(x - bx) > .002 || Math.abs(y - by) > .002
                    || Math.abs(z - bz) > .002 || by + 15 < deck - 4 || by > deck + 16) return -1;
            return column(bx, bz);
        }

        float sample(double x, double y, double z) {
            int index = section(x, y, z);
            return !valid || index < 0 ? 0 : dy[index];
        }
    }
}
