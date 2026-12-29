package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import static java.lang.Math.*;

/** All measurements are scaled GUI pixels. The overlay never grabs focus from a vanilla screen. */
final class VaultHud {
    static final int INK=0xe60c131e, GOLD=0xffffc875, MINT=0xff78eddf, WHITE=0xfff2f6fa, DIM=0xffa9bbcd;
    private static void box(GuiGraphics g,int x,int y,int w,int h,int color){
        if(h>0&&w>0)g.m_280509_(x,y,x+w,y+h,color);
    }
    private static void label(GuiGraphics g,int x,int y,String text,int color){
        g.m_280488_(Minecraft.m_91087_().f_91062_,text,x,y,color);
    }
    private static int sx(int w,double nx){return (int)round((nx+1)*w/2);}
    private static int sy(int h,double ny){return (int)round((ny+1)*h/2);}
    private static void gem(GuiGraphics g,int x,int y,int size,int c){
        for(int j=-size;j<=size;j++){
            int d=size-abs(j);
            box(g,x-d,y+j,2*d+1,1,c);
        }
    }
    static void mark(GuiGraphics g,Camera camera,Point p,int color){
        Point q=camera.project(p.x(),VaultView.ground(),p.z());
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
    static int hover(int w,int h){
        if(w<1||h<1)return -1;
        int a=card(w),left=(w-a*3)/2,y=h/2-37;
        int px=sx(w,VaultView.u),py=sy(h,VaultView.v);
        if(abs(px-w/2)<56&&py>=y+82&&py<y+101){
            int offer=VaultNet.frame()==null?0:VaultNet.frame().offer();
            return offer==VaultNet.STYLE||Rune.draft(offer)&&Rune.refreshed(offer)?-1:3;
        }
        for(int i=0;i<3;i++)
            if(px>=left+a*i+2&&px<left+a*(i+1)-2&&py>=y&&py<y+75)return i;
        return -1;
    }
    private static void runeChoices(GuiGraphics g,int w,int h,VaultNet.Frame f){
        int active=hover(w,h),a=card(w),left=(w-3*a)/2,y=h/2-37;
        box(g,0,0,w,h,0xbf070c16);
        label(g,w/2-49,y-30,"技能强化  ·  三选一",GOLD);
        Rune preview=Rune.card(f.offer(),active);
        String hint=preview==null?"按 1 / 2 / 3 或点击卡片  ·  本局有效":preview.hint();
        label(g,w/2-87,y-15,hint,preview==null?DIM:preview.color);
        for(int i=0;i<3;i++){
            Rune rune=Rune.card(f.offer(),i);
            if(rune==null)continue;
            int x=left+i*a+2,b=a-4,c=x+b/2,hue=rune.color,n=rune.rank(f.runes());
            boolean hot=i==active;
            box(g,x,y,b,75,hot?hue:0xff475968);
            box(g,x+1,y+1,b-2,73,hot?0xff24394c:0xff101b2a);
            box(g,x,y,b,2,hue);
            label(g,x+6,y+6,""+(i+1),hot?WHITE:DIM);
            for(int row=0;row<7;row++)for(int col=0;col<7;col++)
                if(((rune.icon>>>(8*(6-row)+6-col))&1)!=0)box(g,c-7+2*col,y+6+2*row,2,2,hue);
            label(g,c-18,y+24,rune.title,hue);
            for(int j=0;j<3;j++)box(g,c-17+12*j,y+36,10,2,j<n?hue:j==n?WHITE:0xff40516b);
            label(g,x+6,y+44,rune.detail,DIM);
            label(g,x+6,y+58,rune.benefit(n+1),WHITE);
            label(g,x+b-21,y+6,(n+1)+"级",hue);
        }
        box(g,w/2-56,y+82,112,19,active==3?0xff385060:INK);
        boolean used=Rune.refreshed(f.offer());
        label(g,w/2-50,y+87,(used?"已重抽  ·  余额 ":VaultKeys.REROLL_NAME+" 重抽 8 金  ·  余 ")+f.coins(),used||f.coins()<8?DIM:GOLD);
    }
    private static void choices(GuiGraphics g,int w,int h,VaultNet.Frame f){
        if(Rune.draft(f.offer())){runeChoices(g,w,h,f);return;}
        int active=hover(w,h),a=card(w),left=(w-3*a)/2,y=h/2-37;
        box(g,0,0,w,h,0x9c080c14);
        boolean shop=f.offer()==VaultNet.SHOP,style=f.offer()==VaultNet.STYLE;
        label(g,w/2-48,y-21,style?"本局战法  ·  三选一":shop?"行商  ·  限购一件":"选择一件秘宝",GOLD);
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
            }else{gem(g,c,y+14,7,hue);gem(g,c,y+14,4,INK);gem(g,c,y+14,2,WHITE);}
            label(g,c-(style?8:16),y+27,style?d.title:shop?goods[i]:r.name,hue);
            label(g,x+5,y+44,style?d.detail:shop?benefits[i]:r.detail,WHITE);label(g,x+5,y+58,style?d.extra:shop?VaultNet.PRICES[i]+" 金币":r.extra,DIM);
        }
        if(style){
            label(g,w/2-60,y+86,"选定后生效至本局结束",MINT);return;
        }
        box(g,w/2-56,y+82,112,19,active==3?0xff385060:INK);
        label(g,w/2-47,y+87,VaultKeys.REROLL_NAME+(shop?"  离开   余额 ":"  重抽  8 金   余额 ")+f.coins(),shop||f.coins()>=8?GOLD:DIM);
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
        track(g,x,y,-16,16,16,16,road);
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
    private static int buttonY(int h){return max(52,h-87);}
    static boolean nextHit(int w,int h,VaultNet.Frame f){
        if(VaultView.sheet||w<=0||h<=0||Crossing.next(f)<0)return false;
        int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
        int dx=abs(x-w/2);
        if(Crossing.fork(f)&&!VaultView.walking())return dx>=4&&dx<=122&&y>=buttonY(h)-9&&y<buttonY(h)+24;
        return dx<=62&&y>=buttonY(h)&&y<buttonY(h)+24;
    }
    private static void nextButton(GuiGraphics g,int w,int h,VaultNet.Frame f){
        if(Crossing.next(f)<0)return;
        int cx=w/2,y=buttonY(h);
        boolean hot=nextHit(w,h,f),moving=VaultView.walking();
        if(Crossing.fork(f)&&!moving){
            for(int side:new int[]{-1,1}){
                var room=Branch.at(Crossing.next(f),side,f.origin());
                int x=cx+63*side-59;
                boolean over=hot&&((side<0)==(VaultView.u<0));
                box(g,x,y-9,118,33,over?WHITE:room.color);
                box(g,x+1,y-8,116,31,over?0xff364254:0xf4111c2a);
                box(g,x+2,y-7,2,29,room.color);
                label(g,x+9,y-3,(side<0?"N":"M")+"  进入下一间 · "+room.title,room.color);
                label(g,x+9,y+10,room.info,WHITE);
            }
            return;
        }
        int trim=moving?MINT:hot?0xffffecae:GOLD;
        int body=moving?0xff123638:hot?0xff6b3c19:0xff33221d;
        box(g,cx-60,y+2,120,25,0x94060d17);
        box(g,cx-62,y+2,124,20,trim);box(g,cx-60,y,120,24,trim);
        box(g,cx-61,y+3,122,18,body);box(g,cx-59,y+1,118,22,body);
        box(g,cx-57,y+2,114,1,0x43fff7cb);
        box(g,cx-54,y+5,15,14,0xbb0e1721);
        label(g,cx-49,y+8,"N",trim);
        label(g,cx-28,y+8,moving?"停止前进":f.room()%3==2&&f.phase()!=0?"进入下一层":"进入下一间",WHITE);
        if(moving){
            box(g,cx+40,y+9,7,7,trim);
            box(g,cx-58,y+21,(int)round(116*VaultView.progress()),2,MINT);
        }else{
            for(int k=-4;k<=4;k++){
                box(g,cx+45-abs(k),y+12+k,2,1,trim);
                box(g,cx+50-abs(k),y+12+k,2,1,trim);
            }
        }
    }
    private static String cd(int ticks){return ticks<=0?"就绪":((ticks+19)/20)+"s";}
    private static String weaponHint(CombatStats s){
        if(s.emptyBow())return "箭已用尽  ·  请切换武器";
        if(s.weapon()==Weapon.OTHER)return "装备剑、斧或弓以自动攻击";
        if(s.weapon()==Weapon.SPELL)return "法术通过技能栏施放";
        if(!s.weapon().enabled())return s.weapon().title+"  ·  尚未接入";
        return s.focused()?"手选目标  ·  移开恢复自动":"已锁定  ·  悬停切换目标";
    }
    private static void combatBar(GuiGraphics g,CombatStats s){
        box(g,6,48,132,17,INK);
        int hue=s.emptyBow()||!s.weapon().enabled()?0xffff917a:s.style()==Doctrine.NONE?GOLD:s.style().color;
        String ammo=s.weapon()==Weapon.BOW?" ×"+(s.ammo()<0?"∞":s.ammo()):"";
        String title=s.weapon().title+ammo+"   "+(s.style()==Doctrine.NONE?"":s.style().title);
        label(g,12,51,title,hue);label(g,94,51,"Tab 属性",DIM);
        int width=s.interval()==0||s.emptyBow()?0:max(0,124-124*s.recovery()/s.interval());
        box(g,10,62,124,2,0xff35465d);box(g,10,62,width,2,hue);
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
        String[] names={"普攻参考","攻击间隔","有效射程",s.apothic()?"神化暴击率":"地牢暴击率",s.apothic()?"神化暴伤":"暴击倍率","命中吸血","震击伤害"};
        String[] data={s.weapon().enabled()?CombatStats.decimal(s.normal()):"—",s.interval()+" 刻",
            s.distance()+" 格",s.chanceText(),(s.multiplier()%10==0?CombatStats.decimal(s.multiplier()):Double.toString(s.multiplier()/100d))+" 倍",s.drain()+"%",
            CombatStats.decimal(s.shockPower())};
        for(int i=0;i<data.length;i++){
            label(g,x+8,y+24+i*12,names[i],DIM);
            label(g,x+76,y+24+i*12,data[i],i==5?0xffff91ab:i<3?GOLD:MINT);
        }
    }
    static boolean skillHit(int w,int h){
        int px=sx(w,VaultView.u),py=sy(h,VaultView.v);
        return px>=w-134&&px<w-6&&py>=6&&py<46;
    }
    static int spellHit(int w,int h){
        int dx=sx(w,VaultView.u)-w/2,dy=sy(h,VaultView.v)-(h/2-85+29);
        if(dx< -112||dx>=112||dy<0||dy>=115||dy%23>=21)return -1;
        return dy/23;
    }
    private static void spellPicker(GuiGraphics g,int w,int h,Skill.Panel slot){
        int x=w/2-120,y=h/2-85,hot=spellHit(w,h);
        box(g,0,0,w,h,0xa5070d18);
        box(g,x,y,240,170,0xff0d1826);
        box(g,x,y,240,2,slot.skill().color);
        label(g,x+10,y+10,"选择法术",GOLD);
        label(g,x+78,y+10,slot.status().title,slot.expanded()?MINT:DIM);
        label(g,x+192,y+10,"O 关闭",DIM);
        for(Skill s:Skill.values()){
            int id=s.ordinal(),ty=y+29+id*23;
            boolean on=slot.allows(s),current=slot.skill()==s;
            int tint=on?s.color:0xff728096;
            box(g,x+8,ty,224,21,!on?0xff141e2b:hot==id?0xff334a60:current?0xff243b4b:0xff192a39);
            box(g,x+8,ty,2,21,tint);
            label(g,x+15,ty+7,""+(id+1),tint);
            gem(g,x+32,ty+10,5,tint);gem(g,x+32,ty+10,2,INK);
            label(g,x+44,ty+7,s.title,tint);
            String detail=switch(s){
                case SHOCK -> "近身范围 · 免法力";
                case FIRE -> "火焰弹 · 14 格";
                case ICE -> "冰系弹 · 14 格";
                case ARCANE -> "奥术弹 · 14 格";
                case HEAL -> "回复生命 · 手动";
            };
            label(g,x+92,ty+7,on?detail:"不可用",on?WHITE:DIM);
            label(g,x+193,ty+7,current?"已选":on?"选择":"—",current?MINT:tint);
        }
        label(g,x+10,y+151,slot.status()==Skill.Status.READY?"点击或按 1–5 选择  ·  右键关闭  ·  战斗继续":
                "/ember status 查看接入状态  ·  右键关闭",DIM);
    }
    private static void skillPanel(GuiGraphics g,int w,VaultNet.Frame f){
        int x=w-134;var slot=f.skills();Skill s=slot.skill();
        int hue=s.color;
        box(g,x,6,128,59,INK);box(g,w-8,6,2,59,hue);
        gem(g,x+9,14,4,hue);gem(g,x+9,14,2,INK);
        label(g,x+17,10,"右键  "+s.title+" "+slot.rank()+"级",hue);
        String state=slot.busy()?"施法中":slot.cooldown()>0?cd(slot.cooldown()):slot.low()?"缺蓝":"就绪";
        label(g,x+97,10,state,slot.low()?0xffff8a78:slot.cooldown()>0?DIM:MINT);
        label(g,x+7,22,s==Skill.SHOCK?"震击  "+CombatStats.decimal(f.stats().shockPower())+"  ·  "+cd(f.shock()):
            "法力 "+slot.mana()+"   消耗 "+slot.cost(),WHITE);
        label(g,x+7,34,slot.expanded()?"O 选法术":slot.status()==Skill.Status.OFF?"O 轻量":"O 检测",
                slot.expanded()?GOLD:slot.status()==Skill.Status.OFF?DIM:0xffff9975);
        label(g,x+60,34,s==Skill.HEAL?"仅手动":slot.automatic()?"G  自动开":"G  自动关",slot.automatic()?MINT:DIM);
        box(g,x+6,46,115,1,0xff414d63);
        label(g,x+7,51,VaultKeys.DASH_NAME+" 闪避 "+cd(f.dash()),f.dash()>0?DIM:WHITE);
        label(g,x+72,51,"H 药水 "+f.potions(),0xffff9cb5);
        if(!VaultView.sheet){
            if(f.phase()==1&&Rune.RESONANCE.rank(f.runes())>0){
                int meter=f.meter(),id=meter/100-1,stacks=meter/10%10;
                box(g,x,68,128,19,INK);
                if(id>=0&&id<Skill.values().length){
                    var element=Skill.values()[id];
                    label(g,x+6,72,"共鸣  "+element.title+" ×"+stacks+"   "+meter%10+"s",element.color);
                    box(g,x+5,84,118*(meter%10)/8,1,element.color);
                }else label(g,x+6,72,"共鸣  异系 2 次  同系 3 次",DIM);
            }
            return;
        }
        int y=71;
        box(g,x,y,128,30+13*Integer.bitCount(slot.mask()),INK);
        label(g,x+7,y+5,slot.expanded()?"Z 轮换 · "+slot.status().title:slot.status().title,GOLD);
        y+=19;
        for(Skill other:Skill.values()){
            if((slot.mask()&(1<<other.ordinal()))==0)continue;
            if(other==s){box(g,x+3,y-2,121,12,0xff2c3e52);gem(g,x+9,y+2,3,hue);}
            label(g,x+17,y,other.title,other.color);
            label(g,x+68,y,other.missile()?"14 格":other==Skill.HEAL?"自身":"范围",DIM);
            y+=13;
        }
        y+=5;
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
            box(g,6,6,132,40,INK);box(g,6,6,2,40,GOLD);
            label(g,13,11,Arena.title(f.room()),GOLD);
            label(g,13,23,"金币 "+f.coins()+"   药水 "+f.potions()+"   击杀 "+f.kills(),WHITE);
            String objective=switch(f.phase()){
                case 0 -> Crossing.fork(f)?"踏入门厅后锁定路线":"走入大厅";
                case 1 -> f.skills().skill().missile()&&(!f.stats().weapon().enabled()||f.stats().emptyBow())?
                    (f.target()==0?"法术索敌  ·  14 格":"法术已锁定  ·  右键施放"):f.target()==0&&f.stats().weapon().enabled()&&!f.stats().emptyBow()?
                    "靠近守卫，自动锁定":weaponHint(f.stats());
                case 2 -> f.room()%3==0?"选择下一间，或手动探索":"已完成  ·  可以继续前进";
                case 3 -> "沿升起的石桥向前";
                default -> "已通关  /ember leave";
            };
            label(g,13,35,VaultView.walking()?"自动前进  ·  点击地面接管":objective,MINT);
            combatBar(g,f.stats());
            int row=70;
            if(!VaultView.sheet&&f.smith()+f.magic()>0){
                box(g,6,row-2,81,12,INK);
                label(g,10,row,"锻造 +"+f.smith()+"  雷印 "+f.magic(),GOLD);row+=13;
            }
            for(var r:Relics.values())if(!VaultView.sheet&&r.owned(f.relics())&&row<h-40){
                box(g,6,row-2,52,12,INK);gem(g,12,row+2,3,r.color);
                label(g,19,row,r.name,r.color);row+=13;
            }
            skillPanel(g,w,f);
            if(!VaultView.sheet&&!VaultView.spellMenu&&h>=178)map(g,w,f);
            if(f.offer()!=0)choices(g,w,h,f);
            else if(VaultView.spellMenu)spellPicker(g,w,h,f.skills());
            else if(VaultView.sheet)attributes(g,f);
            else nextButton(g,w,h,f);
        }
        // The hollow movable pointer is the only aiming glyph. No reticle at screen centre.
        int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
        gem(g,x,y,5,INK);gem(g,x,y,4,GOLD);gem(g,x,y,2,INK);gem(g,x,y,0,WHITE);
    }
}
