package io.embercrypt.client;

import io.embercrypt.Arena;
import io.embercrypt.Expedition;
import io.embercrypt.Journey;
import io.embercrypt.Navigation;
import io.embercrypt.VaultNet;

/** Drives the same per-column solver used by VaultCamera, in real nanoseconds. */
final class TerrainTest {
    private static final double K = Math.sqrt(.5);
    private final VaultNet.Frame scene;
    private final int z, deck;
    private final double aspect;
    private final long step;
    private long now;
    private final QuayRise.Window window = new QuayRise.Window();

    TerrainTest(int floor, int fps, double ratio) {
        scene = frame(floor, Journey.Phase.OPEN);
        z = Math.floorDiv(scene.origin() + Expedition.center(scene.atlas()), 16) * 16;
        deck = Arena.height(scene.room());
        aspect = ratio;
        step = Math.round(1e9 / fps);
    }

    static VaultNet.Frame frame(int floor, Journey.Phase phase) {
        return new VaultNet.Frame(3 * floor, phase.ordinal(), 0,0,0,0,0,0,0,0,0,0,
                floor == 1 ? 128 : -128,0,0).route(-2098266112 + 372, 0, 0);
    }

    static void check(boolean ok, String text) {
        if (!ok) throw new AssertionError(text);
    }

    // Move perpendicular to the screen edge, with the tracked column centered vertically.
    Navigation.Camera camera(double overlap) {
        double d = (10 * aspect + 16 * K - overlap) * K;
        return new Navigation.Camera(8 - d, deck + 2.16, z + 8 + d, 10, aspect);
    }

    float move(double overlap) {
        window.prepare(scene, camera(overlap), now += step);
        float y = window.sample(0, deck & ~15, z);
        check(y >= -2.5001f && y <= 0, "invalid vertical range " + y);
        check(window.sample(0, (deck & ~15) + 16, z) == y, "split column");
        check(window.sample(1, deck & ~15, z) == 0, "non-section coordinate");
        check(window.sample(0, (deck & ~15) + 48, z) == 0, "section on another floor");
        return y;
    }

    void run(int fps) {
        check(move(4) == 0, "initial visible terrain");
        // Repro for 3.0.3: retreat while still visible, stand still, then return.
        for (int i = 0; i < fps; i++) check(move(4 - 3.8 * i / fps) == 0, "retreat dip");
        for (int i = 0; i < fps; i++) check(move(.2) == 0, "standing rebound");
        for (int i = 0; i < 3 * fps; i++)
            check(move(.2 + 1.95 * Math.sin(i * .81)) == 0, "edge shake");
        for (int i = 0; i < fps / 4; i++) check(move(-4) == 0, "brief exit");
        check(move(.3) == 0, "premature rearm");
        for (int i = 0; i < fps; i++) move(-5);
        float y = move(.1);
        check(y < -2, "offscreen column should rearm");
        for (int i = 0; i < fps / 2; i++) {
            float next = move(Math.cos(i * .5));
            check(next >= y, "reversed during the rise");
            y = next;
        }
        check(y == 0, "rise did not settle");
        for (int i = 0; i < fps; i++) move(-5);
        check(move(.1) < -2, "second re-entry");
        check(move(6.1) == 0 && move(.1) == 0, "sprint into play area");
        for (int i = 0; i < fps; i++) move(-5);
        y = move(.1);
        var combat = frame(scene.room() / 3, Journey.Phase.COMBAT);
        for (int i = 0; i < fps; i++) {
            window.prepare(combat, camera(.1), now += step);
            float next = window.sample(0, deck & ~15, z);
            check(next >= y && next - y < 1.0f, "combat transition pop");
            y = next;
        }
        check(y == 0 && move(.1) == 0, "combat release");
        check(move(-20) == 0 && move(.2) == 0, "camera warp");
        // The deck has disappeared, but the top of the tower (or the bottom
        // edge of the quay) is still projected into the frame.
        for (int sign : new int[]{-1, 1}) {
            double pitch = Math.toRadians(Navigation.PITCH);
            double yEdge = sign > 0 ? deck + 16 : deck - 4;
            double v = (yEdge - (deck + 2.16)) / Math.tan(pitch);
            var tall = new QuayRise.Window();
            for (int i = 0; i < 3 * fps; i++) {
                double margin = 2.1 + 1.8 * Math.sin(6. * i / fps);
                double d = K * (v + sign * (10 / Math.sin(pitch) + 16 * K - margin));
                var cam = new Navigation.Camera(8 - d, deck + 2.16 + .18 * Math.cos(i),
                        z + 8 - d, 10, aspect);
                tall.prepare(scene, cam, now += step);
                check(tall.sample(0, deck & ~15, z) == 0, "partially visible facade fell");
            }
        }
        // With a tightly zoomed view the safety radius wins over the screen edge.
        var small = new QuayRise.Window();
        for (double d : new double[]{13, 11, 10, 9, 8, 7, 5, 3}) {
            small.prepare(scene, new Navigation.Camera(8 - d, deck + 2.16, z + 8 + d, 2, 1),
                    now += step);
            check(small.sample(0, deck & ~15, z) == 0, "near player");
        }
    }

    static java.lang.reflect.Field field(String name) throws Exception {
        var f = QuayRise.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    void overlays() throws Exception {
        QuayRise.reset();
        var city = (QuayRise.Window)field("CITY").get(null);
        city.prepare(scene, camera(-5), 0);
        check(city.prepare(scene, camera(0), 20_000_000), "not armed");
        field("armed").setBoolean(null, true);
        field("eyeX").setDouble(null, 1.5);
        field("eyeY").setDouble(null, 1.5);
        field("eyeZ").setDouble(null, 1.5);
        float y = (deck & ~15) - 1.5f;
        check(QuayRise.shift(4, z + 7) == 0, "overlay before terrain draw");
        check(QuayRise.offset(0, 0, 0) == 0, "uniform reset");
        float dy = QuayRise.offset(-1.5f, y, z - 1.5f) - y;
        check(dy < -2 && Math.abs(dy - QuayRise.shift(4, z + 7)) < .0001, "misaligned overlay");
        QuayRise.reset();
        check(QuayRise.shift(4, z + 7) == 0 && QuayRise.offset(-1.5f, y, z - 1.5f) == y,
                "stale state after reset");
    }

    public static void main(String[] args) throws Exception {
        for (int i = 0; i < 5; i++)
            for (double ratio : new double[]{4./3, 16./9, 21./9})
                for (int fps : new int[]{15, 30, 60, 144}) new TerrainTest(i, fps, ratio).run(fps);
        new TerrainTest(3, 60, 16./9).overlays();
        System.out.println("PASS terrain 5 floors x 3 aspect ratios x 4 frame rates; edge hold, re-entry,"
                + " sprint, combat, warp, overlay sync");
    }
}
