package io.embercrypt.client;

import java.util.ArrayDeque;
import io.embercrypt.*;
import io.embercrypt.Navigation.*;
import static io.embercrypt.Navigation.Surface.*;
import static java.lang.Math.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="embercrypt",value=Dist.CLIENT)
public final class VaultView {
    public static final float YAW=Navigation.YAW, PITCH=Navigation.PITCH;
    private static boolean enabled=true;
    private static float span=19f;
    private static int arrivedRoom=-1,arrivedOrigin;
    private static boolean awaitingMap(VaultNet.Frame f){
        return arrivedRoom>=0&&(f==null||f.origin()==arrivedOrigin&&f.room()<arrivedRoom);
    }
    static int ground(){
        var f=VaultNet.frame();
        return Arena.height(awaitingMap(f)?arrivedRoom:f==null?0:f.room())+1;
    }
    private static Camera camera;
    static double u=.18,v=.14;
    private static final ArrayDeque<Point> path=new ArrayDeque<>();
    private static Level previous;
    private static int stalled,miss;
    private static double best;
    private static Point rejected,lastGoal;
    private static boolean held;
    private static int holdTicks;
    static boolean sheet,spellMenu,book,guide,secondSlot;
    static int spellPage;
    private static boolean pursuing,manual;
    private static int chaseTicks,lastPrey=-1,evadeTicks;
    private static void manualControl(){
        onward=null;
        var f=VaultNet.frame();
        if(!manual&&f!=null&&f.hunt()>=0){
            manual=true;VaultNet.act(VaultNet.HUNT,0);
        }
        pursuing=false;
    }
    private static void toggleHunt(){
        var f=VaultNet.frame();
        if(f==null||f.offer()!=0)return;
        onward=null;stop();manual=f.hunt()>=0;
        VaultNet.act(VaultNet.HUNT,manual?0:1);
    }
    private static void pursue(VaultNet.Frame f){
        if(f==null||f.hunt()<0||manual||f.phase()>1){
            if(pursuing)stop();
            return;
        }
        if(evadeTicks>0)return;
        Point at=playerPos(),goal;
        var room=f.atlas()==null?null:f.atlas().node(f.node());
        int cx=room==null?f.side()*Arena.ISLE:room.x();
        int cz=f.origin()+(room==null?Arena.center(f.room()):room.z());
        if(f.phase()==0){
            if(room==null&&f.room()%3==1&&f.side()==0){if(pursuing)stop();return;}
            goal=new Point(.5+cx,cz+2.5);
            if(at.distance(goal)>18||at.distance(goal)<.45){if(pursuing)stop();return;}
        }else{
            var mc=Minecraft.m_91087_();
            Entity foe=f.hunt()>0?mc.f_91073_.m_6815_(f.hunt()):null;
            if(foe==null||!foe.m_6084_()){if(pursuing)stop();return;}
            goal=new Point(foe.m_20185_(),foe.m_20189_());
            var stats=f.stats();
            boolean weapon=stats.weapon().enabled()&&!stats.emptyBow();
            double range=weapon?stats.radius():f.skills().canAim()&&!f.skills().low()?Skill.RANGE:
                    f.skills().skill()==Skill.SHOCK||f.skills().reserve()==Skill.SHOCK?4:f.formations()!=0?Skill.RANGE:0;
            boolean insideCourt=Arena.inCourt(f.room(),at.x()-cx-.5,at.z()-cz-.5);
            if(range<=0||insideCourt&&mc.f_91074_.m_20280_(foe)<pow(Math.max(1.4,range-.5),2)&&mc.f_91074_.m_142582_(foe)){
                if(pursuing)stop();return;
            }
        }
        if(!pursuing){stop();pursuing=true;chaseTicks=0;}
        if(lastPrey==f.hunt() && chaseTicks-- > 0)return;
        lastPrey=f.hunt();chaseTicks=4;
        if(planned!=null&&planned.distance(goal)<.6&&!path.isEmpty())return;
        // Reuse click-to-walk A*. Never send a player position or hit through cover.
        var next=Navigation.route(at,goal,VaultView::terrain);
        path.clear();path.addAll(next);planned=goal;
        stalled=0;best=Double.MAX_VALUE;
    }
    private static void showBook(int id){
        stop();sheet=spellMenu=false;book=true;
        CollectionBook.open(id,VaultNet.frame());
    }
    private static boolean introduced;
    private static int introOrigin=Integer.MAX_VALUE;
    private static int lastFocus,focusAge;
    // Hover is only a preference. The server rechecks room ownership, sight and range.
    private static int hoverTarget(){
        var f=VaultNet.frame();
        if(camera==null||f==null||f.phase()!=Journey.Phase.COMBAT.ordinal()||f.offer()!=0
           ||(!f.stats().weapon().enabled()||f.stats().emptyBow())&&!f.skills().canAim())return 0;
        var mc=Minecraft.m_91087_();var p=mc.f_91074_;
        double x=p.m_20185_(),y=p.m_20186_(),z=p.m_20189_(),r=max(f.stats().emptyBow()?0:f.stats().radius(),f.skills().canAim()?Skill.RANGE:0);
        double best=Double.POSITIVE_INFINITY;int id=0;
        var zone=new AABB(x-r,y-3,z-r,x+r,y+4,z+r);
        for(var m:mc.f_91073_.m_45976_(Mob.class,zone)){
            if(!m.m_6084_()||p.m_20280_(m)>r*r)continue;
            Point feet=camera.project(m.m_20185_(),m.m_20186_(),m.m_20189_());
            Point head=camera.project(m.m_20185_(),m.m_20188_(),m.m_20189_());
            double dx=(feet.x()-u)*camera.halfHeight()*camera.aspect();
            double dy=max(0,max(head.z()-v,v-feet.z()))*camera.halfHeight();
            double score=hypot(dx,dy);
            if(score<=.49&&score<best&&p.m_142582_(m)){best=score;id=m.m_19879_();}
        }
        return id;
    }
    private static void focus(boolean ready){
        int id=ready?hoverTarget():0;
        if(id!=lastFocus||id!=0&&++focusAge>=4){
            if(inside()&&VaultNet.frame()!=null)VaultNet.act(VaultNet.FOCUS,id);
            lastFocus=id;focusAge=0;
        }
    }
    private static double pressU,pressV,sampledU,sampledV;
    private static Crossing trip;
    private static MoonTravel.Resume onward;
    private static int routeTick;
    private static Point planned;
    private static Point playerPos(){
        var p=Minecraft.m_91087_().f_91074_;
        return new Point(p.m_20185_(),p.m_20189_());
    }
    static int localNode(VaultNet.Frame f){
        return MoonTravel.source(f,Minecraft.m_91087_().f_91074_==null?null:playerPos());
    }
    static int destination(){return trip!=null?trip.choice:onward!=null?onward.target():-1;}
    static boolean walking(){return trip!=null||onward!=null;}
    private static void park(VaultNet.Frame f){
        if(trip!=null&&Minecraft.m_91087_().f_91074_!=null)onward=trip.resume(f,playerPos());
        stop();
    }
    static double progress(){return trip==null?0:trip.progress(playerPos());}
    private static void toggleCrossing(int direction){
        var f=VaultNet.frame();
        boolean cancel=walking();
        onward=null;stop();
        if(cancel||Crossing.next(f)<0||!ready())return;
        if(Moon.city(f.atlas())&&direction!=MoonTravel.LIFT&&MoonTravel.path(f,localNode(f),direction).size()<2)return;
        trip=new Crossing(f,playerPos(),direction);routeTick=0;
        followBridge(f);
    }
    private static void followBridge(VaultNet.Frame f){
        if(awaitingMap(f))return;
        var at=playerPos();
        if(!trip.running(f,at)){park(f);return;}
        if(routeTick++%4!=0)return;
        Point goal=trip.destination(f,at,VaultView::terrain);
        if(goal.equals(planned)&&!path.isEmpty())return;
        if(at.distance(goal)<.20)return;
        var next=Navigation.route(at,goal,VaultView::terrain);
        if(next.isEmpty()){path.clear();planned=null;return;} // Retry as chunks arrive.
        if(!next.get(0).equals(path.peekFirst())){stalled=0;best=Double.MAX_VALUE;}
        planned=goal;path.clear();path.addAll(next);
    }
    static void beginPassage(){
        onward=null;stop();sheet=book=spellMenu=guide=false;arrivedRoom=-1;
    }
    // Only discard coordinates from the old floor. Keep the N/M/comma itinerary
    // and mouse hold so they can continue once the new map arrives.
    static void floorArrived(VaultNet.PassageCue cue){
        onward=null;arrivedRoom=cue.room();arrivedOrigin=cue.origin();guide=false;
        path.clear();planned=lastGoal=rejected=null;
        miss=stalled=routeTick=chaseTicks=evadeTicks=0;
        best=Double.MAX_VALUE;lastPrey=-1;pursuing=false;camera=null;
        if(held)holdTicks=3;
    }
    private static void stop(){
        trip=null;planned=null;pursuing=false;
        held=false;holdTicks=0;lastGoal=null;path.clear();miss=0;
    }
    private static int width,height;
    private VaultView(){}
    public static boolean inside(){
        var world=Minecraft.m_91087_().f_91073_;
        return world!=null&&"embercrypt:vault".equals(world.m_46472_().m_135782_().toString());
    }
    public static boolean active(){return enabled&&inside();}
    public static float halfHeight(){return span*.5f;}
    public static float aspect(){
        var win=Minecraft.m_91087_().m_91268_();
        return max(1,win.m_85441_())/(float)max(1,win.m_85442_());
    }
    public static void anchor(double x,double y,double z){
        camera=new Camera(x,y,z,halfHeight(),aspect());
    }
    static boolean ready(){
        var mc=Minecraft.m_91087_();
        return !FloorTide.blocking()&&active()&&mc.f_91080_==null&&mc.f_91074_!=null&&mc.m_91302_()&&mc.f_91067_.m_91600_()&&!mc.f_91074_.m_5833_();
    }
    public static boolean pointer(double dx,double dy){
        if(FloorTide.blocking()&&Minecraft.m_91087_().f_91080_==null)return true;
        if(!ready())return false;
        var win=Minecraft.m_91087_().m_91268_();
        u=max(-.994,min(.994,u+2*dx/max(1,win.m_85441_())));
        v=max(-.994,min(.994,v+2*dy/max(1,win.m_85442_())));
        return true;
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.m_91087_();
        if(previous!=mc.f_91073_){
            arrivedRoom=-1;
            previous=mc.f_91073_;onward=null;stop();camera=null;lastFocus=focusAge=0;sheet=spellMenu=book=guide=manual=introduced=false;u=.18;v=.14;
            if(!inside())VaultNet.clear();
        }
        var state=VaultNet.frame();
        if(!awaitingMap(state))arrivedRoom=-1;
        if(state==null||state.hunt()<0)manual=false;
        if(onward!=null&&(!active()||!onward.valid(state)))onward=null;
        if(state==null||state.hunt()<0||state.phase()!=Journey.Phase.COMBAT.ordinal())evadeTicks=0;
        else if(evadeTicks>0)evadeTicks--;
        if(!active()||!FieldGuide.allowed(state))guide=false;
        if(state==null||!active()||state.offer()!=0)spellMenu=book=false;
        else{
            if(introOrigin!=state.origin()){introOrigin=state.origin();introduced=false;}
            // Never take over movement in a fight or during a crossing.
            if(!book&&!guide&&!introduced&&ready()&&state.skills().expanded()&&!walking()
                    &&(state.phase()==0||state.phase()==2)){
                introduced=true;
                if(state.skills().path()==Discipline.NONE&&!state.skills().automatic()&&state.hunt()<0)openSpells();
            }
        }
        boolean can=ready()&&!choosing();
        focus(can);
        if(!can){
            if(reward())park(state);else stop();
            sheet=false;
        }
        else if(onward!=null&&onward.ready(state)&&!awaitingMap(state)){
            int target=onward.target();
            onward=null;toggleCrossing(target);
        }
        else if(trip!=null)followBridge(state);
        else if(held){
            holdTicks++;
            // Keep quick taps anchored to the initial world position. Even a stationary
            // pointer moves across the floor as the camera follows the character.
            if(holdTicks>=4||hypot(u-pressU,v-pressV)>.008){
                if(holdTicks%2==0||hypot(u-sampledU,v-sampledV)>.016)steer(true);
            }
        }
        else if(!awaitingMap(state))pursue(state);
        Spoils.tick(inside());
        VaultAir.tick(state);
        if(miss>0)miss--;
    }
    private static Surface terrain(Tile t){
        var level=Minecraft.m_91087_().f_91073_;
        if(level==null||abs(t.x())>56||t.z()>12||t.z()< -29000000-Atlas.EXPEDITION)return VOID;
        return Ground.read(level,t.x(),ground()-1,t.z());
    }
    static double markerHeight(Point p){return ground()+terrain(p.tile()).rise();}
    private static Point hit(){
        // Intersect the five possible walking planes front to back. On an orthographic
        // view a lamp in the foreground can cover an entire landing behind it. Only
        // the top of a walkable tile owns a click, not the decoration over it.
        int base=ground();
        for(int step=Surface.SUMMIT.steps;step>0;step--){
            Point p=camera.ray(u,v,base+step*.5);
            if(terrain(p.tile()).steps==step)return p;
        }
        // Flat decks, wall/chest approaches and empty space use the original fallback.
        return camera.ray(u,v,base);
    }
    private static void steer(boolean follow){
        if(camera==null)return;
        sampledU=u;sampledV=v;
        LocalPlayer p=Minecraft.m_91087_().f_91074_;
        Point from=new Point(p.m_20185_(),p.m_20189_()),goal=hit();
        if(follow&&terrain(goal.tile())==VOID){
            // Run up to the safe edge when the bridge chunks are still loading.
            // Never send the avatar to an unsupported column.
            double len=from.distance(goal);
            int steps=(int)ceil(len*3);
            Point edge=from;
            for(int i=1;i<=steps;i++){
                Point q=new Point(from.x()+(goal.x()-from.x())*i/steps,from.z()+(goal.z()-from.z())*i/steps);
                if(terrain(q.tile())==VOID)break;
                edge=q;
            }
            goal=edge;
        }
        if(follow&&from.distance(goal)<.20){path.clear();lastGoal=null;miss=0;return;}
        if(follow&&lastGoal!=null&&lastGoal.tile().equals(goal.tile())&&lastGoal.distance(goal)<.32
             &&!path.isEmpty()&&stalled<8)return;
        Point prior=path.peekFirst();
        var next=Navigation.route(from,goal,VaultView::terrain);
        path.clear();path.addAll(next);lastGoal=goal;miss=0;
        if(prior==null||!prior.equals(path.peekFirst())){stalled=0;best=Double.MAX_VALUE;}
        if(path.isEmpty()){miss=8;rejected=goal;}
    }
    private static boolean choosing(){
        return guide||book||spellMenu||reward();
    }
    private static void showGuide(){
        stop();guide=true;FieldGuide.open(VaultNet.frame());
    }
    private static boolean reward(){
        return VaultNet.frame()!=null&&VaultNet.frame().offer()!=0;
    }
    static void openSpells(){
        stop();sheet=book=secondSlot=false;introduced=true;spellMenu=true;
        spellPage=0;
    }
    static Skill pageSkill(int n,Skill.Panel slot){
        if(n<0||n>=8)return null;
        if(spellPage==0)return Skill.at(n,slot.mask());
        // Page two deliberately leaves keys 7 and 8 empty. Exclusives start on page three.
        if(spellPage==1&&n>=6)return null;
        return Skill.at((spellPage==1?8:14)+n,slot.mask());
    }
    private static void turnPage(int direction){
        spellPage=Math.floorMod(spellPage+direction,3);
    }
    private static void selectSpell(int id){
        var frame=VaultNet.frame();
        if(frame==null||frame.offer()!=0||id<0||id>=Skill.values().length){spellMenu=false;return;}
        if(!frame.skills().allows(Skill.values()[id]))return;
        if(secondSlot&&id==Skill.HEAL.ordinal())return;
        VaultNet.act(secondSlot?VaultNet.RESERVE:VaultNet.SELECT,(frame.skills().skill().ordinal()<<8)|id);
        spellMenu=false;
    }
    private static void skill(int action){
        var f=VaultNet.frame();
        if(f!=null&&f.offer()==0)VaultNet.act(action,f.skills().skill().ordinal());
    }
    private static void choose(int slot){
        var f=VaultNet.frame();
        if(f!=null&&f.offer()!=0&&slot>=0&&slot<=3){
            if(slot==3&&!VaultHud.fourthChoice(f.offer()))return;
            if(Spec.draft(f.offer())&&Spec.card(f.offer(),slot)==Spec.NONE)return;
            VaultNet.act(slot,f.offer());
        }
    }
    @SubscribeEvent public static void mouse(InputEvent.MouseButton.Pre e){
        if(e.getButton()==0&&e.getAction()==0){
            if(held&&ready()&&!choosing()&&hypot(u-sampledU,v-sampledV)>.008)steer(true);
            held=false;holdTicks=0;lastGoal=null;
            return;
        }
        if(FloorTide.blocking()&&Minecraft.m_91087_().f_91080_==null&&e.getAction()==1){
            e.setCanceled(true);return;
        }
        if(!ready()||e.getButton()<0||e.getButton()>1)return;
        if(e.getAction()!=1)return; // Allow releases to clear a previously held vanilla key.
        e.setCanceled(true);
        if(reward()){
            guide=book=spellMenu=false;park(VaultNet.frame());if(e.getButton()==0)choose(VaultHud.hover(width,height));
        }else if(guide){
            guide=e.getButton()==0&&FieldGuide.click(width,height);
        }else if(book){
            book=e.getButton()==0?CollectionBook.click(width,height):CollectionBook.back();
        }else if(spellMenu){
            if(e.getButton()==1)spellMenu=false;
            else if(VaultHud.secondHit(width,height))secondSlot=!secondSlot;
            else{
                int direction=VaultHud.spellPageHit(width,height);
                if(direction!=0)turnPage(direction);
                else selectSpell(VaultHud.spellHit(width,height));
            }
        }else if(e.getButton()==0&&!sheet&&FieldGuide.hit(width,height,VaultNet.frame())){
            showGuide();
        }else if(e.getButton()==0&&VaultNet.frame()!=null&&CollectionBook.huntHit(width,height)){
            toggleHunt();
        }else if(e.getButton()==0&&VaultNet.frame()!=null&&!sheet&&
                (CollectionBook.bookHit(width,height)||CollectionBook.railHit(width,height,VaultNet.frame())>=0)){
            showBook(CollectionBook.railHit(width,height,VaultNet.frame()));
        }else if(e.getButton()==0&&VaultNet.frame()!=null&&VaultHud.skillHit(width,height)){
            openSpells();
        }else if(e.getButton()==0&&VaultHud.nextHit(width,height,VaultNet.frame())){
            var frame=VaultNet.frame();
            toggleCrossing(frame.atlas()==null?(u<0?-1:1):VaultHud.nextChoice(width,height,frame));
        }else if(e.getButton()==0&&MoonHud.contains(width,height,VaultNet.frame())){
            return; // A locked island or deep water isn't a ground click.
        }else if(e.getButton()==0){
            manualControl();stop();held=true;pressU=u;pressV=v;steer(false);
        }
        else skill(VaultNet.SHOCK);
    }
    @SubscribeEvent public static void crosshair(RenderGuiOverlayEvent.Pre e){
        if(active()&&(VanillaGuiOverlay.CROSSHAIR.id().equals(e.getOverlay().id())
            ||sheet&&VanillaGuiOverlay.PLAYER_LIST.id().equals(e.getOverlay().id())))e.setCanceled(true);
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST) public static void draw(RenderGuiEvent.Post e){
        if(!ready())return;
        var g=e.getGuiGraphics();width=g.m_280182_();height=g.m_280206_();
        var f=VaultNet.frame();
        if(camera!=null&&!choosing()){
            ThreatHud.ground(g,camera,f);
            if(!sheet)Spoils.draw(g,camera,e.getPartialTick());
            if(!walking()&&!path.isEmpty())VaultHud.mark(g,camera,path.getLast(),0xff66f4dd);
            if(miss>0)VaultHud.mark(g,camera,rejected,0xffff6559);
            if(f!=null&&f.target()!=0){
                Entity foe=Minecraft.m_91087_().f_91073_.m_6815_(f.target());
                if(foe!=null&&foe.m_6084_())VaultHud.foe(g,camera,foe,f);
            }
        }
        g.m_280262_();
        var pose=g.m_280168_();
        pose.m_85836_();
        try{
            pose.m_85837_(0,0,450);
            VaultHud.render(g,f);
            g.m_280262_();
        }finally{pose.m_85849_();}
    }
    // Vanilla can open the pause screen before Forge delivers the ESC key event.
    @SubscribeEvent public static void opening(ScreenEvent.Opening e){
        if(!guide||e.getNewScreen()==null)return;
        guide=false;
        var mc=Minecraft.m_91087_();
        if(e.getNewScreen() instanceof net.minecraft.client.gui.screens.PauseScreen
                &&mc.f_91080_==null&&mc.m_91302_()&&active()&&FieldGuide.allowed(VaultNet.frame()))
            e.setCanceled(true);
    }
    @SubscribeEvent public static void key(InputEvent.Key e){
        if(FloorTide.blocking())return;
        if(e.getKey()==258){
            sheet=e.getAction()!=0&&ready()&&!choosing();
            return;
        }
        if(e.getAction()!=1||!inside()||Minecraft.m_91087_().f_91080_!=null)return;
        int key=e.getKey();
        if(key==297){VaultAir.toggle();return;} // F8
        if(key==VaultKeys.CAMERA){manualControl();enabled=!enabled;stop();sheet=spellMenu=book=guide=false;return;}
        if(reward()){
            guide=book=spellMenu=false;
            if(key>=49&&key<=51)choose(key-49);
            if(VaultNet.frame().offer()==VaultNet.PATH){
                if(key==52)choose(3);
                return;
            }
            if(Study.draft(VaultNet.frame().offer())||Spec.draft(VaultNet.frame().offer()))return;
            if(key==VaultKeys.REROLL)choose(3);
            if(key==263||key==262)VaultHud.browseRecipes(width,height,key==263?-1:1);
            return;
        }
        if(!active())return;
        if(guide){
            if(key==74||key==256)guide=false;
            else if(key==263||key==262)FieldGuide.turn(key==263?-1:1);
            return;
        }
        if(key==74&&!book&&!spellMenu&&!sheet&&FieldGuide.allowed(VaultNet.frame())){
            showGuide();return;
        }
        if(key==73&&VaultNet.frame()!=null){
            if(book)book=false;else showBook(-1);
            return;
        }
        if(key==79&&VaultNet.frame()!=null){
            if(spellMenu)spellMenu=false;else openSpells();
            return;
        }
        if(book){
            if(key>=49&&key<=51)CollectionBook.page(key-49);
            if(key==263||key==262)CollectionBook.cycleStar(key==263?-1:1);
            return;
        }
        if(key==66&&!spellMenu){toggleHunt();return;}
        if(spellMenu){
            if(key==263||key==262)turnPage(key==263?-1:1);
            if(key>=49&&key<=56&&VaultNet.frame()!=null){
                Skill item=pageSkill(key-49,VaultNet.frame().skills());
                if(item!=null)selectSpell(item.ordinal());
            }
            if(key==90){spellMenu=false;skill(VaultNet.CYCLE);}
            return;
        }
        var frame=VaultNet.frame();
        if((key==78||key==77||key==44)&&frame!=null&&frame.atlas()!=null){
            if(walking()){onward=null;stop();return;}
            if(Crossing.next(frame)<0)return;
            var options=Moon.city(frame.atlas())?MoonHud.buttons(frame):frame.atlas().node(frame.node()).exits();
            int i=key==78?0:key==77?1:2;
            if(i<options.size())toggleCrossing(options.get(i));
            else if(i==0&&options.isEmpty())toggleCrossing(0);
            return;
        }
        if((key==78||key==77&&Crossing.fork(VaultNet.frame()))&&Crossing.next(VaultNet.frame())>=0){toggleCrossing(key==78?-1:1);return;}
        if(key==91)span=min(30f,span+1.5f);
        if(key==93)span=max(9f,span-1.5f);
        if(key==72)VaultNet.act(VaultNet.POTION,0);
        if(key==75)skill(VaultNet.SHOCK);
        if(key==90)skill(VaultNet.CYCLE);
        if(key==71)skill(VaultNet.AUTO);
        if(key==VaultKeys.DASH&&camera!=null){
            Point aim=hit();
            int yaw=(int)round(toDegrees(atan2(camera.x()-aim.x(),aim.z()-camera.z())));
            // Manual dash should not be immediately undone by automatic pursuit.
            var state=VaultNet.frame();var fight=VaultNet.battle();
            if(state!=null&&state.hunt()>=0&&state.dash()==0&&fight!=null&&fight.matches(state)){
                evadeTicks=8;
                for(var cast:fight.casts())evadeTicks=max(evadeTicks,cast.left()+1);
            }
            stop();VaultNet.act(VaultNet.DASH,Math.floorMod(yaw,360));
        }
    }
    private static Point drive(LocalPlayer p){
        Point at=new Point(p.m_20185_(),p.m_20189_());
        while(!path.isEmpty()){
            Point node=path.getFirst();
            double d=node.distance(at);
            if(d<(path.size()==1?.14:.23)){path.remove();best=Double.MAX_VALUE;stalled=0;continue;}
            if(d>3.8||!Navigation.permitted(at.tile(),node.tile(),VaultView::terrain)||stalled>15){
                path.clear();planned=null;stalled=0;best=Double.MAX_VALUE;break;
            }
            if(d<best-.018){best=d;stalled=0;}else stalled++;
            double speed=path.size()==1?min(1,d*2.3):1;
            return new Point((node.x()-at.x())*speed/d,(node.z()-at.z())*speed/d);
        }
        return null;
    }
    @SubscribeEvent public static void movement(MovementInputUpdateEvent event){
        if(FloorTide.blocking()){
            Input locked=event.getInput();
            locked.f_108567_=locked.f_108566_=0;
            locked.f_108568_=locked.f_108569_=locked.f_108570_=locked.f_108571_=locked.f_108572_=false;
            return;
        }
        if(!active())return;
        var mc=Minecraft.m_91087_();
        LocalPlayer p=mc.f_91074_;
        if(p==null||p.m_20159_()||p.m_5833_())return;
        Input keys=event.getInput();
        float f=keys.f_108567_,l=keys.f_108566_;
        if(mc.f_91080_!=null||choosing()){
            if(reward())park(VaultNet.frame());else stop();
            keys.f_108567_=keys.f_108566_=0;return;
        }
        Point move;
        if(abs(f)+abs(l)>.0001f){
            manualControl();stop();
            double angle=toRadians(YAW)-atan2(l,f),speed=min(1,hypot(f,l));
            move=new Point(-sin(angle)*speed,cos(angle)*speed);
        }else move=drive(p);
        var state=VaultNet.frame();
        Entity target=state==null||state.target()==0?null:mc.f_91073_.m_6815_(state.target());
        boolean aim=target!=null&&target.m_6084_();
        if(!aim&&move==null)return;
        double dx=aim?target.m_20185_()-p.m_20185_():move.x();
        double dz=aim?target.m_20189_()-p.m_20189_():move.z();
        float yaw=(float)toDegrees(atan2(-dx,dz));
        float diff=(yaw-p.m_146908_())%360f;
        if(diff>180)diff-=360;if(diff< -180)diff+=360;
        p.m_146922_(p.m_146908_()+diff);
        p.m_146926_(aim?(float)toDegrees(atan2(p.m_20188_()-target.m_20188_(),max(.1,hypot(dx,dz)))):10f);
        if(move==null)return;
        if(!aim){
            keys.f_108567_=(float)hypot(move.x(),move.z());keys.f_108566_=0;
        }else{
            Point axes=Navigation.controls(move.x(),move.z(),yaw);
            keys.f_108567_=(float)axes.x();keys.f_108566_=(float)axes.z();
        }
    }
}
