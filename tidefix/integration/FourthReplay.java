package io.embercrypt.client;

import io.embercrypt.Journey;
import io.embercrypt.Moon;
import io.embercrypt.VaultNet;
import java.util.List;
import static io.embercrypt.client.Replay.check;
import static net.minecraftforge.client.event.RenderLevelStageEvent.Stage.*;
import static org.lwjgl.opengl.GL33C.*;

/** 3.2.0: fourth-floor manual challenge, revisit the market and return to the portal. */
public final class FourthReplay {
    private static VaultNet.Frame frame(int room, int node, int visited, Journey.Phase phase) {
        return new VaultNet.Frame(room, phase.ordinal(), 0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,
                                  null,null,0,0,0,0,0,null,Moon.EXPEDITION|789,node,visited);
    }

    private static void draw(Replay replay, VaultNet.Frame start, VaultNet.Frame end, int expected) throws Exception {
        int gates = replay.count("gateCalls");
        FloorTide.f = start;
        replay.tick++;
        read = draw = 7;
        depth = 33;
        replay.at(AFTER_SKY);
        replay.at(AFTER_CUTOUT_BLOCKS);
        read = 9;
        replay.at(AFTER_TRIPWIRE_BLOCKS);
        check(replay.count("gateCalls") == gates, "portal drawn on foreign read target");
        FloorTide.f = end;
        read = 7;
        replay.at(AFTER_LEVEL);
        replay.at(AFTER_LEVEL);
        check(replay.count("gateCalls") == gates+expected,
              "portal count for nodes "+start.node()+" -> "+end.node()+" / "+end.phase());
    }

    public static void main(String[] args) throws Exception {
        int first = Moon.mark(Moon.mark(Moon.mark(0,0),1),2);
        int cleared = Moon.mark(Moon.mark(first,3),6);
        var gate = frame(10,2,first,Journey.Phase.OPEN);
        var arena = frame(11,6,first,Journey.Phase.COMBAT);
        var exit = frame(11,6,cleared,Journey.Phase.OPEN);
        var market = frame(11,3,cleared,Journey.Phase.OPEN);
        var rising = frame(11,6,cleared,Journey.Phase.RISE);
        check(FireGateMenu.automatic(3,gate)==-1, "auto path did not pause");
        check(FireGateMenu.options(List.of(),gate,2).contains(6), "challenge absent");
        check(FireGateMenu.options(List.of(),exit,6).containsAll(List.of(3,7)), "market or next floor absent");
        check(FireGateMenu.options(List.of(),market,3).contains(6), "return absent");
        var replay = new Replay();
        draw(replay,gate,gate,0);
        draw(replay,arena,arena,1); // closed gate
        draw(replay,exit,exit,1);
        draw(replay,exit,market,0);
        draw(replay,market,market,0);
        draw(replay,exit,exit,1);
        draw(replay,exit,rising,0);
        System.out.println("PASS fourth floor manual routes and 7 split-target portal scenarios");
    }
}
