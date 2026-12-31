package io.embercrypt.client;

import io.embercrypt.*;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

/** Export the actual five campaign floor plans and render textures, without starting Minecraft. */
public final class Export {
    private static final int SEED = Moon.EXPEDITION | 8743;
    private static final String SHADERS = "/assets/embercrypt/shaders/passage/";
    static void buffer(Path path, ByteBuffer src) throws IOException {
        byte[] data = new byte[src.capacity()];
        src.duplicate().clear().get(data);
        Files.write(path, data);
    }
    static void rows(Path path, List<ShadeField.Row> rows) throws IOException {
        try(var out = Files.newBufferedWriter(path)) {
            for(var r : rows) out.write(r.x()+" "+r.y()+" "+r.z()+" "+r.width()+"\n");
        }
    }
    static void geometry(Path path, Atlas map, int gates) throws IOException {
        int center = Expedition.center(map);
        List<Arena.Cell> cells = new ArrayList<>(MoonCity.build(map));
        cells.addAll(MoonCity.shutters(map, gates == 0));
        if (!Moon.explore(map) && !Moon.storm(map)) {
            for (int side : new int[]{Moon.WEST, Moon.EAST}) {
                boolean closed = (gates & (1 << side)) == 0;
                if (!closed)
                    for (int i=0;i<MoonCity.span(map, side);i++) cells.addAll(MoonCity.segment(map,side,i));
                cells.addAll(TideGate.channel(map,side,closed));
            }
        }
        Map<String,String> blocks = new LinkedHashMap<>();
        for(var c : cells) {
            String key = c.x()+" "+(c.y()-96)+" "+(c.z()-center);
            if (c.block().equals("air")) blocks.remove(key);
            else blocks.put(key,c.block());
        }
        try (var out=Files.newBufferedWriter(path)) {
            for(var entry : blocks.entrySet()) out.write(entry.getKey()+" "+entry.getValue()+"\n");
        }
    }

    private static int visibleTexels(ByteBuffer mirror) {
        int count=0;
        for (int i=3;i<mirror.capacity();i+=4)
            if (mirror.get(i)!=0) count++;
        return count;
    }

    /** Simulate revisiting a district after opening west, east and both gates. */
    private static void check() {
        Atlas city=Atlas.generate(SEED,3);
        var key=new ShadeField.Key(SEED,3,0,-1);
        var init=ShadeField.bake(key,true);
        var water=LagoonMap.bake(city,0);
        var low=ShadeField.bake(key,false);
        if(low.lighting()!=null || !low.walls().isEmpty() || !low.rows().equals(init.rows()))
            throw new AssertionError("LOW should omit coloured lighting and walls, keeping floor rows");
        Set<Integer> flooded=new HashSet<>();
        for (int bits:new int[]{0,4,16,20}) {
            var mirror=LagoonMap.bake(city,bits);
            var shade=ShadeField.bake(new ShadeField.Key(SEED,3,bits,-1), true);
            if(visibleTexels(mirror)==0 || !flooded.add(mirror.hashCode()))
                throw new AssertionError("missing mirror update, gate bits "+bits);
            if(bits!=0 && (shade.rows().equals(init.rows()) || shade.pixels().equals(init.pixels())))
                throw new AssertionError("raised bridge not shaded, gate bits "+bits);
        }
        var again=ShadeField.bake(key,true);
        if(!again.pixels().equals(init.pixels()) || !again.lighting().equals(init.lighting()) ||
            !water.equals(LagoonMap.bake(city,0))) throw new AssertionError("nonrepeatable gate reset");
        System.out.println("PASS  four gate states, return to original bake, LOW receivers");
    }

    // Export the real Java settings, not a second copy of the palette in Python.
    // Reflection keeps this fixture usable against earlier test packages.
    static void styles(Path root) throws Exception {
        Path file=root.resolve("styles.txt");
        Class<?> dusk;
        try {
            dusk=Class.forName("io.embercrypt.client.Dusk");
        } catch(ClassNotFoundException baseline) {
            Files.deleteIfExists(file);
            return;
        }
        var resolve=dusk.getDeclaredMethod("resolve",int.class,int.class);
        try(var out=Files.newBufferedWriter(file)){
            for(int tier=0;tier<5;tier++)for(int mode=0;mode<5;mode++){
                Object p=resolve.invoke(null,tier,mode);
                if(p!=resolve.invoke(null,tier,mode)) throw new AssertionError("per-draw allocation");
                float sum=0;
                for(String channel:List.of("a","b","c","d")){
                    float value=dusk.getDeclaredField(channel).getFloat(p);
                    if(!(value>=0 && value<=1))throw new AssertionError("bad weight");
                    sum+=value;
                    out.write(value+" ");
                }
                if(Math.abs(sum-1)>.00001f)throw new AssertionError("unnormalized style");
                out.newLine();
            }
        }
    }

    public static void main(String[] args) throws Exception {
        var root = Files.createDirectories(Path.of(args[0]));
        styles(root);
        int runs = args.length>1 ? Integer.parseInt(args[1]) : 1;
        int opened = args.length>2 ? Integer.parseInt(args[2]) : 0;
        if(runs<1 || (opened&~20)!=0) throw new IllegalArgumentException("Use runs >= 1, gate state 0, 4, 16, or 20");
        for (String file : new String[]{"depthcue.frag","depthcue.vert","lagoon.frag","lagoon.vert","bloom.frag","world.vert","world.frag"}) {
            try (var in = Export.class.getResourceAsStream(SHADERS+file)) {
                if(in==null && file.startsWith("world.")){ Files.deleteIfExists(root.resolve(file));continue; }
                String glsl = new String(in.readAllBytes(),StandardCharsets.UTF_8);
                if(file.equals("depthcue.frag")) glsl=FireGloss.shader(glsl);
                Files.writeString(root.resolve(file),glsl);
            }
        }
        for (int run=1;run<=runs;run++) for (int tier=0;tier<5;tier++) {
            var dir=Files.createDirectories(root.resolve(Integer.toString(tier+1)));
            int gates=tier==3 ? opened : 0;
            Atlas map=Atlas.generate(SEED,tier);
            if(run==1) geometry(dir.resolve("cells.txt"), map, gates);
            var key = new ShadeField.Key(SEED,tier,gates,-1);
            long t0=System.nanoTime();
            var result=ShadeField.bake(key,true);
            long t1=System.nanoTime();
            var mirror=LagoonMap.bake(map,gates);
            long t2=System.nanoTime();
            System.out.printf(Locale.ROOT,"%d  %d  %s  shade %.3f ms  mirror %.3f ms%n",run,tier+1,Moon.district(SEED,tier),(t1-t0)*1e-6,(t2-t1)*1e-6);
            if(result.rows().isEmpty() || result.walls().isEmpty() || result.lighting()==null)
                throw new AssertionError("missing surface data");
            if(run==1) {
                rows(dir.resolve("rows.txt"),result.rows());
                rows(dir.resolve("walls.txt"),result.walls());
                buffer(dir.resolve("mirror.rgba"),mirror);
                buffer(dir.resolve("shade.rgba"),result.pixels());
                buffer(dir.resolve("irradiance.rgba"),result.lighting());
            }
        }
        if(args.length>3 && args[3].equals("check")) check();
    }
}
