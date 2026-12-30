package io.embercrypt;

import java.io.*;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import net.minecraftforge.fml.ModList;

/** Optional display integration. Keep any pack rules and leave the damage stream alone. */
final class NumberRules {
    private static boolean warned;
    private static WeakReference<Object> installed=new WeakReference<>(null);
    static String ensure(){
        if(!ModList.get().isLoaded("impactnumbers"))return "未加载跳字";
        try{
            return configure(Class.forName("io.github.seemfhu.impactnumbers.ImpactNumbers"));
        }catch(ReflectiveOperationException|LinkageError|IOException|RuntimeException ex){
            if(!warned)System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,"Could not install ImpactNumbers display rules",ex);
            warned=true;return "跳字接口异常";
        }
    }
    static synchronized String configure(Class<?> api)throws ReflectiveOperationException,IOException{
        var table=api.getDeclaredField("classifier");
        if(!table.trySetAccessible())return "跳字规则不可读";
        Object active=table.get(null);
        if(active==null){
            try(var input=NumberRules.class.getResourceAsStream("/embercrypt-elements.json")){
                if(input==null)throw new IOException("Missing elemental rules");
                String json=new String(input.readAllBytes(),StandardCharsets.UTF_8);
                if(table.get(null)==null){
                    api.getMethod("setDamageRules",String.class).invoke(null,json);
                    installed=new WeakReference<>(table.get(null));
                }
            }
            active=table.get(null);
        }
        if(active==null)return "跳字规则未生效";
        String label=installed.get()==active?"跳字 · 地牢元素表":"跳字 · 外部规则";
        // ImpactNumbers 0.1.15 queues standalone hits with a zero crit multiplier.
        // Never switch the pack's source or queue a second floating number.
        try{
            var scripted=api.getDeclaredField("scriptedDamage");
            if(scripted.getType()==boolean.class&&scripted.trySetAccessible())
                label+=scripted.getBoolean(null)?" · 脚本判暴":" · 独立模式无暴击标识";
        }catch(ReflectiveOperationException|RuntimeException ignored){
            // Other versions need only provide the classifier API.
        }
        return label;
    }
}
