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
    private static long offsetCalls, movedColumns, risingColumns, scheduled;
    private static String state = "idle";

    static String summary() {
        return " terrain="+state+" rise[scheduled/hook/offset/lift]="+scheduled+"/"+offsetCalls
                +"/"+movedColumns+"/"+risingColumns;
    }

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
        RenderTrace.resetHearing();
        state = "reset";
        armed = false;
        drawn = 0;
        CITY.valid = false;
    }

    /** Called by VaultCamera after the final camera (including shake) is known. */
    public static void frame(Navigation.Camera camera, double x, double y, double z) {
        RenderTrace.track(camera, x, y, z);
        armed = false;
        drawn = 0;
        if (!enabled || !compatible()) {
            state = external ? "external" : "disabled";
            return;
        }
        var scene = FloorTide.scene();
        if (scene == null || !Moon.series(scene.seed()) || scene.room() < 0 || scene.room() >= 24
                || VaultView.ground() != Arena.height(scene.room()) + 1) {
            state = "no-scene";
            CITY.valid = false;
            return;
        }
        if (FloorTide.pauseEffects()) {
            state = "covered";
            CITY.valid = false;
            return;
        }
        eyeX = x;
        eyeY = y;
        eyeZ = z;
        var clip = FloorTide.clip;
        float reveal = clip != null && (clip.mode == 1 || clip.mode == 2)
                && clip.room == scene.room() && clip.origin == scene.origin() ? clip.reveal : -1;
        armed = CITY.prepare(scene, camera, System.nanoTime(), reveal);
        state = !CITY.exploring ? "settle" : reveal >= 0 ? "landing" : "explore";
        scheduled += Long.bitCount(CITY.lifting);
    }

    /** Keep the renderer's uniform clear and non-terrain writes intact. */
    public static float offset(float x, float y, float z) {
        if (!armed || (x == 0 && y == 0 && z == 0)) return y;
        offsetCalls++;
        int column = CITY.section(x + eyeX, y + eyeY, z + eyeZ);
        if (column < 0) return y;
        long bit = 1L << column;
        if ((drawn & bit) == 0 && CITY.dy[column] != 0) {
            movedColumns++;
            if ((CITY.lifting & bit) != 0) risingColumns++;
        }
        drawn |= bit;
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
        private static final double DROP = 2.5, RISE_SECONDS = .64, SINK_SECONDS = .32;
        private static final double EXIT_PAD = 2.25, HOLD_SECONDS = .35;
        private static final double SAFE_RADIUS = 8, SAFE_OVERLAP = 6;
        private final boolean[] hidden = new boolean[64], inView = new boolean[64];
        private final double[] outside = new double[64], progress = new double[64];
        private final float[] dy = new float[64];
        private boolean valid, exploring, landing;
        private long lifting;
        private int seed, origin, deck, z0;
        private long last;
        private double cx, cy, cz, width, height, stillSeconds;

        // Project a whole 16x16 column into the camera's rotated ground plane.
        // The signed separating-axis distance includes the diagonal corner case.
        private static double overlap(double u, double v, double halfW, double halfH) {
            double a = halfW - u, b = halfH - Math.abs(v);
            return Math.min(Math.min(a, b) + 16 * K, K * (a + b + 16 * K));
        }

        boolean prepare(VaultNet.Frame scene, Navigation.Camera camera, long now) {
            return prepare(scene, camera, now, -1);
        }

        boolean prepare(VaultNet.Frame scene, Navigation.Camera camera, long now, float reveal) {
            lifting = 0;
            exploring = scene.offer() == 0 && (scene.phase() == Journey.Phase.OPEN.ordinal()
                    || scene.phase() == Journey.Phase.READY.ordinal());
            if (!valid && !exploring) return false;
            double w = camera.halfHeight() * camera.aspect(), h = camera.halfHeight() / SIN;
            int floor = Arena.height(scene.room());
            boolean reset = !valid || scene.seed() != seed || scene.origin() != origin || floor != deck
                    || now < last || Math.abs(camera.x() - cx) > 10 || Math.abs(camera.z() - cz) > 10
                    || Math.abs(camera.y() - cy) > 5 || Math.abs(width - w) > 1 || Math.abs(height - h) > 1;
            if (reset) {
                // Only a covered arrival can start with the visible outer rim lowered.
                // Zoom, recenter, combat and toggling the effect must never replay it.
                landing = !valid && reveal >= 0 && reveal < .25f && exploring;
                seed = scene.seed();
                origin = scene.origin();
                deck = floor;
                z0 = Math.floorDiv(origin + Expedition.center(scene.atlas()) - 53, 16) * 16;
            }
            double dt = reset ? 0 : Math.min(now - last, 75_000_000L) * 1e-9;
            double mx = camera.x() - cx, mz = camera.z() - cz;
            stillSeconds = reset || mx * mx + mz * mz > dt * dt * .25 ? 0 : stillSeconds + dt;
            last = now;
            cx = camera.x();
            cy = camera.y();
            cz = camera.z();
            width = w;
            height = h;

            // The swept building envelope is for leaving the view only. Empty space
            // up to the enclosing 16-high section boundary is not visible scenery.
            int lo = deck - 4;
            int hi = deck + 17;
            double center = ((lo + hi - DROP) * .5 - cy) * COT;
            double span = h + (hi - lo + DROP) * .5 * COT;
            double ground = (deck + 1 - cy) * COT;
            boolean moving = false;
            if (reveal < 0 || reveal >= 1) landing = false;
            for (int i = 0; i < 64; i++) {
                double dx = (i & 7) * 16 - 56 - cx, dz = (i >> 3) * 16 + z0 + 8 - cz;
                double u = Math.abs((dx - dz) * K), v = (dx + dz) * K;
                double hull = overlap(u, v - center, w, span);
                double deckOverlap = overlap(u, v - ground, w, h);
                double ax = Math.max(0, Math.abs(dx) - 8), az = Math.max(0, Math.abs(dz) - 8);
                double distance2 = ax * ax + az * az;
                boolean safe = distance2 <= SAFE_RADIUS * SAFE_RADIUS || deckOverlap >= SAFE_OVERLAP - 1e-6;
                double previous = progress[i];
                dy[i] = 0;
                if (reset) {
                    hidden[i] = !safe && (hull < -EXIT_PAD || landing);
                    outside[i] = 0;
                    previous = hidden[i] ? 1 : 0;
                }
                boolean inRange = hull >= -EXIT_PAD;
                if (safe || inRange) {
                    outside[i] = 0;
                    // Keep a waiting column low before its roof can enter the frame.
                    // At the top edge, the lowered deck can already be visible when
                    // the camera stops. Don't leave a strip hanging below a bridge.
                    boolean entered = deckOverlap >= -1e-6 || (stillSeconds >= .22
                            && overlap(u, v - ground + DROP * COT, w, h) >= 0);
                    double release = .86 - .035 * Math.max(0, deckOverlap);
                    if (safe || !exploring || (entered && (!landing || reveal >= release))) {
                        if (!exploring && !inView[i]) previous = 0;
                        hidden[i] = false;
                    }
                } else if (!hidden[i] && exploring) {
                    outside[i] += dt;
                    if (outside[i] >= HOLD_SECONDS) hidden[i] = true;
                }
                // Reversing or entering combat can only finish a rise, never undo it.
                double duration = !exploring || deckOverlap < 0 ? .35 : RISE_SECONDS;
                double p = hidden[i] ? (inRange ? previous : Math.min(1, previous + dt / SINK_SECONDS))
                        : Math.max(0, previous - dt / duration);
                if (safe) p = 0;
                if (p > 0) {
                    // Fast sprints cannot carry a moving seam into the play area.
                    p = Math.min(p, (SAFE_OVERLAP - deckOverlap) / 4.0);
                    if (distance2 < 144) p = Math.min(p, (Math.sqrt(distance2) - SAFE_RADIUS) * .25);
                }
                progress[i] = p;
                if (p > 0 && inRange) {
                    dy[i] = (float)(-DROP * p * p * p * (10 + p * (6 * p - 15)));
                    if (p < previous) lifting |= 1L << i;
                    moving = true;
                }
                inView[i] = inRange;
            }
            valid = true;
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
