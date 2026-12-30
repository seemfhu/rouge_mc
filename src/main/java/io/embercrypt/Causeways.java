package io.embercrypt;

import io.embercrypt.Atlas.Node;
import io.embercrypt.Navigation.Point;
import io.embercrypt.Navigation.Tile;

import java.util.*;
import static io.embercrypt.Arena.*;
import static java.lang.Math.*;

/** Bridge decks in atlas coordinates, with no dependency on world or chunk state.
 * d increases northward. Each band occupies d=10 through gap-10 exclusively.
 * Sources own their broken piers. Shared endpoints may fan out or merge; no
 * transverse road is added between unrelated exits in the same row. */
public final class Causeways {
    private Causeways(){}
    public record Bonus(int x,int z,boolean spring,int source){}
    private static final int GAP_AT=15, SPLIT=20;

    private static int variant(Node n){
        return floorMod(13*n.x()+19*n.z()+7*n.index()+n.role().ordinal(),64);
    }
    private static Bonus bonus(Node n,int side){
        int v=variant(n);
        int span=8+floorMod(v+side,3);
        return new Bonus(n.x()+side*span,n.z()-GAP_AT+floorMod(v*side,3)-1,
                (side<0)==((v&1)==0),n.index());
    }
    public static List<Bonus> bonuses(Atlas plan){
        var all=new ArrayList<Bonus>();
        for(Node n:plan.nodes())if(!n.exits().isEmpty()){
            all.add(bonus(n,-1));all.add(bonus(n,1));
        }
        return List.copyOf(all);
    }

    /** The same integer curve drives both the deck and the crossing waypoint.
     * An offset common to the whole band keeps parallel roads in sorted order. */
    private static int lane(int tier,Node from,Node to,int d){
        int length=from.z()-to.z()-12-SPLIT;
        int k=d-SPLIT;
        int bend=floorMod(5*tier+from.z(),7)-3;
        double t=k/(double)length;
        return (int)round(from.x()+(to.x()-from.x())*t+bend*4*t*(1-t));
    }
    public static Point via(Atlas plan,Node from,Node to){
        int d=(SPLIT+from.z()-to.z()-12)/2;
        return new Point(lane(plan.tier(),from,to,d)+.5,from.z()-d+.5);
    }

    public static List<Column> build(Atlas plan){
        var out=new ArrayList<Column>();
        var bands=new LinkedHashMap<Integer,Band>();
        for(Node n:plan.nodes())if(!n.exits().isEmpty()){
            int end=plan.node(n.exits().get(0)).z();
            Band band=bands.computeIfAbsent(n.z(),z->new Band(plan.tier(),z,z-end));
            band.pier(n);
            for(int exit:n.exits())band.link(n,plan.node(exit));
        }
        for(Band b:bands.values())b.finish(out);
        return List.copyOf(out);
    }

    private static final class Band {
        final int tier,z,gap;
        final Palette p;
        final Map<Tile,String> deck=new LinkedHashMap<>();
        final Map<Tile,Integer> grade=new HashMap<>();
        final Map<Tile,Bonus> features=new HashMap<>();
        final Set<Tile> holes=new HashSet<>();
        final Set<Tile> tips=new HashSet<>();
        Band(int tier,int z,int gap){
            this.tier=tier;this.z=z;this.gap=gap;p=Arena.palette(tier);
        }

        // Two side paths bypass an entirely absent 3x3 section. Keep the nearest
        // corners wide so a moving player can round the broken lip without jumping.
        void pier(Node n){
            int v=variant(n),peak=(v&2)==0?2:4;
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)
                holes.add(new Tile(n.x()+i,n.z()-GAP_AT+j));
            for(int side=-1;side<=1;side+=2){
                Bonus b=bonus(n,side);
                features.put(new Tile(b.x,b.z),b);
                int bypass=4+floorMod(v+side,2);
                String inlay=b.spring?"waxed_oxidized_cut_copper":"waxed_cut_copper";
                for(int d=10;d<SPLIT;d++)for(int a=0;a<=13;a++){
                    int x=n.x()+a*side,offset=abs(d-GAP_AT);
                    int u=abs(x-b.x),w=abs(z-d-b.z),r=max(u,w);
                    boolean court=switch((tier+v)%4){
                        case 0 -> u*u+w*w<=10;
                        case 1 -> r<=3&&u+w<=4;
                        case 2 -> r<=2||u==0&&w==3;
                        default -> u<=3&&w<=2&&u+w<=4;
                    };
                    boolean lane=offset<=1?a>=3&&a<=bypass:a<=bypass&&offset<=3;
                    boolean jetty=offset<=1&&a>=bypass&&a<abs(b.x-n.x());
                    if(!court&&!lane&&!jetty&&!(a<=1&&offset>=2))continue;
                    Tile t=new Tile(x,z-d);
                    int h=min(peak,min(d-10,SPLIT-1-d));
                    h=min(h,max(0,r-2));
                    grade.put(t,h);
                    String tile=a==0?Atelier.pave(tier):p.stone();
                    if(court){
                        tile=b.spring?"prismarine_bricks":"smooth_sandstone";
                        if(r==2)tile=u*w==0?(b.spring?"sea_lantern":"ochre_froglight"):inlay;
                        if(r==0)tile=b.spring?"sea_lantern":"gilded_blackstone";
                    }else if(a<=1&&offset==2){
                        tile=a==0?Atelier.gem(tier):"chiseled_polished_blackstone";
                        tips.add(t);
                    }else if(a==3||a>=4&&offset==0||offset==2&&a>=2)tile=inlay;
                    deck.put(t,tile);
                }
            }
        }

        // Dilation of a contiguous centre line by a 3x3 square gives full
        // shoulder clearance even when an edge is nearly horizontal.
        void link(Node from,Node to){
            int stop=gap-12;
            int previous=from.x();
            for(int d=SPLIT;d<=stop;d++){
                int x=lane(tier,from,to,d);
                int half=(int)round((x+previous)*.5);
                for(int i=min(x,previous);i<=max(x,previous);i++){
                    int row=abs(i-previous)<abs(half-previous)?d-1:d;
                    for(int a=-1;a<=1;a++)for(int b=-1;b<=1;b++){
                        Tile t=new Tile(i+a,z-row+b);
                        deck.putIfAbsent(t,(i+a+row-b)%4==0?p.tile():p.stone());
                    }
                    deck.put(new Tile(i,z-row),Atelier.pave(tier));
                }
                if(d==stop||d==(SPLIT+stop)/2)deck.put(new Tile(x,z-d),to.role().gem);
                previous=x;
            }
            for(int a=-1;a<=1;a++)deck.put(new Tile(to.x()+a,to.z()+10),
                    a==0?Atelier.lamp(tier):Atelier.band(tier));
        }
        int height(Tile t){
            int d=z-t.z();
            if(d<SPLIT-1)return grade.getOrDefault(t,0);
            return min(tier%3==2?4:2,min(d-SPLIT+1,gap-10-d));
        }
        void finish(List<Column> result){
            var rim=new LinkedHashMap<Tile,Integer>();
            for(var e:deck.entrySet()){
                Tile t=e.getKey();
                int x=t.x(),y=t.z(),h=height(t);
                Bonus b=features.get(t);
                var cells=base(t,e.getValue());
                if(b!=null){
                    if(b.spring){
                        cells.add(new Cell(x,Y+1,y,"prismarine_bricks"));
                        cells.add(new Cell(x,Y+2,y,"emerald_block"));
                        cells.add(new Cell(x,Y+3,y,"sea_lantern"));
                        cells.add(new Cell(x,Y+4,y,"lime_stained_glass"));
                    }else cells.add(new Cell(x,Y+1,y,"chest"));
                }
                if(tips.contains(t)||b!=null){
                    int depth=2+floorMod(11*x+7*y,3);
                    for(int i=2;i<=depth;i++)cells.add(new Cell(x,Y-i,y,i==depth?p.crest():p.base()));
                    if(b!=null||e.getValue().equals(Atelier.gem(tier))){
                        cells.add(new Cell(x,Y-depth-1,y,"chain"));
                        cells.add(new Cell(x,Y-depth-2,y,Atelier.lamp(tier)));
                    }
                }
                result.add(Terraces.raise(new Column(x,y,List.copyOf(cells)),h,tier));
                for(int s=-1;s<=1;s+=2){
                    border(rim,t.step(s,0),h);border(rim,t.step(0,s),h);
                }
            }
            for(var e:rim.entrySet()){
                Tile t=e.getKey();
                int x=t.x(),y=t.z();
                var cells=base(t,Atelier.band(tier));
                if(floorMod(3*x+y,8)==0){
                    cells.add(new Cell(x,Y+1,y,p.trim()));
                    cells.add(new Cell(x,Y+2,y,Atelier.lamp(tier)));
                }else cells.add(new Cell(x,Y+1,y,tier%2==0?"mossy_stone_brick_wall":"polished_blackstone_brick_wall"));
                result.add(Terraces.raise(new Column(x,y,List.copyOf(cells)),e.getValue(),tier));
            }
        }
        ArrayList<Cell> base(Tile t,String top){
            var b=new ArrayList<Cell>();
            b.add(new Cell(t.x(),Y-1,t.z(),p.base()));
            b.add(new Cell(t.x(),Y,t.z(),top));
            return b;
        }
        void border(Map<Tile,Integer> rim,Tile t,int h){
            if(z-t.z()<10||z-t.z()>gap-10||deck.containsKey(t)||holes.contains(t))return;
            rim.merge(t,h,Math::max);
        }
    }
}
