package io.embercrypt.client;
import io.embercrypt.*;
import java.util.List;
import static io.embercrypt.Journey.Phase.*;

public final class SkyCheck {
    static final TideCycle s=Daybreak.sky;
    static VaultNet.Frame frame(int room, Journey.Phase phase, int wave) {
        return new VaultNet.Frame(room,phase.ordinal(),0,wave,0,0,0,50,50,0,0,0,2048,0,0,0,0,0)
                .route(Moon.EXPEDITION+529,6,0);
    }
    static Battle boss(int hp) {
        return new Battle(14,2048,6,44,hp,100,0,0,List.of());
    }
    public static void main(String[] args) throws Exception {
        for(String c:"StormFront Squall WorldGrade DepthCue Lagoon MoonVista FloorTide Look Drift Daybreak TideCycle".split(" "))
            Class.forName("io.embercrypt.client."+c,false,SkyCheck.class.getClassLoader()).getDeclaredMethods();
        var storm=frame(14,COMBAT,0);
        var choice=frame(14,COMPLETE,0);
        var wave=frame(14,READY,1);
        assert Daybreak.court(storm)&&wave.endless()==1;
        assert !Daybreak.court(frame(11,COMBAT,0));
        Daybreak.update(storm,boss(100),0,false,true);
        assert s.active&&s.rain>.5f&&!s.endless&&s.wet<.12f;
        assert !Drift.hot(0,1.2f,0,1,.345f,.086f);
        for(int i=1;i<=40;i++) Daybreak.update(storm,boss(45),i*.05,false,true);
        float high=s.wet;
        assert high>.60f&&high<.93f;
        Daybreak.update(storm,null,2.05,false,true);
        Daybreak.update(storm,boss(90),2.1,false,true);
        assert s.wet>=high;
        for(int i=43;i<=80;i++) Daybreak.update(choice,null,i*.05,false,true);
        assert s.wet>.99f&&s.rain>.99f&&!s.endless;
        assert Daybreak.precipitate(true,choice);
        assert Drift.hot(0,1.2f,0,1,.345f,.086f);
        assert !Drift.hot(0,8,0,1,.345f,.086f);
        assert !Drift.hot(0,1.2f,0,.2f,.345f,1);
        assert !Drift.hot(30,1.2f,0,1,.345f,.086f);
        var sprites=Drift.class.getDeclaredField("sprites"); sprites.setAccessible(true);
        for(int q=0;q<4;q++){
            sprites.setInt(null,0);
            Drift.courtMist(new float[16],0,0,0,1,q,1,new float[]{0,1.5f,0,1},new float[]{1,.345f,.086f,1});
            assert sprites.getInt(null)==(q==1||q==2?3:0);
        }
        int oldFog=Look.fog(4);
        float oldCurtain=s.curtain;
        Daybreak.update(wave,null,4.05,true,true);
        assert s.rain==0&&s.endless&&s.progress==0&&s.wet>.99f&&s.curtain==oldCurtain;
        for(int i=82;i<=120;i++) Daybreak.update(wave,null,i*.05,true,true);
        assert s.progress==0;
        for(int i=1;i<=100;i++){
            float previous=s.dawn;
            Daybreak.update(frame(14,COMBAT,i<=48?1:2),null,6+i*.05,false,true);
            assert s.rain==0&&s.dawn>=previous&&Squall.flash(1.15f)==0;
            if(i==48) assert Math.abs(s.dawn-.5)<.01f;
        }
        assert s.progress==1&&s.curtain==0&&s.wet<.19f&&oldFog!=Look.fog(4);
        assert !StormFront.active(wave)&&!Daybreak.precipitate(true,wave);
        assert !Drift.hot(0,1.2f,0,1,.345f,.086f);
        Daybreak.update(frame(14,COMBAT,900),null,28,false,true);
        assert s.progress==1&&s.dawn==1;
        Daybreak.update(storm,boss(100),29,false,true);
        assert !s.endless&&s.dawn==0&&s.rain>0&&s.wet<.12f;
        Daybreak.update(frame(2,READY,0),null,30,false,true);
        assert !s.active;
        Daybreak.update(frame(14,COMBAT,2),null,31,false,true);
        assert s.active&&s.endless&&s.progress==1&&s.rain==0;
        Daybreak.reset();
        assert !s.endless&&!s.active;
        System.out.println("SkyCheck passed: class verification, HP, menu, steam, dry onset, 4.8 s light, later waves, re-entry and reset.");
    }
}
