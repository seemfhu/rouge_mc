package io.embercrypt;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Geometry checks can run on a stock JVM. Construction checks use the offline API stubs. */
public final class StageCheck {
    private record Cell(int x, int y, int z) {}

    private static final Set<String> PALETTE = Set.of(
            "black_concrete", "gray_concrete", "deepslate_tiles", "polished_deepslate",
            "polished_blackstone", "gilded_blackstone", "waxed_exposed_cut_copper",
            "waxed_cut_copper", "waxed_copper_block", "gold_block", "ochre_froglight",
            "barrier", "bedrock");
    private static final Map<Cell, String> GRID = new HashMap<>();

    private static void require(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static String get(int x, int y, int z) {
        return GRID.getOrDefault(new Cell(x,y,z), "air");
    }

    private static void expect(int x, int y, int z, String id) {
        String actual = get(x,y,z);
        if (!actual.equals(id))
            throw new AssertionError(new Cell(x,y,z) + " wanted " + id + ", saw " + actual);
    }

    private static boolean path(int x, int z) {
        return Math.hypot(x,z) <= 48.5 || (Math.abs(x) <= 4 && z >= 49 && z <= 71);
    }

    private static void checkFloor() {
        int disc = 0, bridge = 0, label = 0;
        for (int z = -48; z <= 71; z++) for (int x = -48; x <= 48; x++) {
            if (!path(x,z)) continue;
            String tile = get(x,79,z);
            require(!tile.equals("air") && !tile.equals("barrier"), "open floor at " + x + "," + z);
            if (z <= 48) {
                disc++;
                if (Math.hypot(x,z) <= 6.5) {
                    label++;
                    if (x == 0 && z == 0) expect(x,79,z,"black_concrete");
                    else require(tile.contains("copper"), "label gap");
                } else require(!tile.contains("copper"), "label spill");
            } else bridge++;
            for (int y = 80; y <= 102; y++) expect(x,y,z,"air");
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (path(x + dx,z + dz)) continue;
                for (int y = 80; y <= 82; y++) expect(x + dx,y,z + dz,"barrier");
            }
        }
        require(disc == 7393 && bridge == 207 && label == 137, "floor or label area");
        for (int side : new int[]{-1,1})
            for (int z = 49; z <= 71; z += 4) expect(5*side,79,z,"ochre_froglight");
    }

    private static void checkStage() {
        for (int z = -64; z <= -49; z++) for (int x = -29; x <= 29; x++) {
            require(!get(x,81,z).equals("air"), "stage gap");
            if (Math.abs(x) <= 13 && z >= -58 && z <= -51) {
                require(!get(x,84,z).equals("air"), "console gap");
                for (int y = 85; y <= 102; y++) expect(x,y,z,"air");
            }
        }
        for (int x = -9; x <= 9; x++) for (int y = 87; y <= 105; y++)
            for (int z = -60; z <= -59; z++) expect(x,y,z,"air");
        for (int s : new int[]{-1,1}) {
            for (int x : new int[]{18,25}) {
                int count = x == 18 ? 3 : 2;
                for (int i = 0; i < count; i++) {
                    int y = 85 + 7*i;
                    expect(x*s,y,-51,"waxed_cut_copper");
                    for (int sign : new int[]{-1,1}) {
                        expect(x*s + 2*sign,y,-51,"gold_block");
                        expect(x*s,y + 2*sign,-51,"gold_block");
                        expect(x*s + 3*sign,y + 3,-51,"ochre_froglight");
                    }
                }
                expect(x*s,82 + 7*count,-51,"air");
            }
            for (int dx = -2; dx <= 2; dx += 2) expect(s*46 + dx,101,-39,"ochre_froglight");
            int channels = 0, highest = 0;
            for (int x = 1; x <= 29; x++) {
                if (get(s*x,82,-61).equals("air")) continue;
                channels++;
                int y = 82;
                while (!get(s*x,y,-61).equals("air")) {
                    require(!get(s*x,y,-62).equals("air"), "spectrum backing");
                    expect(s*x,y,-60,"air");
                    y++;
                }
                highest = Math.max(highest,y - 1);
            }
            require(channels == 20 && highest == 99, "spectrum profile");
        }
    }

    private static void checkStands() {
        for (int side : new int[]{-1,1}) {
            int spectators = 0;
            for (int x = 0; x <= 72; x++) for (int z = -40; z <= 40; z++) {
                double r = Math.hypot(x,z);
                if (r < 55 || r > 72 || Math.toDegrees(Math.atan2(Math.abs(z),x)) > 33) continue;
                int row = Math.min(6, (int) Math.round((r - 56)/2.42));
                int top = 80 + row;
                require(!get(x*side,top,z).equals("air"), "bleacher gap");
                if (!get(x*side,top + 2,z).equals("air")) {
                    require(!get(x*side,top + 1,z).equals("air"), "floating head");
                    spectators++;
                }
                expect(x*side,top + 3,z,"air");
            }
            require(spectators == 351, "spectators per side " + spectators);
        }
    }

    private static void checkConnected() {
        // The stage shares its skirt with the disc. Only the two towers and
        // two stands are detached from it. Exclude invisible collision blocks.
        Set<Cell> remaining = new HashSet<>(GRID.keySet());
        remaining.removeIf(p -> GRID.get(p).equals("barrier"));
        var queue = new ArrayDeque<Cell>();
        int[][] offsets = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        for (Cell start : new Cell[]{new Cell(0,79,0),
                new Cell(-46,79,-40),new Cell(46,79,-40),
                new Cell(-56,80,0),new Cell(56,80,0)}) {
            require(remaining.remove(start), "missing or merged structure " + start);
            queue.add(start);
            while (!queue.isEmpty()) {
                Cell p = queue.remove();
                for (int[] offset : offsets) {
                    Cell next = new Cell(p.x + offset[0], p.y + offset[1], p.z + offset[2]);
                    if (remaining.remove(next)) queue.add(next);
                }
            }
        }
        if (!remaining.isEmpty()) throw new AssertionError("detached block " + remaining.iterator().next());
    }

    public static void main(String[] args) throws Exception {
        EncoreStage.layout((x,y,z,id) -> {
            require(PALETTE.contains(id), id);
            require(Math.abs(x) <= 72 && z >= -64 && z <= 72 && y >= 79 && y <= 102,
                    "outside stage bounds");
            Cell cell = new Cell(x,y,z);
            if (GRID.putIfAbsent(cell,id) != null) throw new AssertionError("overlap " + cell);
        });
        require(GRID.size() < 50000, "placement budget");
        checkFloor();
        checkStage();
        checkStands();
        checkConnected();
        if (args.length > 0 && args[0].equals("--tsv")) {
            EncoreStage.layout((x,y,z,id) -> System.out.println(x+"\t"+y+"\t"+z+"\t"+id));
            return;
        }
        System.out.printf("Stage geometry OK: %,d unique blocks, 7393+207 walkable, 702 spectators, "
                        + "%d invisible barriers, %d static lights%n", GRID.size(),
                GRID.values().stream().filter("barrier"::equals).count(),
                GRID.values().stream().filter("ochre_froglight"::equals).count());
        if (args.length > 0 && args[0].equals("--geometry")) return;
        try {
            Class.forName("net.minecraft.server.level.ServerLevel");
        } catch (ClassNotFoundException noGameStubs) {
            return;
        }
        BuildCheck.run();
    }

    /** Exercise the same-world cache, save reload and interrupted build recovery. */
    private static final class BuildCheck {
        private static final class World extends net.minecraft.server.level.ServerLevel {
            final Map<net.minecraft.core.BlockPos,net.minecraft.world.level.block.state.BlockState> blocks;
            int reads, writes, stopAfter = -1;
            World(World saved) { blocks = saved == null ? new HashMap<>() : saved.blocks; }

            @Override public net.minecraft.world.level.block.state.BlockState m_8055_(
                    net.minecraft.core.BlockPos pos) {
                reads++;
                return blocks.get(pos);
            }
            @Override public boolean m_7731_(net.minecraft.core.BlockPos pos,
                    net.minecraft.world.level.block.state.BlockState state, int flags) {
                require(flags == 18, "unexpected physics updates");
                if (writes++ == stopAfter) return false;
                return blocks.put(pos,state) != state;
            }
        }

        static void run() {
            var old = net.minecraftforge.registries.ForgeRegistries.BLOCKS;
            Map<String,net.minecraft.world.level.block.Block> registry = new HashMap<>();
            try {
                net.minecraftforge.registries.ForgeRegistries.BLOCKS = id ->
                        registry.computeIfAbsent(id.toString(), k -> new net.minecraft.world.level.block.Block());
                World first = new World(null);
                EncoreStage.build(first);
                require(first.writes == GRID.size() && first.reads == 1, "first visit");
                EncoreStage.build(first);
                require(first.writes == GRID.size() && first.reads == 1, "hot cache");
                World loaded = new World(first);
                EncoreStage.build(loaded);
                require(loaded.writes == 0 && loaded.reads == 1, "reopened save");
                World other = new World(null);
                other.stopAfter = 1000;
                try {
                    EncoreStage.build(other);
                    throw new AssertionError("failed placement was ignored");
                } catch (IllegalStateException expected) {
                    require(other.blocks.size() == 1000, "unexpected partial size");
                }
                EncoreStage.build(other);
                require(first.blocks.equals(other.blocks), "partial stage recovery");
                System.out.println("Stage persistence OK: zero writes on re-entry and reload, retry OK");
            } finally {
                net.minecraftforge.registries.ForgeRegistries.BLOCKS = old;
            }
        }
    }
}
