package io.embercrypt.client;

import io.embercrypt.FireView;
import io.embercrypt.VaultKeys;
import io.embercrypt.VaultNet.Frame;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.WaterHud.*;
import static io.embercrypt.client.FireHud.*;
import static java.lang.Math.*;

/** A fourth choice is a real card. Action 3 still means reroll, so card four uses 10. */
final class HarborDraft {
    private HarborDraft(){}
    static int action(int slot){return slot==3?10:slot;}
    static boolean special(FireView v){
        return v!=null&&v.pending<0&&!v.shopping&&v.hand!=null&&v.hand.length>0&&
            (v.mode<=2&&v.price<0||v.mode<=1&&v.hand.length==4);
    }
    static int shortcut(FireView v,int key){
        if(!special(v))return -1;
        if(key==VaultKeys.REROLL&&v.price<0)return 3;
        if(v.mode==2&&key==DRAFT)return 19;
        if(key==52&&v.mode<=1&&v.hand.length==4)return action(3);
        return -1;
    }
    static void key(int key,Frame f){
        if(f!=null&&f.offer()>0&&LanternDeck.key(match(f),key))return;
        FireHud.key(key,f);
    }
    static void draft(GuiGraphics g,int w,int h,int px,int py,FireView v){
        LanternDeck.draw(g,w,h,px,py,v);
    }
}
