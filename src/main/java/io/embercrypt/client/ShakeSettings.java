package io.embercrypt.client;

import java.io.IOException;
import java.nio.file.*;
import java.util.Locale;
import java.util.Properties;
import net.minecraftforge.fml.loading.FMLPaths;

/** Private to this installation, independent of saves and other players. */
record ShakeSettings(Strength strength,boolean continuous,int minIntervalMs) {
    enum Strength {
        NORMAL("标准",1), SOFT("轻柔",.5), OFF("关闭",0), STRONG("强烈",1.45);
        final String label;
        final double gain;
        Strength(String label,double gain){this.label=label;this.gain=gain;}
    }
    static final ShakeSettings DEFAULT=new ShakeSettings(Strength.NORMAL,true,0);
    private static final System.Logger LOG=System.getLogger("embercrypt.shake");
    private static final String GUIDE="""
            EmberCrypt camera shake (client only)
            strength = normal | soft | off | strong (F10)
            continuous = true for repeated hits, false for first hit after a 220 ms gap (Shift+F10)
            minIntervalMs = 0..5000, minimum delay between kicks, 0 disables the delay
            """;
    static Path file(){return FMLPaths.CONFIGDIR.get().resolve("embercrypt-shake.properties");}
    ShakeSettings toggle(boolean combo){
        if(combo)return new ShakeSettings(strength,!continuous,minIntervalMs);
        var levels=Strength.values();
        return new ShakeSettings(levels[(strength.ordinal()+1)%levels.length],continuous,minIntervalMs);
    }
    static ShakeSettings load(Path file){
        var data=new Properties();
        try{
            if(Files.notExists(file)){DEFAULT.save(file);return DEFAULT;}
            try(var input=Files.newBufferedReader(file)){data.load(input);}
        }catch(IOException|IllegalArgumentException|SecurityException ex){
            LOG.log(System.Logger.Level.WARNING,"Using default camera settings",ex);
            return DEFAULT;
        }
        var strength=DEFAULT.strength;
        try{strength=Strength.valueOf(data.getProperty("strength","normal").strip().toUpperCase(Locale.ROOT));}
        catch(IllegalArgumentException ignored){}
        int interval=0;
        try{interval=Integer.parseInt(data.getProperty("minIntervalMs","0").strip());}
        catch(NumberFormatException ignored){}
        return new ShakeSettings(strength,!"false".equalsIgnoreCase(data.getProperty("continuous","true").strip()),
                Math.max(0,Math.min(5000,interval)));
    }
    boolean save(Path file){
        var data=new Properties();
        data.setProperty("strength",strength.name().toLowerCase(Locale.ROOT));
        data.setProperty("continuous",Boolean.toString(continuous));
        data.setProperty("minIntervalMs",Integer.toString(minIntervalMs));
        try{
            Files.createDirectories(file.getParent());
            try(var output=Files.newBufferedWriter(file)){data.store(output,GUIDE);}
            return true;
        }catch(IOException|SecurityException ex){
            LOG.log(System.Logger.Level.WARNING,"Could not save camera settings",ex);
            return false;
        }
    }
}
