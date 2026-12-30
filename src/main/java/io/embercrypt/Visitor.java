package io.embercrypt;

import static io.embercrypt.Arena.*;

/** One ornamental guest in the chosen service room. Never joins the guard or loot lists. */
enum Visitor {
    FOX("赤狐","fox",",Type:\"red\""),
    GOAT("岩羊","goat",""),
    LLAMA("驮货羊驼","llama",",Variant:1"),
    PARROT("蓝羽鹦鹉","parrot",",Variant:1"),
    CAT("书猫","cat",",variant:\"minecraft:tabby\""),
    FROG("泉蛙","frog",",variant:\"minecraft:temperate\""),
    RABBIT("墨兔","rabbit",",RabbitType:2");

    final String label,body,extra;
    Visitor(String label,String body,String extra){this.label=label;this.body=body;this.extra=extra;}
    static Visitor at(Branch role){
        return switch(role){
            case CAMP -> FOX;
            case FORGE -> GOAT;
            case SHOP -> LLAMA;
            case STORM -> PARROT;
            case ARCHIVE -> CAT;
            case WELL -> FROG;
            case BARGAIN -> RABBIT;
            default -> throw new IllegalArgumentException("combat room");
        };
    }
    static int x(int side){return side*ISLE+2;}
    static int z(int id,int origin){return origin+center(id)+1;}
    String summon(int id,int origin,int side,double rise){
        return placed(id,origin,x(side),z(id,origin),rise);
    }
    String placed(int id,int origin,int x,int z,double rise){
        return "summon minecraft:"+body+" "+(x+.5)+" "+(height(id)+1+rise)+" "+(z+.5)+
            " {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Invulnerable:1b,Silent:1b,Rotation:[25f,0f],"+
            "Tags:[\"ec_visitor_"+id+"\",\"ec_run_"+origin+"\"],"+
            "CustomName:'{\"text\":\""+label+"\",\"color\":\"aqua\"}'"+extra+"}";
    }
}
