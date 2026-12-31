package io.embercrypt.client;

import io.embercrypt.VaultNet;
import java.nio.file.*;
import java.io.IOException;
import net.minecraftforge.fml.loading.FMLPaths;

/** 3.2.0 client-only trace. Counts submissions. GL state and link preflight only. No network. */
final class RenderTrace {
    static final long START=System.nanoTime();
    private static long next=START;
    private static int room=-1,node=-1,phase=-1,early,late,end,locks,gateCalls,front,rain,drops,bolt,cloud,film,veils,checks;
    private static int rainSounds,thunderSounds,harbourSounds,water,phases;
    private static String audio="-",quality="-";
    static void soundSettings(boolean rainOff,boolean thunderOff,boolean failed){
        phases++;
        audio=failed?"previous-error":rainOff?(thunderOff?"disabled":"thunder-only"):(thunderOff?"rain-only":"enabled");
    }
    static void menu(Object screen){if(screen!=null)audio="menu-open";}
    static void sound(String id){
        switch(id){
            case "entity.lightning_bolt.thunder" -> thunderSounds++;
            case "weather.rain", "weather.rain.above" -> rainSounds++;
            default -> harbourSounds++;
        }
    }
    static void track(io.embercrypt.Navigation.Camera c,double x,double y,double z){SoundFocus.track(c,x,y,z);}
    static void resetHearing(){SoundFocus.clear();LatePass.resetAll();}
    static void portalCheck(){StageProbe.check(2);}
    static void water(){water++;}
    static void quality(Object q){if(q instanceof Enum<?> e)quality=e.name();}
    private static String gate="-",fog="-",weather="-",lens="-",target="-";
    private static boolean second, seen, broken;
    private static Path file;
    private static int lines;
    private static String last="";
    private static long repeat;
    private static String detail(String tag){return "target".equals(tag)?target:tag;}
    static void target(String t){target=t;}
    static void scene(VaultNet.Frame f){
        if(f!=null){
            room=f.room(); node=f.node(); phase=f.phase();
            seen=true;
        }
    }
    static void veil(boolean paused){checks++; if(paused)veils++;}
    static void sky(){film++;}
    static void clouds(){cloud++;}
    static void lock(){locks++;}
    static void gate(String tag){gate=detail(tag);}
    static void gateDraw(){gate="submitted";gateCalls++;LatePass.submitted(true);}
    static void pass(boolean secondPass){second=secondPass; StageProbe.check(secondPass?1:0);}
    static void storm(String tag){if(second)weather=detail(tag);else fog=detail(tag);}
    private static String candidate;
    static void activeCandidate(String tag){candidate=tag;}
    static void activeResult(boolean good){if(!good)storm(candidate);}
    static void stormDraw(){storm("submitted");if(second){rain++;LatePass.submitted(false);}else front++;}
    static void lens(String tag){lens=tag;}
    static void drop(){drops++;lens="submitted";}
    static void bolt(){bolt++;}
    static void stage(Object s,Object c,Object t,Object e){
        if(broken)return;
        if(s==c)early++;
        else if(s==t)late++;
        else if(s==e){end++; StageProbe.check(3);}
        else return;
        long now=System.nanoTime();
        if(now<next)return;
        next=now+2_000_000_000L;
        try{
            if(seen || file==null) flush(now);
        }catch(LinkageError|RuntimeException|IOException x){
            broken=true;
            System.err.println("[EC-TRACE] Cannot write diagnostic file ("+x.getClass().getSimpleName()+")");
        }
        gate=fog=weather=lens=audio=quality="-";
        phases=rainSounds=thunderSounds=harbourSounds=water=0;
        early=late=end=locks=gateCalls=front=rain=drops=bolt=cloud=film=checks=veils=0;
        seen=false;
    }
    private static void flush(long now) throws IOException {
        if(file==null){
            Path dir=FMLPaths.GAMEDIR.get().resolve("logs");
            Files.createDirectories(dir);
            file=dir.resolve("embercrypt-render.log");
            if(Files.isSymbolicLink(file))throw new IOException();
            if(Files.exists(file) && Files.size(file)>1024*1024)file=dir.resolve("embercrypt-render-"+System.currentTimeMillis()+".log");
            write("--- 3.2.0 TideFix | 2s samples | draw counts indicate submissions, not final pixels | prior attempts retained ---");
        }
        if(!seen)return;
        String status="floor="+(room<0?-1:room/3+1)+" room="+room+" node="+node+" phase="+phase+
            " light="+quality+" audio="+audio+" gate="+gate+" fog="+fog+" rain="+weather+" lens="+lens+" "+StageProbe.summary();
        String key=status+" "+(early>0)+" "+(late>0)+" "+(end>0)+" "+(cloud>0)+" "+(film>0)+" "+(veils>0)+" "+(rainSounds>0)+" "+(water>0)+" "+(harbourSounds>0)+" "+(gateCalls>0)+" "+(rain>0)+" "+(drops>0);
        if(!key.equals(last) || now>=repeat || bolt>0 || thunderSounds>0){
            String counts=" stages[cutout,tripwire,end]="+early+","+late+","+end+
                " submitted[locks,gate,fog,rain,drops,bolt]="+locks+","+gateCalls+","+front+","+rain+","+drops+","+bolt+
                " water="+water+" audioTicks="+phases+" soundCalls[rain,thunder,harbour]="+rainSounds+","+thunderSounds+","+harbourSounds+SoundFocus.summary()+
                " veilChecks="+veils+"/"+checks+" clouds="+cloud+" skywakeReturn="+film+LatePass.summary();
            write("+"+((now-START)/1000000)+"ms "+status+counts);
            last=key;repeat=now+12_000_000_000L;
        }
    }
    private static void write(String line) throws IOException{
        if(lines++>=1500){broken=true;return;}
        Files.writeString(file,line+System.lineSeparator(),StandardOpenOption.CREATE,StandardOpenOption.APPEND,LinkOption.NOFOLLOW_LINKS);
        System.out.println("[EC-TRACE] "+line);
    }
}
