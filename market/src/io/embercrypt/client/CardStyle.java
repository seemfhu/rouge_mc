package io.embercrypt.client;

import io.embercrypt.FireCard;
import net.minecraft.client.gui.GuiGraphics;

import static io.embercrypt.client.VaultHud.box;
import static io.embercrypt.client.VaultHud.label;
import static io.embercrypt.client.WaterHud.width;
import static io.embercrypt.client.WaterHud.fit;

/** Card families own the frame. Keywords own their own ink, independently of
 * family, current level, conversion, availability or selection state. */
final class CardStyle {
    private CardStyle() {}
    static final int ATTRIBUTE=0xff8ddcff, ECHO=0xffbda2ff, UNIQUE=0xffff995d,
        MARK=0xff62e7bb, GIFT=0xffffd871;

    static int tone(int id) {
        if (FireCard.talent(id)) return UNIQUE;
        if (FireCard.resonance(id)) return ECHO;
        if (FireCard.mark(id)) return MARK;
        if (FireCard.gift(id)) return GIFT;
        return ATTRIBUTE;
    }
    static int tagInk(String word) {
        return switch (word) {
            case "属性" -> 0xffffffff;
            case "法术" -> 0xffd998ff;
            case "火法" -> 0xffff7953;
            case "雷法" -> 0xffa7caff;
            case "通用" -> 0xffa8d9e4;
            case "恢复", "生存" -> 0xff9deab8;
            case "转化", "晋升 +1", "晋升+1" -> 0xffffdc97;
            case "条件未满足", "需集齐前置" -> 0xffff9c94;
            case "条件已满足" -> 0xff84f2b2;
            default -> 0xffd8e0ec;
        };
    }

    static String words(int form,int id) {
        if (FireCard.base(id)) return FireCard.spell(id)?"属性 · 法术":"属性 · 通用";
        if (FireCard.gift(id)) return "女神祝福 · 火法 · 联动";
        return FireCard.tags(form,id);
    }

    // Choose a compact gutter when a translated keyword is wide. Hide the
    // last optional descriptor before touching the number badge or card edge.
    static void draft(GuiGraphics g,int end,int y,int max,int id,String detail) {
        String family,element;
        if (FireCard.talent(id)) {family="专属";element="火法";}
        else if (FireCard.resonance(id)) {family="共鸣";element=id==14?"雷法":"火法";}
        else {family="属性";element=FireCard.spell(id)?"法术":"通用";}
        int used=width(family)+width(element)+15;
        if(!element.equals(detail)&&used+width(detail)+9<=max){
            end-=width(detail)+6;
            pill(g,end,y,detail);
            end-=3;
        }
        String right=fit(element,max-width(family)-15);
        int start=end-width(right)-6;
        pill(g,start,y,right);
        pill(g,start-9-width(family),y,family);
    }

    private static int pill(GuiGraphics g,int x,int y,String word) {
        int ink=tagInk(word),w=width(word)+6;
        box(g,x,y-2,w,12,0x29000000|(ink&0xffffff));
        label(g,x+3,y,word,ink);
        return w;
    }

    static void tags(GuiGraphics g,int cx,int y,int max,String tags) {
        String[] parts=tags.split(" · ");
        int n=parts.length,used=9*(n-1)+6;
        for(String part:parts)used+=width(part);
        if(used<=max){
            int x=cx-used/2;
            for(String part:parts)x+=pill(g,x,y,part)+3;
            return;
        }
        // Keep the progression/recipe hint on narrow screens, without padding.
        int total=used-6*n;
        while(n>1&&total>max){
            int i=n>2?n-2:n-1;
            total-=width(parts[i])+3;
            parts[i]=parts[--n];
        }
        int x=cx-Math.min(max,total)/2;
        for(int i=0;i<n;i++){
            String word=parts[i];
            label(g,x,y,fit(word,max),tagInk(word));
            x+=width(word)+3;
        }
    }

    // Two embers run around the inner bevel. Bounded draw count, no particles,
    // shader changes, secondary targets or per-frame geometry arrays.
    private static final int[] FIRE={0xfffff6c2,0xffffd160,0xffff962e,0xfff55e20,0xcced4417,0x88cf3118};
    static void flame(GuiGraphics g,int x,int y,int w,int h,int slot) {
        long t=System.nanoTime()/1_000_000L;
        flameAt(g,x,y,w,h,Math.floorMod(t+283L*slot,3200));
    }
    static void flameAt(GuiGraphics g,int x,int y,int w,int h,int phase) {
        if(w<18||h<18)return;
        int length=2*(w+h),head=length*phase/3200;
        for(int wave=0;wave<2;wave++){
            for(int i=FIRE.length-1;i>=0;i--){
                int p=Math.floorMod(head+wave*(w+h)-i*4,length);
                int depth=i==0?2:1;
                int size=4;
                // Draw in chunks of at most four GUI pixels across each corner.
                while(size>0){
                    int n;
                    if(p<w){n=Math.min(size,w-p);box(g,x+p,y,n,depth,FIRE[i]);}
                    else if(p<w+h){n=Math.min(size,w+h-p);box(g,x+w-depth,y+p-w,depth,n,FIRE[i]);}
                    else if(p<2*w+h){n=Math.min(size,2*w+h-p);box(g,x+2*w+h-p-n,y+h-depth,n,depth,FIRE[i]);}
                    else {n=Math.min(size,length-p);box(g,x,y+length-p-n,depth,n,FIRE[i]);}
                    size-=n;p=(p+n)%length;
                }
            }
        }
    }
}
