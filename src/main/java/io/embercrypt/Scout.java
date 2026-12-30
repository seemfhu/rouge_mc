package io.embercrypt;

import java.util.*;
import java.util.stream.Collectors;

/** Read-only preview of the server's roster selection. No random state or packets. */
public record Scout(String party,String left,String right,Foe boss,Foe rival,Route route){
    public record Route(String rooms,String hunt){}
    public static Scout floor(Atlas map,int origin){
        String guards=Bestiary.mapParty(map,origin,Branch.HALL).stream()
            .map(Bestiary::title).collect(Collectors.joining(" · "));
        if(Moon.city(map)){
            String first=Bestiary.mapParty(map,origin,Branch.HUNT).stream()
                .map(Bestiary::title).collect(Collectors.joining(" · "));
            return new Scout(guards,"","",describe(Bestiary.LUNAR),describe(Bestiary.LOCKKEEPER),
                    new Route("单闸制胜 +12 金币  ·  双闸消潮",first));
        }
        String hunt=map.nodes().stream().filter(n->n.role()==Branch.HUNT).findFirst()
            .map(n->(n.row()+1)+"段 · "+Bestiary.mapParty(map,origin,Branch.HUNT).get(0).title())
            .orElse("无猎场");
        var route=new Route(map.nodes().size()+" 间 · "+map.rows()+" 段",hunt);
        return new Scout(guards,"","",describe(Bestiary.mapBoss(map,origin,false)),
            describe(Bestiary.mapBoss(map,origin,true)),route);
    }
    public record Foe(String name,String body,String moves,String tip){}
    public static Scout floor(int tier,int origin){
        if(tier<0||tier>=Arena.TIERS)throw new IllegalArgumentException("tier");
        int room=tier*3;
        String guards=Bestiary.party(room,origin,0).stream().map(Bestiary::title).collect(Collectors.joining(" · "));
        return new Scout(guards,wing(room+1,origin,-1),wing(room+1,origin,1),
            describe(Bestiary.boss(tier,origin,false)),describe(Bestiary.boss(tier,origin,true)),null);
    }
    private static String wing(int room,int origin,int side){
        var branch=Branch.at(room,side,origin);
        if(branch==Branch.HUNT)return "猎场 · "+Bestiary.party(room,origin,side).get(0).title();
        return branch.title+" · "+Visitor.at(branch).label;
    }
    private static Foe describe(Bestiary b){
        if(b==Bestiary.LUNAR)return new Foe(b.title(),"溺尸","月刃狙击 · 暗流双涡 · 月蚀双轨 · 坠印",
                "单闸每三招双带潮汐，走中央水道");
        String[] details=switch(b){
            case LOCKKEEPER -> new String[]{"卫道士","侧移躲贯刺，双涡时前后撤"};
            case GARDEN -> new String[]{"尸壳","躲到背后，留步避开三片落樱"};
            case ICE -> new String[]{"流浪者","贴身躲冰环，拉远钻箭缝"};
            case SMITH -> new String[]{"卫道士","带走落印，重锤蓄力时退开"};
            case MOONSHOT -> new String[]{"骷髅","横移躲开双轨，避开十字交点"};
            case CORE -> new String[]{"劫掠兽","践踏向外跑，震波回内圈"};
            case SEA -> new String[]{"溺尸","绕后躲浪，前后穿过双涡"};
            case JUDGE -> new String[]{"凋灵骷髅","远离大回斩，再走入剑阵空隙"};
            case KING -> new String[]{"劫掠兽","留闪避给落星，光轮时贴近"};
            case BROOD -> new String[]{"蜘蛛","先出三角，剪牙时站两侧"};
            case URSA -> new String[]{"北极熊","沿爪缝跑，雪崩时横移"};
            case KILN -> new String[]{"烈焰人","避开双环，改用普攻或冰系"};
            case MIRROR -> new String[]{"唤魔者","离开交叉点，再避开两座十字"};
            case DUKE -> new String[]{"猪灵蛮兵","绕到斧后，双圆落下时侧移"};
            case DEEP -> new String[]{"女巫","躲进环心，潮隙间换位"};
            case LION -> new String[]{"疣猪兽","离开獠牙，站进狮吼的扇隙"};
            case WEAVER -> new String[]{"幻术师","八芒星锁定后斜穿两臂之间"};
            default -> throw new IllegalArgumentException("not a boss");
        };
        var names=new LinkedHashSet<String>();
        for(var row:b.patterns)names.add(row[0].title);
        for(var row:b.patterns)for(var move:row)if(names.size()<3)names.add(move.title);
        return new Foe(b.title(),details[0],String.join(" · ",names),details[1]);
    }
}
