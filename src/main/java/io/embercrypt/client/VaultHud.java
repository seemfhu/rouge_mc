package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import static java.lang.Math.*;
import static io.embercrypt.client.CollectionBook.*;

/** All measurements are scaled GUI pixels. The overlay never grabs focus from a vanilla screen. */
final class VaultHud {
    static final int INK=0xe60c131e, GOLD=0xffffc875, MINT=0xff78eddf, WHITE=0xfff2f6fa, DIM=0xffa9bbcd;
    static void box(GuiGraphics g,int x,int y,int w,int h,int color){
        if(h>0&&w>0)g.m_280509_(x,y,x+w,y+h,color);
    }
    static void label(GuiGraphics g,int x,int y,String text,int color){
        g.m_280488_(Minecraft.m_91087_().f_91062_,text,x,y,color);
    }
    static int sx(int w,double nx){return (int)round((nx+1)*w/2);}
    static int sy(int h,double ny){return (int)round((ny+1)*h/2);}
    private static void gem(GuiGraphics g,int x,int y,int size,int c){
        for(int j=-size;j<=size;j++){
            int d=size-abs(j);
            box(g,x-d,y+j,2*d+1,1,c);
        }
    }
    static void mark(GuiGraphics g,Camera camera,Point p,int color){
        Point q=camera.project(p.x(),VaultView.markerHeight(p),p.z());
        int x=sx(g.m_280182_(),q.x()),y=sy(g.m_280206_(),q.z());
        for(int i=-3;i<=3;i++){
            int d=6-2*abs(i);box(g,x-d-1,y+i,3,1,color);box(g,x+d-1,y+i,3,1,color);
        }
        box(g,x-1,y-1,3,2,WHITE);
    }
    static void foe(GuiGraphics g,Camera camera,Entity foe,VaultNet.Frame f){
        Point p=camera.project(foe.m_20185_(),foe.m_20188_()+.6,foe.m_20189_());
        int x=sx(g.m_280182_(),p.x()),y=sy(g.m_280206_(),p.z());
        int w=f.maximum()>100?40:23;
        if(f.stats().focused()){
            box(g,x-w/2-4,y-2,2,7,MINT);box(g,x+w/2+2,y-2,2,7,MINT);
        }
        box(g,x-w/2-1,y-1,w+2,5,INK);
        box(g,x-w/2,y,(int)round(w*min(1,f.life()/(double)max(1,f.maximum()))),3,0xffff6855);
        box(g,x-2,y+5,5,1,GOLD);box(g,x-1,y+6,3,1,GOLD);box(g,x,y+7,1,1,GOLD);
    }
    private static int card(int w){return max(70,min(117,(w-24)/3));}
    static boolean fourthChoice(int offer){
        if(offer==VaultNet.PATH)return true;
        return offer!=VaultNet.STYLE&&!Spec.draft(offer)&&!Study.draft(offer)&&!Sigil.draft(offer)
            &&(!Rune.draft(offer)||!Rune.refreshed(offer))&&!Formation.refreshed(offer);
    }
    static int hover(int w,int h){
        if(w<1||h<1)return -1;
        int a=card(w),left=(w-a*3)/2,y=h/2-56;
        int offer=VaultNet.frame()==null?0:VaultNet.frame().offer();
        if(Spec.draft(offer))return SpecPanel.hover(w,h,offer);
        if(offer==VaultNet.PATH||Study.draft(offer))return PathPanel.hover(w,h,offer==VaultNet.PATH);
        int px=sx(w,VaultView.u),py=sy(h,VaultView.v);
        if(abs(px-w/2)<56&&py>=y+82&&py<y+101)return fourthChoice(offer)?3:-1;
        int top=Formation.draft(offer)?y-10:y;
        for(int i=0;i<3;i++)
            if(px>=left+a*i+2&&px<left+a*(i+1)-2&&py>=top&&py<y+75)return i;
        return -1;
    }
    private static void runeChoices(GuiGraphics g,int w,int h,VaultNet.Frame f){
        int active=hover(w,h),a=card(w),left=(w-3*a)/2,y=h/2-56;
        box(g,0,0,w,h,0xbf070c16);
        centered(g,w/2,y-25,"技能强化  ·  三选一",GOLD);
        Rune preview=Rune.card(f.offer(),active);
        String hint=preview==null?"点击卡片或按 1 / 2 / 3 选择":preview.hint();
        centered(g,w/2,y-12,hint,preview==null?DIM:preview.color);
        for(int i=0;i<3;i++){
            Rune rune=Rune.card(f.offer(),i);
            if(rune==null)continue;
            int x=left+i*a+2,b=a-4,c=x+b/2,hue=rune.color,n=rune.rank(f.runes());
            boolean hot=i==active;
            box(g,x,y,b,75,hot?hue:0xff475968);
            box(g,x+1,y+1,b-2,73,hot?0xff24394c:0xff101b2a);
            box(g,x,y,b,2,hue);
            label(g,x+6,y+6,""+(i+1),hot?WHITE:DIM);
            icon(g,16+rune.ordinal(),c-10,y+3,20);
            label(g,c-18,y+24,rune.title,hue);
            for(int j=0;j<3;j++)box(g,c-17+12*j,y+36,10,2,j<n?hue:j==n?WHITE:0xff40516b);
            centered(g,c,y+44,rune.detail,DIM);
            centered(g,c,y+58,rune.benefit(n+1),WHITE);
            boolean match=rune.supports(f.sigils(),f.skills().skill(),f.skills().reserve());
            label(g,x+b-22,y+6,match?"契合":(n+1)+"级",match?GOLD:hue);
        }
        box(g,w/2-56,y+82,112,19,active==3?0xff385060:INK);
        boolean used=Rune.refreshed(f.offer());
        centered(g,w/2,y+87,(used?"已重抽  ·  余 ":VaultKeys.REROLL_NAME+" 重抽 8 金 · 余 ")+f.coins(),used||f.coins()<8?DIM:GOLD);
    }
    private static void sigilChoices(GuiGraphics g,int w,int h,VaultNet.Frame f){
        int active=hover(w,h),a=card(w),left=(w-3*a)/2,y=h/2-56;
        box(g,0,0,w,h,0xcc060b17);
        centered(g,w/2,y-25,"选择契印  ·  三选一",GOLD);
        boolean blood=Sigil.sacrifice(f.offer());
        centered(g,w/2,y-12,blood?"血祭坛  ·  本局生命上限减 1 心":"本局有效  ·  可与强化叠加",blood?0xffff9099:MINT);
        for(int i=0;i<3;i++){
            var s=Sigil.card(f.offer(),i);if(s==null)continue;
            int x=left+i*a+2,b=a-4,c=x+b/2;
            frame(g,x,y,b,75,i==active?0xff303951:0xff111d2d,i==active?WHITE:s.color);
            box(g,x+4,y+1,b-8,1,s.color);
            label(g,x+6,y+7,""+(i+1),s.color);icon(g,s.icon,c-12,y+4,24);
            if(s.supports(f))label(g,x+b-22,y+7,"契合",GOLD);
            centered(g,c,y+31,s.title,s.color);centered(g,c,y+45,s.first,WHITE);centered(g,c,y+59,s.second,DIM);
        }
        var current=Sigil.card(f.offer(),active);
        centered(g,w/2,y+84,current==null?"点击卡片或按 1 / 2 / 3 选择":current.description,DIM);
    }
    private static void centered(GuiGraphics g,int cx,int y,String text,int tint){
        int width=0;
        for(int i=0;i<text.length();i++){
            char ch=text.charAt(i);
            width+=ch==' '?4:ch<256?6:9;
        }
        label(g,cx-width/2,y,text,tint);
    }
    private static int previewOffer,previewSlot=-1,recipeOffset;
    private static void previewFocus(int offer,int slot){
        if(offer!=previewOffer||slot!=previewSlot){
            previewOffer=offer;previewSlot=slot;recipeOffset=0;
        }
    }
    static void browseRecipes(int width,int height,int direction){
        int offer=VaultNet.frame().offer(),slot=hover(width,height);
        if(Formation.card(offer,slot)==null)return;
        previewFocus(offer,slot);recipeOffset+=direction;
    }
    private static void recipePreview(GuiGraphics g,int cx,int y,Formation star,int ranks){
        var unlocks=Fusion.unlockedBy(star,ranks);
        var choices=unlocks.isEmpty()?Fusion.forStar(star):unlocks;
        int first=unlocks.isEmpty()?choices.indexOf(nearest(star,ranks)):0;
        int index=floorMod(first+recipeOffset,choices.size());
        var recipe=choices.get(index);
        String kind=recipe.triple()?"三重":"双重";
        String status=!unlocks.isEmpty()?"解锁":recipe.active(ranks)?"已有":"可组";
        centered(g,cx,y,star.timed()?star.detail:star.trigger+"可提前释放  ·  "+star.detail,WHITE);
        centered(g,cx,y+13,status+kind+"  ·  "+recipe.title+"  ·  "+recipe.effect,recipe.triple()?GOLD:MINT);
        var parts=new java.util.StringJoiner(" + ");
        for(var item:recipe.parts)parts.add(item.title);
        String navigation=choices.size()>1?"←  "+(index+1)+"/"+choices.size()+"  →    ":"";
        centered(g,cx,y+26,navigation+parts,DIM);
    }
    static void formationChoices(GuiGraphics g,int w,int h,VaultNet.Frame f){
        int active=hover(w,h),a=card(w),left=(w-3*a)/2,y=h/2-56,cx=w/2,ranks=f.formations();
        previewFocus(f.offer(),active);
        box(g,0,0,w,h,0xdf070b18);
        for(int side:new int[]{-1,1}){
            box(g,cx+side*82-25,y-34,51,1,0xff906c46);
            gem(g,cx+side*57,y-34,2,GOLD);
        }
        centered(g,cx,y-38,"被动技能  ·  三选一",GOLD);
        centered(g,cx,y-24,"第 "+(1+f.room()/3)+" 层   ·   免法力   ·   B 自动战斗按冷却释放",DIM);
        for(int i=0;i<3;i++){
            var star=Formation.card(f.offer(),i);if(star==null)continue;
            int x=left+i*a+2,b=a-4,c=x+b/2,n=star.rank(ranks);
            var unlocks=Fusion.unlockedBy(star,ranks);
            boolean hot=active==i,opens=!unlocks.isEmpty();
            var recipe=opens?unlocks.get(0):nearest(star,ranks);
            int hue=star.color,tint=recipe.triple()?GOLD:MINT,edge=hot?WHITE:opens?tint:hue;
            frame(g,x,y-10,b,85,hot?0xff24364e:0xff111b2c,edge);
            box(g,x+4,y-9,b-8,1,hue);
            label(g,x+6,y-4,""+(i+1),hue);
            icon(g,star.icon,c-11,y-6,22);
            var major=f.skills().major();var minor=f.skills().minor();
            Spec partner=major!=Spec.NONE&&star==major.partner?major:
                    minor!=Spec.NONE&&star==minor.partner?minor:Spec.NONE;
            boolean match=partner!=Spec.NONE&&!partner.aligned(ranks,f.relics());
            String tag=match?"契合":n>0?"强化":!opens?"新增":recipe.triple()?"三重":"双重";
            label(g,x+b-23,y-4,tag,match?GOLD:n>0?MINT:opens?tint:DIM);
            centered(g,c,y+16,star.title,hue);
            for(int j=0;j<3;j++)box(g,c-17+12*j,y+28,10,2,j<n?hue:j==n?WHITE:0xff40516b);
            centered(g,c,y+34,star==Formation.LANCE?star.trigger:"自动  "+star.interval(n+1),DIM);
            centered(g,c,y+46,star.benefit(n+1),WHITE);
            box(g,x+5,y+58,b-10,1,opens?tint:0xff384860);
            String extra=unlocks.size()>1?" +"+(unlocks.size()-1):"";
            String hint=opens?"解锁 "+recipe.title+extra:(recipe.active(ranks)?"已有 ":"可组 ")+recipe.title;
            centered(g,c,y+62,match?"激活 "+partner.title:hint,match?GOLD:opens?tint:DIM);
        }
        boolean used=Formation.refreshed(f.offer());
        frame(g,cx-56,y+82,112,19,active==3?0xff334661:0xff121d31,used?0xff47556a:0xffb79361);
        centered(g,cx,y+87,(used?"已重抽  ·  余 ":VaultKeys.REROLL_NAME+" 重抽 8 金  ·  余 ")+f.coins(),used||f.coins()<8?DIM:GOLD);
        var preview=Formation.card(f.offer(),active);
        if(preview==null){
            centered(g,cx,y+111,"点击或按 1 / 2 / 3 选择   ·   悬停后按 ← → 查看组合",WHITE);
            centered(g,cx,y+124,"同名升级   ·   I → 2 查看技能与组合",DIM);
        }else recipePreview(g,cx,y+109,preview,ranks);
    }
    private static void choices(GuiGraphics g,int w,int h,VaultNet.Frame f){
        if(Spec.draft(f.offer())){SpecPanel.choices(g,w,h,f);return;}
        if(f.offer()==VaultNet.PATH||Study.draft(f.offer())){PathPanel.choices(g,w,h,f);return;}
        if(Formation.draft(f.offer())){formationChoices(g,w,h,f);return;}
        if(Sigil.draft(f.offer())){sigilChoices(g,w,h,f);return;}
        if(Rune.draft(f.offer())){runeChoices(g,w,h,f);return;}
        int active=hover(w,h),a=card(w),left=(w-3*a)/2,y=h/2-56;
        box(g,0,0,w,h,0x9c080c14);
        boolean shop=f.offer()==VaultNet.SHOP,style=f.offer()==VaultNet.STYLE;
        centered(g,w/2,y-25,style?"本局战法  ·  三选一":shop?"行商  ·  限购一件":"遗物  ·  三选一",GOLD);
        if(!shop&&!style){
            var item=Relics.choice(f.offer(),active);
            if(item!=null){
                var set=RelicSet.of(item);
                int pieces=set.count(f.relics())+1;
                String effect=pieces==1?"两件激活 "+set.pair:pieces==2?set.pair:set.full;
                centered(g,w/2,y-12,set.title+"  "+pieces+"/3  ·  "+effect,set.color);
            }else centered(g,w/2,y-12,"悬停查看套装效果",DIM);
        }
        String[] goods={"药水包","磨刀石","秘宝匣"},benefits={"药水 +3","基础伤害 +1","秘宝三选一"};
        for(int i=0;i<3;i++){
            var r=Relics.choice(f.offer(),i);if(!shop&&!style&&r==null)continue;
            var d=Doctrine.values()[i+1];
            int hue=style?d.color:shop?(f.coins()>=VaultNet.PRICES[i]?GOLD:DIM):r.color;
            int x=left+i*a+2,b=a-4,c=x+b/2;
            boolean hot=i==active;
            box(g,x,y,b,75,hot?hue:0xff475968);
            box(g,x+1,y+1,b-2,73,hot?0xff25394a:0xff111d2a);
            box(g,x,y,b,2,hue);
            label(g,x+5,y+6,""+(i+1),DIM);
            if(style){
                String[] icons={"...##../..###../.###.../###..../.#...../#.#..../.......","...#.../..#.#../.#...#./#.###.#/.#...#./..#.#../...#...","...#.../..###../..###../.#####./.#.###./.#####./..###.."};
                int j=0;
                for(char cell:icons[i].toCharArray())if(cell!='/'){
                    if(cell=='#')box(g,c-7+2*(j%7),y+7+2*(j/7),2,2,hue);
                    j++;
                }
            }else{icon(g,shop?new int[]{30,0,27}[i]:r.ordinal(),c-11,y+3,22);}
            if(!style&&!shop){
                var set=RelicSet.of(r);
                int owned=set.count(f.relics());
                if(owned>0)label(g,x+b-22,y+6,owned==1?"成套":"集齐",GOLD);
            }
            centered(g,c,y+27,style?d.title:shop?goods[i]:r.name,hue);
            centered(g,c,y+44,style?d.detail:shop?benefits[i]:r.detail,WHITE);
            centered(g,c,y+58,style?d.extra:shop?VaultNet.PRICES[i]+" 金币":r.extra,DIM);
        }
        if(style){
            label(g,w/2-60,y+86,"选定后生效至本局结束",MINT);return;
        }
        box(g,w/2-56,y+82,112,19,active==3?0xff385060:INK);
        centered(g,w/2,y+87,VaultKeys.REROLL_NAME+(shop?" 离开 · 余 ":" 重抽 8 金 · 余 ")+f.coins(),shop||f.coins()>=8?GOLD:DIM);
    }
    private static int mx(int x,double a,double d){return x+(int)round((a+d-16)*1.09);}
    private static int my(int y,double a,double d){return y+(int)round((a-d+16)*.76);}
    private static void track(GuiGraphics g,int x,int y,int x1,int d1,int x2,int d2,int color){
        int n=max(abs(x2-x1),abs(d2-d1));
        for(int i=0;i<=n;i++){
            double a=x1+(x2-x1)*i/(double)n,d=d1+(d2-d1)*i/(double)n;
            box(g,mx(x,a,d),my(y,a,d),2,2,color);
        }
    }
    // Probe just the centre of each possible crossing. Old tiers keep their straight
    // causeways, and an unloaded span is not advertised as a safe shortcut.
    private static void span(GuiGraphics g,int x,int y,int from,int origin,int side,int color){
        var level=Minecraft.m_91087_().f_91073_;
        if(level==null)return;
        int z=origin+Arena.center(from)-16,deck=Arena.height(from);
        track(g,x,y,0,16,side*4,16,color);
        track(g,x,y,side*8,16,side*16,16,color);
        if(Ground.read(level,side*6,deck,z).walkable()){
            track(g,x,y,side*4,16,side*8,16,color);
            return;
        }
        for(int delta=-4;delta<=4;delta+=8){
            if(!Ground.read(level,side*6,deck,z-delta).walkable())continue;
            track(g,x,y,side*4,16,side*4,16+delta,color);
            track(g,x,y,side*4,16+delta,side*8,16+delta,color);
            track(g,x,y,side*8,16+delta,side*8,16,color);
        }
    }
    private static void map(GuiGraphics g,int w,VaultNet.Frame f){
        int from=f.phase()==0?f.room()-1:f.room();
        if(from<0||from%3==2||from>=Arena.COUNT-1||f.phase()==1||f.offer()!=0)return;
        var player=Minecraft.m_91087_().f_91074_;
        double a=player.m_20185_()-.5,d=Arena.center(from)+f.origin()+.5-player.m_20189_();
        if(d< -10||d>42)return;
        int x=w-54,y=109;
        box(g,x-48,y-38,96,78,INK);
        int road=0xff7f94ac;
        boolean fork=from%3==0;
        int hub=fork?0:32,bend=fork?4:28,end=32-hub;
        track(g,x,y,0,hub,0,16,road);
        for(int side:new int[]{-1,1})span(g,x,y,from,f.origin(),side,road);
        gem(g,mx(x,0,hub),my(y,0,hub),4,road);
        for(int s:new int[]{-1,1}){
            int color=s<0?MINT:GOLD;
            track(g,x,y,0,bend,s*16,bend,color);
            track(g,x,y,s*16,bend,s*16,end,color);
            boolean done=(((s<0?f.springs():f.vaults())>>>from)&1)!=0;
            gem(g,mx(x,s*16,16),my(y,s*16,16),3,done?road:color);
            var branch=Branch.at(fork?from+1:from,s,f.origin());
            gem(g,mx(x,s*16,end),my(y,s*16,end),4,branch.color);
        }
        label(g,x-42,y-32,"泉",MINT);label(g,x+31,y+22,"宝",GOLD);
        int px=mx(x,a,d),py=my(y,a,d);
        gem(g,px,py,4,INK);gem(g,px,py,2,WHITE);
    }
    static int buttonY(int h){return max(64,h-103);}
    static int nextChoice(int w,int h,VaultNet.Frame f){
        return f==null?-1:AtlasHud.choice(w,h,f);
    }
    static boolean nextHit(int w,int h,VaultNet.Frame f){
        return nextChoice(w,h,f)>=0;
    }
    private static void nextButton(GuiGraphics g,int w,int h,VaultNet.Frame f){
        var r=AtlasHud.row(w,h,f);
        if(r==null)return;
        int hot=nextChoice(w,h,f);
        if(VaultView.walking()){
            AtlasHud.stop(g,r,hot==0,"前进中");return;
        }
        int room=Crossing.next(f);
        for(int i=0;i<r.count();i++){
            int dir=r.count()==1?f.side():i==0?-1:1;
            AtlasHud.branch(g,r,i,Branch.at(room,dir,f.origin()),hot==i,
                    f.phase()==Journey.Phase.OPEN.ordinal()&&f.room()%3==2);
        }
    }
    private static String cd(int ticks){return ticks<=0?"就绪":((ticks+19)/20)+"s";}
    private static void overview(GuiGraphics g,int w,int h,VaultNet.Frame f){
        var s=f.stats();
        frame(g,6,5,128,34,0xf7101927,0xff516074);
        icon(g,27,9,7,15);
        label(g,26,10,"I 图鉴",GOLD);
        label(g,68,10,"第 "+(1+f.room()/3)+" 层",WHITE);
        icon(g,22,99,7,13);label(g,113,10,""+f.coins(),GOLD);
        icon(g,0,10,22,13);
        String name=s.emptyBow()?"缺箭":s.weapon().title;
        label(g,26,24,name,s.emptyBow()?0xffff817b:WHITE);
        box(g,11,35,48,1,0xff41506a);
        if(s.interval()>0)box(g,11,35,max(0,48-48*s.recovery()/s.interval()),1,MINT);
        boolean on=f.hunt()>=0;
        frame(g,65,21,67,16,on?0xff17403c:0xff232d40,on?MINT:0xff566178);
        icon(g,28,67,22,14);label(g,83,25,on?"B 自动战斗":"B 已暂停",on?MINT:WHITE);
        if(!VaultView.sheet)RelicPanel.rail(g,w,h,f);
        if(VaultView.sheet){
            box(g,6,42,132,24,INK);
            var plan=f.atlas();
            label(g,12,45,plan==null?Arena.title(f.room()):Moon.city(plan)?"沉月水城 · "+Moon.name(f.node()):Arena.theme(plan.tier())+" · "+plan.node(f.node()).role().title,GOLD);
            label(g,12,56,"击杀 "+f.kills()+"   药水 "+f.potions()+"   I 图鉴",DIM);
        }
    }
    private static void attributes(GuiGraphics g,VaultNet.Frame f){
        var s=f.stats();
        int x=6,y=68;
        box(g,x,y,132,125,0xff0b1521);box(g,x,y,2,125,s.style().color);
        String tip=switch(s.weapon()){
            case AXE -> "重斧 · 满血首击 +35%";
            case BOW -> "弓 · 消耗普通箭";
            case SWORD -> "剑 · 近身连续攻击";
            case FIST -> "徒手 · 推荐换武器";
            default -> "自动攻击已暂停";
        };
        label(g,x+8,y+111,tip,GOLD);
        label(g,x+8,y+6,"本局战法    "+s.style().title,s.style().color);
        box(g,x+7,y+18,116,1,0xff46576d);
        boolean shock=f.skills().skill()==Skill.SHOCK||f.skills().reserve()==Skill.SHOCK;
        String[] names={"普攻参考","攻击间隔","有效射程",s.apothic()?"神化暴击率":"地牢暴击率",s.apothic()?"神化暴伤":"暴击倍率","命中吸血",shock?"震击伤害":"主术等级"};
        String[] data={s.weapon().enabled()?CombatStats.decimal(s.normal()):"—",s.interval()+" 刻",
            s.distance()+" 格",s.chanceText(),(s.multiplier()%10==0?CombatStats.decimal(s.multiplier()):Double.toString(s.multiplier()/100d))+" 倍",s.drain()+"%",
            shock?CombatStats.decimal(s.shockPower()):""+f.skills().rank()};
        for(int i=0;i<data.length;i++){
            label(g,x+8,y+24+i*12,names[i],DIM);
            label(g,x+76,y+24+i*12,data[i],i==5?0xffff91ab:i<3?GOLD:MINT);
        }
    }
    static boolean skillHit(int w,int h){
        int px=sx(w,VaultView.u),py=sy(h,VaultView.v);
        return px>=max(138,w-120)&&px<w-6&&py>=5&&py<39;
    }
    private static void skillPanel(GuiGraphics g,int w,VaultNet.Frame f){
        int x=max(138,w-120),width=w-6-x;
        if(width<32)return;
        var slot=f.skills();Skill s=slot.skill(),second=slot.reserve();
        frame(g,x,5,width,34,0xf7101927,0xff516074);
        icon(g,spell(s),x+3,7,15);
        if(second!=null)icon(g,spell(second),x+3,22,15);
        if(width>=100){
            label(g,x+21,10,s.title,s.color);
            label(g,x+21,24,second==null?"副槽空":second.title,second==null?DIM:second.color);
        }
        int right=x+width-min(width-19,38);
        if(width>=54){
            label(g,right,10,slot.busy()?"施法中":slot.cooldown()>0?cd(slot.cooldown()):slot.low()?"缺蓝":"就绪",slot.low()?0xffff8581:DIM);
            label(g,right,24,"O 重铸",GOLD);
        }else label(g,x+20,24,"O",GOLD);
        if(!VaultView.sheet){
            if(width>=114&&f.phase()==1&&Rune.RESONANCE.rank(f.runes())>0&&f.meter()>0){
                int meter=f.meter(),id=meter/100-1,stacks=meter/10%10;
                if(id>=0&&id<Skill.values().length){
                    var element=Skill.values()[id];
                    frame(g,x,42,114,17,INK,0xff45576d);
                    label(g,x+5,46,"共鸣 "+element.title+" ×"+stacks+"   "+meter%10+"s",element.color);
                    box(g,x+4,56,106*(meter%10)/8,1,element.color);
                }
            }
            return;
        }
        x=w-134;
        box(g,x,42,128,24,INK);
        label(g,x+6,45,s==Skill.SHOCK?"震击 "+CombatStats.decimal(f.stats().shockPower()):
                slot.mana()<0?"独立冷却   "+cd(slot.cooldown()):"法力 "+slot.mana()+"   消耗 "+slot.cost(),WHITE);
        label(g,x+6,56,VaultKeys.DASH_NAME+" 闪避 "+cd(f.dash())+"   H 药水",DIM);
        int y=71;
        box(g,x,y,128,75,INK);
        label(g,x+7,y+5,slot.status().title,GOLD);
        for(int i=0;i<2;i++){
            Skill other=i==0?s:slot.reserve();
            int v=y+20+16*i;
            label(g,x+7,v,i==0?"主槽":"副槽",DIM);
            if(other==null){label(g,x+47,v,"空",DIM);continue;}
            icon(g,spell(other),x+30,v-3,14);
            label(g,x+47,v,other.title,other.color);
        }
        String link=Discipline.link(slot.skill(),slot.reserve());
        label(g,x+7,y+55,link.isEmpty()?"O 查看重铸":link.split(" ")[0]+"联动  /  "+slot.linkSeconds()+" 秒",MINT);
        y+=78;
        box(g,x,y,128,54,INK);
        label(g,x+7,y+3,"本局技能强化",GOLD);
        for(Rune rune:Rune.values()){
            int col=rune.ordinal()%2,row=rune.ordinal()/2,n=rune.rank(f.runes());
            int tx=x+6+col*61,ty=y+16+row*12;
            label(g,tx,ty,rune.title,n>0?rune.color:0xff798797);
            label(g,tx+43,ty,n>0?n+"/3":"-",n>0?WHITE:DIM);
        }
    }
    static void render(GuiGraphics g,VaultNet.Frame f){
        int w=g.m_280182_(),h=g.m_280206_();
        if(f!=null&&f.room()>=0&&f.room()<Arena.COUNT){
            if(Moon.series(f.seed()))WaterHud.render(g,w,h,f);
            else if(f.offer()!=0)choices(g,w,h,f);
            else if(VaultView.guide&&FieldGuide.allowed(f))FieldGuide.render(g,w,h,f);
            else if(VaultView.book)CollectionBook.render(g,w,h,f);
            else if(VaultView.spellMenu)ForgePanel.draw(g,w,h,f);
            else{
                if(!VaultView.sheet)ThreatHud.panel(g,w,f);
                overview(g,w,h,f);skillPanel(g,w,f);
                if(VaultView.sheet)attributes(g,f);
                else{
                    FieldGuide.button(g,w,h,f);
                    if(f.atlas()!=null)AtlasHud.render(g,w,h,f);
                    else if(h>=260&&w>=270)map(g,w,f);
                    if(f.phase()==4){
                        box(g,w/2-79,buttonY(h),158,23,0xff14202c);
                        label(g,w/2-69,buttonY(h)+7,"通关  ·  /ember again 重开",GOLD);
                    }else if(f.atlas()==null)nextButton(g,w,h,f);
                }
            }
        }
        // The hollow movable pointer is the only aiming glyph. No reticle at screen centre.
        int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
        gem(g,x,y,5,INK);gem(g,x,y,4,GOLD);gem(g,x,y,2,INK);gem(g,x,y,0,WHITE);
    }
}
