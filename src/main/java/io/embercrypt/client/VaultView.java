package io.embercrypt.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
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
    private static Camera camera,steady;
    static Point dodgeStep(){return evadeTicks>0&&!path.isEmpty()?path.peekFirst():null;}
    static Camera projection(){return camera;}
    static double u=.18,v=.14;
    private static final ArrayDeque<Point> path=new ArrayDeque<>();
    private static Level previous;
    private static int stalled,miss;
    private static double best;
    private static Point rejected,lastGoal;
    private static boolean held;
    private static int holdTicks;
    static boolean sheet,spellMenu,book,guide;
    private static boolean pursuing,manual,starting;
    private static int chaseTicks,lastPrey=-1,evadeTicks;
    private static int override;
    private static boolean water(){
        var f=VaultNet.frame();return f!=null&&Moon.series(f.seed());
    }
    static void toggle(){override=0;toggleHunt();}
    private static void intervene(){
        if(!water()){manualControl();return;}
        // A click, drag or WASD nudge only borrows control until that move finishes.
        onward=null;override=12;evadeTicks=advanceTicks=0;pursuing=false;
    }
    private static void manualControl(){
        onward=null;
        var f=VaultNet.frame();
        if(!manual&&f!=null&&(f.hunt()>=0||starting)){
            starting=false;manual=true;VaultNet.act(VaultNet.HUNT,0);
        }
        pursuing=false;
    }
    private static void toggleHunt(){
        var f=VaultNet.frame();
        if(f==null||f.offer()!=0)return;
        if(starting||f.hunt()>=0&&!manual){manualControl();stop();return;}
        onward=null;stop();enableHunt();
    }
    private static void enableHunt(){
        manual=false;starting=true;VaultNet.act(VaultNet.HUNT,1);
    }
    private static void pursue(VaultNet.Frame f){
        // Leave the first approach to the player. Never seed a path from
        // READY until the server confirms the team has entered combat.
        if(f==null||f.atEntry()||f.hunt()<0||manual||f.phase()>1){
            if(pursuing)stop();
            return;
        }
        Point at=playerPos(),goal;
        if(water()){
            var battle=VaultNet.battle();
            if(battle!=null&&!battle.matches(f))battle=null;
            if(evadeTicks>0&&planned!=null&&!path.isEmpty()){
                // A fresh warning can land on the escape route before the first
                // wind-up finishes. Retire the old walk even if a new one fails.
                if(WaterDodge.clear(planned,battle)
                        &&(!WaterDodge.clear(at,battle)||WaterDodge.clear(path.peekFirst(),battle)))return;
                stop();evadeTicks=0;
            }
            var dodge=WaterDodge.escape(f,battle,at,VaultView::terrain);
            if(!dodge.isEmpty()){
                stop();pursuing=true;path.addAll(dodge);planned=dodge.get(dodge.size()-1);
                stalled=chaseTicks=0;lastPrey=-1;best=Double.MAX_VALUE;
                evadeTicks=battle.casts().stream().mapToInt(Battle.Cast::left).max().orElse(0)+1;
                return;
            }
        }
        if(evadeTicks>0)return;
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
            boolean weapon=stats.weapon()==Weapon.SPELL||stats.weapon().enabled()&&!stats.emptyBow();
            double range=weapon?stats.radius():f.skills().canAim()&&!f.skills().low()?Skill.RANGE:
                    f.skills().skill()==Skill.SHOCK||f.skills().reserve()==Skill.SHOCK?4:f.formations()!=0?Skill.RANGE:0;
            if(water()){
                formation(f,foe,at,goal,new Point(cx+.5,cz+.5),range);
                return;
            }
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
    private static void formation(VaultNet.Frame f,Entity foe,Point at,Point goal,Point center,double reach){
        var alerts=VaultNet.battle();
        if(alerts!=null&&!alerts.matches(f))alerts=null;
        if(pursuing&&lastPrey==f.hunt()&&chaseTicks-->0
                &&(path.isEmpty()||WaterDodge.clear(path.peekFirst(),alerts)))return;
        var mc=Minecraft.m_91087_();
        Weapon w=f.stats().weapon();
        var others=new ArrayList<Point>(4);
        if(w==Weapon.AXE||w==Weapon.BOW||w==Weapon.SPELL){
            int y=ground();
            var zone=new AABB(center.x()-9.5,y-3,center.z()-9.5,center.x()+9.5,y+4,center.z()+9.5);
            for(var m:mc.f_91073_.m_45976_(Mob.class,zone)){
                if(m==foe||!m.m_6084_()||!mc.f_91074_.m_142582_(m))continue;
                others.add(new Point(m.m_20185_(),m.m_20189_()));
                if(others.size()==8)break;
            }
        }
        var next=WaterStyle.route(w,reach,at,goal,others,center,mc.f_91074_.m_142582_(foe),alerts,VaultView::terrain);
        if(next.isEmpty()||!next.get(0).equals(path.peekFirst())){stalled=0;best=Double.MAX_VALUE;}
        path.clear();path.addAll(next);planned=path.peekLast();
        pursuing=true;lastPrey=f.hunt();chaseTicks=4;
    }
    private static void showBook(int id){
        suspend();sheet=spellMenu=false;book=true;
        CollectionBook.open(id,VaultNet.frame());
    }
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
    private static int routeTick,advanceTicks;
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
        // A late card at the departure room suspends (but does not consume)
        // the player's chosen fork. Arrival cards are handled by the new room.
        if(trip!=null&&trip.pendingAtSource(f)){suspend();return;}
        if(trip!=null&&Minecraft.m_91087_().f_91074_!=null)onward=trip.resume(f,playerPos());
        stop();
    }
    static double progress(){return trip==null?0:trip.progress(playerPos());}
    private static void chooseRoute(int direction){
        var f=VaultNet.frame();
        if(walking()){manualControl();stop();return;}
        if(Crossing.next(f)<0||!ready())return;
        // A revisit on the chart is deliberate exploration. Pause the tour so
        // it won't undo the player's return by walking straight back out.
        if(Moon.city(f.atlas())&&Moon.cleared(f.visited(),direction))manualControl();
        else if(manual||f.hunt()<0&&!starting)enableHunt();
        beginRoute(f,direction);
    }
    private static void beginRoute(VaultNet.Frame f,int direction){
        onward=null;stop();
        if(direction<0||Crossing.next(f)<0||!ready())return;
        if(f.atlas()==null)direction=direction==0?-1:1;
        if(Moon.city(f.atlas())&&direction!=MoonTravel.LIFT&&MoonTravel.path(f,localNode(f),direction).size()<2)return;
        trip=new Crossing(f,playerPos(),direction);routeTick=0;
        followBridge(f);
    }
    private static void advance(VaultNet.Frame f){
        int target=manual||onward!=null||sheet?-1:Crossing.automatic(f);
        if(target<0){advanceTicks=0;pursue(f);return;}
        if(pursuing)stop();
        // Give the server time to publish queued rewards; no optimistic room changes.
        if(++advanceTicks>=5)beginRoute(f,target);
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
        ImpactShake.clear();
        override=0;onward=null;stop();sheet=book=spellMenu=guide=false;arrivedRoom=-1;
    }
    // Discard coordinates from the old floor. Keep the selected route
    // and mouse hold so they can continue once the new map arrives.
    static void floorArrived(VaultNet.PassageCue cue){
        onward=null;arrivedRoom=cue.room();arrivedOrigin=cue.origin();guide=false;
        path.clear();planned=lastGoal=rejected=null;
        miss=stalled=routeTick=chaseTicks=evadeTicks=0;
        best=Double.MAX_VALUE;lastPrey=-1;pursuing=false;camera=steady=null;
        ImpactShake.clear();
        if(held)holdTicks=3;
    }
    private static void stop(){
        trip=null;suspend();
    }
    // Opening a book or a vanilla menu pauses locomotion without forgetting a fork.
    private static void suspend(){
        advanceTicks=routeTick=0;planned=null;pursuing=false;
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
        camera=steady=new Camera(x,y,z,halfHeight(),aspect());
    }
    public static Camera follow(Entity focus,double x,double y,double z){
        anchor(x,y,z);
        camera=ImpactShake.apply(steady,focus,System.nanoTime());
        return camera;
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
    private static boolean readingDuringFight(VaultNet.Frame f){
        return Minecraft.m_91087_().f_91080_ instanceof TacticalScreen panel&&panel.inspecting()&&
                f!=null&&f.phase()==Journey.Phase.COMBAT.ordinal()&&f.offer()==0&&f.hunt()>=0&&water();
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.m_91087_();
        if(previous!=mc.f_91073_){
            QuayRise.reset();
            arrivedRoom=-1;
            previous=mc.f_91073_;onward=null;stop();camera=steady=null;lastFocus=focusAge=0;sheet=spellMenu=book=guide=manual=starting=false;u=.18;v=.14;
            ImpactShake.clear();
            if(inside())ImpactShake.load();
            if(!inside())VaultNet.clear();
        }
        var state=VaultNet.frame();
        TacticalFlow.tick(state,inside());
        if(!awaitingMap(state))arrivedRoom=-1;
        if(water()&&inside())enabled=true;
        if(state==null||state.hunt()<0)manual=false;
        if(state==null||state.hunt()>=0||state.offer()!=0)starting=false;
        if(onward!=null&&(!active()||!onward.valid(state)))onward=null;
        if(state==null||state.hunt()<0||state.phase()!=Journey.Phase.COMBAT.ordinal())evadeTicks=0;
        else if(evadeTicks>0)evadeTicks--;
        if(!active()||!FieldGuide.allowed(state))guide=false;
        if(state==null||!active()||state.offer()!=0)spellMenu=book=false;
        boolean can=ready()&&!choosing();
        if(!can||!water()||state.phase()!=Journey.Phase.COMBAT.ordinal())ImpactShake.clear();
        if(water()){
            sheet=book=spellMenu=guide=false;
            if(state.offer()!=0||state.hunt()<0)override=0;
        }else focus(can);
        if(readingDuringFight(state)){
            // Keep evasion and attacks alive, but never route into a new room under the book.
            held=false;override=0;pursue(state);
        }else if(!can){
            if(reward())park(state);else if(active()&&state!=null)suspend();else stop();
            sheet=false;
        }
        else if(onward!=null&&onward.ready(state)&&!awaitingMap(state)){
            int target=onward.target();
            beginRoute(state,target);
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
        else if(water()&&override>0){if(path.isEmpty())override--;}
        else if(!awaitingMap(state))advance(state);
        Spoils.tick(inside());
        Harvest.tick(inside());
        VaultAir.tick(state);
        if(miss>0)miss--;
    }
    private static Surface terrain(Tile t){
        var level=Minecraft.m_91087_().f_91073_;
        if(level==null||abs(t.x())>56||t.z()>MoonCity.ENTRY_Z+2||t.z()< -29000000-Atlas.EXPEDITION)return VOID;
        return Ground.read(level,t.x(),ground()-1,t.z());
    }
    static Point moveGoal(){return !walking()&&!pursuing&&!choosing()?path.peekLast():null;}
    static Point missedGoal(){return miss>0&&!choosing()?rejected:null;}
    private static Point hit(Camera view){
        // Intersect the five possible walking planes front to back. On an orthographic
        // view a lamp in the foreground can cover an entire landing behind it. Only
        // the top of a walkable tile owns a click, not the decoration over it.
        int base=ground();
        for(int step=Surface.SUMMIT.steps;step>0;step--){
            Point p=view.ray(u,v,base+step*.5);
            if(terrain(p.tile()).steps==step)return p;
        }
        // Flat decks, wall/chest approaches and empty space use the original fallback.
        return view.ray(u,v,base);
    }
    private static void steer(boolean follow){
        if(camera==null)return;
        sampledU=u;sampledV=v;
        LocalPlayer p=Minecraft.m_91087_().f_91074_;
        // Clicks pick the visible tile. Holding still must not steer the player
        // back and forth as the camera recoils.
        Point from=new Point(p.m_20185_(),p.m_20189_()),goal=hit(follow?steady:camera);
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
        suspend();sheet=book=false;spellMenu=true;
        ForgePanel.open(VaultNet.frame());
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
        if(water()){
            if(e.getButton()!=0)return;
            if(WaterHud.click(width,height,VaultNet.frame())||reward())return;
            intervene();stop();held=true;pressU=u;pressV=v;steer(false);return;
        }
        if(reward()){
            guide=book=spellMenu=false;park(VaultNet.frame());if(e.getButton()==0)choose(VaultHud.hover(width,height));
        }else if(guide){
            guide=e.getButton()==0&&FieldGuide.click(width,height);
        }else if(book){
            book=e.getButton()==0?CollectionBook.click(width,height):CollectionBook.back();
        }else if(spellMenu){
            spellMenu=e.getButton()==0&&ForgePanel.click(width,height,VaultNet.frame());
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
            chooseRoute(VaultHud.nextChoice(width,height,VaultNet.frame()));
        }else if(e.getButton()==0&&MoonHud.contains(width,height,VaultNet.frame())){
            return; // A locked island or deep water isn't a ground click.
        }else if(e.getButton()==0){
            manualControl();stop();held=true;pressU=u;pressV=v;steer(false);
        }
        else skill(VaultNet.SHOCK);
    }
    @SubscribeEvent public static void crosshair(RenderGuiOverlayEvent.Pre e){
        if(inside()&&water()){
            var id=e.getOverlay().id();
            if(VanillaGuiOverlay.HOTBAR.id().equals(id)||VanillaGuiOverlay.FOOD_LEVEL.id().equals(id)
                ||VanillaGuiOverlay.PLAYER_HEALTH.id().equals(id)||VanillaGuiOverlay.ARMOR_LEVEL.id().equals(id)
                ||VanillaGuiOverlay.EXPERIENCE_BAR.id().equals(id)||VanillaGuiOverlay.ITEM_NAME.id().equals(id)){
                e.setCanceled(true);return;
            }
        }
        if(active()&&(VanillaGuiOverlay.CROSSHAIR.id().equals(e.getOverlay().id())
            ||sheet&&VanillaGuiOverlay.PLAYER_LIST.id().equals(e.getOverlay().id())))e.setCanceled(true);
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST) public static void draw(RenderGuiEvent.Post e){
        if(!ready())return;
        var g=e.getGuiGraphics();width=g.m_280182_();height=g.m_280206_();
        var f=VaultNet.frame();
        if(camera!=null&&!choosing()){
            if(!sheet)Spoils.draw(g,camera,e.getPartialTick());
            if(f!=null&&f.target()!=0){
                Entity foe=Minecraft.m_91087_().f_91073_.m_6815_(f.target());
                if(foe!=null&&foe.m_6084_())VaultHud.foe(g,camera,foe,f);
            }
        }
        if(camera!=null&&!sheet)Harvest.draw(g,camera,e.getPartialTick());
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
        if(TacticalFlow.intercept(e)||!guide||e.getNewScreen()==null)return;
        guide=false;
        var mc=Minecraft.m_91087_();
        if(e.getNewScreen() instanceof net.minecraft.client.gui.screens.PauseScreen
                &&mc.f_91080_==null&&mc.m_91302_()&&active()&&FieldGuide.allowed(VaultNet.frame()))
            e.setCanceled(true);
    }
    @SubscribeEvent public static void key(InputEvent.Key e){
        if(FloorTide.blocking())return;
        if(water()&&inside()){
            if(e.getAction()==1&&ready()){
                int key=e.getKey();
                if(key==91)span=min(30f,span+1.5f);
                else if(key==93)span=max(9f,span-1.5f);
                else if(key==295&&(e.getModifiers()&2)!=0)QuayRise.toggle(); // Ctrl + F6
                else if(key==297){
                    if((e.getModifiers()&2)!=0)DepthCue.cycleQuality();
                    else if((e.getModifiers()&1)!=0)DepthCue.toggle();else VaultAir.toggle();
                }
                else if(key==299)ImpactShake.toggle((e.getModifiers()&1)!=0); // F10 / Shift+F10
                else WaterHud.key(key,VaultNet.frame());
            }
            return;
        }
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
            if(key==256)spellMenu=false;
            return;
        }
        if(key==91)span=min(30f,span+1.5f);
        if(key==93)span=max(9f,span-1.5f);
        if(key==72)VaultNet.act(VaultNet.POTION,0);
        if(key==75)skill(VaultNet.SHOCK);
        if(key==VaultKeys.DASH&&camera!=null){
            Point aim=hit(steady);
            int yaw=(int)round(toDegrees(atan2(steady.x()-aim.x(),aim.z()-steady.z())));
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
        if(readingDuringFight(VaultNet.frame())){
            f=l=keys.f_108567_=keys.f_108566_=0;
        }else if(mc.f_91080_!=null||choosing()){
            if(reward())park(VaultNet.frame());else suspend();
            keys.f_108567_=keys.f_108566_=0;return;
        }
        Point move;
        if(abs(f)+abs(l)>.0001f){
            intervene();stop();
            double angle=toRadians(YAW)-atan2(l,f),speed=min(1,hypot(f,l));
            move=new Point(-sin(angle)*speed,cos(angle)*speed);
        }else move=drive(p);
        var state=VaultNet.frame();
        if(water()&&move!=null&&state.hunt()>=0&&hypot(move.x(),move.z())>.78)p.m_6858_(true);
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
