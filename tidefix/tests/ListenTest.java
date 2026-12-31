package io.embercrypt.client;

import io.embercrypt.Navigation.Camera;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Offline regression against the shipped Navigation.Camera. No running sound system needed. */
public final class ListenTest {
    private static final double Y = 26 * Math.sin(Math.toRadians(38));
    private static final double XZ = 26 * Math.cos(Math.toRadians(38)) / Math.sqrt(2);
    private static final double EPS = 1e-6;

    private static Camera focus(double x, double y, double z) {
        return new Camera(x, y, z, 9.5, 2048.0 / 921.0);
    }
    private static Vec3 point(Camera c, double x, double y, double z) {
        return new Vec3(c.x() + x, c.y() + y, c.z() + z);
    }
    private static Vec3 view(Camera c) {
        return point(c, XZ, Y, XZ);
    }
    private static void track(Camera c) {
        Vec3 v = view(c);
        SoundFocus.track(c, v.f_82479_, v.f_82480_, v.f_82481_);
    }
    private static double distance(Vec3 a, Vec3 b) {
        return Math.hypot(Math.hypot(a.f_82479_ - b.f_82479_, a.f_82480_ - b.f_82480_),
                          a.f_82481_ - b.f_82481_);
    }
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }
    private static void exact(Vec3 actual, Vec3 expected, String why) {
        check(actual != null && distance(actual, expected) <= EPS, why);
    }
    private static void source(String name, Camera c, Vec3 source, double expected) {
        Vec3 v = view(c);
        double before = distance(source, v);
        double after = distance(source, SoundFocus.locate(v));
        check(before > 16 && after < 16 && Math.abs(after - expected) <= EPS,
              "incorrect distance for " + name + ": " + before + " -> " + after);
        System.out.printf(Locale.ROOT, "%-23s %.4f -> %.4f blocks%n", name, before, after);
    }

    public static void main(String[] args) throws Exception {
        Camera start = focus(-5.125, 65.16, 3012.25);
        Camera next = focus(-4.875, 65.17, 3012.625);
        Camera otherFloor = focus(7.5, 96.16, 4021.75);
        Vec3 startView = view(start);
        Vec3 unrelated = new Vec3(-83.4, 71.1, 22.7);
        SoundFocus.clear();
        exact(SoundFocus.locate(startView), startView, "inactive view");
        track(start);
        check(SoundFocus.locate(null)==null, "null input");
        if (Boolean.getBoolean("embercrypt.traceKeepCameraAudio")) {
            exact(SoundFocus.locate(startView), startView, "audio bypass");
            SoundFocus.clear();
            System.out.println("PASS original listener bypass");
            return;
        }
        Vec3 listener = SoundFocus.locate(view(start));
        exact(listener, point(start,0,0,0), "current view");
        check(Math.abs(distance(listener, startView) - 26) < EPS, "camera displacement");
        exact(SoundFocus.locate(unrelated), unrelated, "unrelated view");
        exact(SoundFocus.locate(point(start,0,0,0)), listener, "already at focus");
        // Squall.phase places the rain on one of two diagonals and projects
        // thunder along a horizontal vector of length at most six.
        for (double side : new double[]{-2.75,2.75})
            source("rain " + side, start, point(start,side,1,-side), Math.sqrt(16.125));
        double nearest = Double.POSITIVE_INFINITY;
        for (int degrees = 0; degrees < 360; degrees++) {
            double a = Math.toRadians(degrees);
            Vec3 bolt = point(start,6*Math.cos(a),0,6*Math.sin(a));
            nearest = Math.min(nearest, distance(bolt, startView));
            check(Math.abs(distance(SoundFocus.locate(view(start)), bolt) - 6) <= EPS,
                  "thunder bearing " + degrees);
        }
        check(Math.abs(nearest - Math.hypot(Math.sqrt(2) * XZ - 6, Y)) <= EPS, "thunder minimum");
        double t = 6 / Math.sqrt(2);
        source("nearest thunder", start, point(start,t,0,t), 6);
        source("dock planks", start, point(start,2,0,-1), Math.sqrt(5));
        source("shore water", start, point(start,8,0,4.4), Math.hypot(8,4.4));
        source("nearby impact", start, point(start,-1,-.25,2), 2.25);

        // Force exactly one frame of audio latency, independent of scheduling.
        ExecutorService audio = Executors.newSingleThreadExecutor();
        CountDownLatch release = new CountDownLatch(1);
        try {
            track(start);
            Future<Vec3> delayed = audio.submit(() -> {
                if (!release.await(5,TimeUnit.SECONDS)) throw new AssertionError("render timeout");
                return SoundFocus.locate(startView);
            });
            track(next);
            release.countDown();
            exact(delayed.get(5,TimeUnit.SECONDS), point(start,0,0,0), "one-frame delayed view");
            exact(SoundFocus.locate(view(next)), point(next,0,0,0), "newest view");
            track(otherFloor);
            exact(SoundFocus.locate(view(otherFloor)), point(otherFloor,0,0,0), "new floor");
            Vec3 previous = SoundFocus.locate(view(next));
            check(distance(previous,view(next)) <= EPS || distance(previous,point(next,0,0,0)) <= EPS,
                  "delayed old floor mapped to destination");
            SoundFocus.clear();
            for (Camera c : new Camera[]{start,next,otherFloor}) {
                Vec3 original = view(c);
                Vec3 got = audio.submit(() -> SoundFocus.locate(original)).get(5,TimeUnit.SECONDS);
                exact(got,original,"stale camera after clear");
            }
            track(otherFloor);
            exact(SoundFocus.locate(view(next)),view(next),"old floor after clear and re-entry");
            exact(SoundFocus.locate(view(otherFloor)),point(otherFloor,0,0,0),"re-entry");
            Thread.sleep(850);
            exact(SoundFocus.locate(view(otherFloor)),view(otherFloor),"expired camera");
        } finally {
            release.countDown();
            audio.shutdownNow();
            SoundFocus.clear();
        }
        System.out.println("PASS focus, 360 thunder bearings, delayed frame, transition, reset, re-entry");
    }
}
