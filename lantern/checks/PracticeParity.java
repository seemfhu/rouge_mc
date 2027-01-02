package io.embercrypt;
public class PracticeParity {
    public static void main(String[] args){
        for(int f=0;f<5;f++){
            var b = new FireBuild();
            b.form=f;
            b.levels[4]=3;
            b.reserve=100000;
            var m = FireMana.get(null,b);
            var v = new FireView(0,0,b,m,false);
            v.mana=v.max;
            var t = new Practice.Trial(b);
            t.mp=t.max;
            var samples = LanternPractice.estimate(v);
            for(int i=0;i<10;i++){
                for(int j=0;j<20;j++)t.step();
                assert samples[i].shots()==t.count;
                assert samples[i].mana()==Math.round(t.mp);
                assert samples[i].damage()==Math.round(t.damage);
            }
        }
        System.out.println("PASS 5x10 mana, damage and shots");
    }
}
