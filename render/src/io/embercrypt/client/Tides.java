package io.embercrypt.client;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Properties;
import net.minecraftforge.fml.loading.FMLPaths;

/** Read once on first client use. Colours accept hex digits only. Changes do
 * not affect collision, the ACTIVE predicate, level transitions or the server. */
final class Tides {
    private static final String NAME="embercrypt-tides.properties";
    private static final Properties choices=read();
    private static Properties read(){
        try {
            Path config=FMLPaths.CONFIGDIR.get().resolve(NAME);
            if(Files.notExists(config)){
                try(var template=Tides.class.getResourceAsStream("/assets/embercrypt/"+NAME)){
                    if(template!=null)Files.copy(template,config);
                }
            }
            try(var in=Files.newBufferedReader(config,StandardCharsets.UTF_8)){
                var p=new Properties();
                p.load(in);
                return p;
            }
        }catch(NoClassDefFoundError offline){
            // Map export tests run without a game directory.
        }catch(IOException|RuntimeException|LinkageError ex){
            System.getLogger("embercrypt.tides").log(System.Logger.Level.WARNING,"Using built-in effects",ex);
        }
        return new Properties();
    }
    static boolean disabled(String key,String legacy){
        return Boolean.getBoolean("embercrypt."+legacy)||
                "false".equalsIgnoreCase(choices.getProperty(key,"true").trim());
    }
    static float seconds(String key,float fallback,float max){
        try{
            float v=Float.parseFloat(choices.getProperty(key,""));
            if(v>=.1f && v<=max)return v;
        }catch(NumberFormatException ignored){}
        return fallback;
    }
    private static String colour(String text,String key){
        String rgb=choices.getProperty(key,"").trim();
        if(!rgb.matches("[0-9A-Fa-f]{6}"))return text;
        int n=Integer.parseInt(rgb,16);
        String marker="/*"+key+"*/";
        int pos=text.indexOf(marker);
        if(pos<0)return text;
        int end=text.indexOf(')',pos);
        if(end<0)return text;
        return text.substring(0,pos)+"vec3("+((n>>16)/255f)+","+((n>>8&255)/255f)+","+((n&255)/255f)+")"+text.substring(end+1);
    }
    static String paint(String glsl){
        for(String key:new String[]{"gate.water","gate.brass","gate.amethyst","portal.water","portal.gold","petal.tint"})
            glsl=colour(glsl,key);
        return glsl;
    }
}
