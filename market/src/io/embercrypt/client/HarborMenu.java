package io.embercrypt.client;

import io.embercrypt.FireCard;
import java.util.ArrayList;
import java.util.List;

/** The menu is a projection of a single PortWire snapshot. Creating or dismissing
 * this view never consumes currency, triggers a vote, or changes a reward. */
final class HarborMenu {
    static final int GAZE=11, VOTE=12;
    record Choice(int action,String title,boolean available) {}
    final String title;
    final int symbol;
    final List<Choice> options=new ArrayList<>(3);
    String lead="",detail="";
    HarborMenu(String title,int symbol){this.title=title;this.symbol=symbol;}
    void add(int action,String title){add(action,title,true);}
    void add(int action,String title,boolean enabled){options.add(new Choice(action,title,enabled));}
    void info(String lead,String detail){this.lead=lead;this.detail=detail;}

    static int nearby(int[] s){
        if(MarketMenu.site(s[9]))return s[9];
        return switch(s[9]){
            case 1 -> s[20]==1||s[20]==2?1:0;
            case 2,3,6,7,8,9,10 -> s[9];
            default -> 0; // empty pier and proximity chests need no player input
        };
    }
    static String name(int[] s,int id){
        if(MarketMenu.site(id))return MarketMenu.name(id,s);
        return switch(id){
            case 1 -> s[20]==1?"渔夫":"流浪商人";
            case 2 -> "巫女";
            case 3 -> "供奉香火";
            case 6 -> "橘猫";
            case 7 -> "悬赏所";
            case 8 -> s[3]==2?"海盗船":"河畔海盗";
            case 9 -> "返港码头";
            case 10 -> "海盗首领";
            case GAZE -> "女神的注视";
            case VOTE -> s[5]==1?"全队登船":"全队返港";
            default -> "";
        };
    }
    static int symbol(int id){
        return switch(id){
            case 2,GAZE -> 38;
            case 3 -> 44;
            case 6 -> 26;
            case 7 -> 34;
            case 8,10 -> 36;
            case 9,VOTE -> 42;
            default -> 4;
        };
    }
    static String quest(int[] s){
        if(s[4]==3)return "已讨伐 · 返回码头";
        if(s[4]==2)return "击败海盗首领";
        if(s[4]==1)return "前往岛心挑战首领";
        if(s[2]==2)return "悬赏完成";
        if(s[3]==1)return "击败河畔海盗";
        if(s[3]==2&&s[2]==1)return "前往河畔乘船";
        if(s[3]==2)return "回悬赏所接取任务";
        if(s[2]==1)return "追击河畔海盗";
        return "";
    }
    static String leadSign(int[] s){
        return switch(s[22]){
            case 1 -> "大吉 · 女神的注视";
            case 2 -> "吉 · 下次基础祝福多一项";
            case 3 -> "平 · 无变化";
            case 4 -> "凶 · 本层生命上限 −6";
            case 5 -> "凶 · 已解签";
            default -> "巫女（说明求签规则）";
        };
    }
    static String chance(int[] s){
        if(s[24]<=0)return "低于 0.01%";
        return (s[24]%100==0?Integer.toString(s[24]/100):Double.toString(s[24]/100.))+"%";
    }
    static HarborMenu build(int[] s,int id,int coins,int form,int choice){
        if(MarketMenu.site(id))return MarketMenu.build(s,id,coins,form,choice);
        var m=new HarborMenu(name(s,id),symbol(id));
        switch(id){
            case 1 -> {
                if(s[21]!=0)m.info("本局已领取","剩余免费刷新 ×"+s[29]);
                else if(s[20]==1){
                    m.info("渔夫（请求帮忙收网）","本局一次，任选一项。免费刷新用于基础祝福。");
                    m.add(20,"收网 · 4 金");
                    m.add(21,"放生 · 免费刷新");
                }else{
                    m.info("流浪商人（展示货物）","本局一次，可免费刷新一轮基础祝福。");
                    m.add(22,coins<5?"还差 "+(5-coins)+" 金":"购买 · 5 金",coins>=5);
                }
            }
            case 2 -> {
                String detail=switch(s[22]){
                    case 1 -> "达成女神祝福条件后，可选择使用。注视跨层保留。";
                    case 2 -> s[30]!=0?"下次基础祝福可四选一。":"已使用额外选项。";
                    case 4 -> "在广场附近寻找橘猫，可以解除本层的生命上限惩罚。";
                    case 5 -> "生命上限已恢复，不额外回血。";
                    case 0 -> "每局一次。大吉获得注视，吉增加选项，平无变化，凶使本层生命上限 −6。";
                    default -> "本局已求签。";
                };
                m.info(leadSign(s),detail);
                if(s[22]==0)m.add(23,"免费求签");
            }
            case 3 -> {
                String last=s[25]>=2&&s[25]-2<FireCard.COUNT?"上次获得「"+FireCard.name(form,s[25]-2)+"」":
                    s[25]==1?"上次未获得祝福":"奖励 · 随机基础祝福";
                m.info("供奉 "+s[23]+" 次  ·  下次 "+chance(s),last+"。每次供奉后，成功率减半。");
                m.add(24,s[34]!=0?"暂无可得祝福":coins<3?"还差 "+(3-coins)+" 金":"供奉一次 · 3 金",coins>=3&&s[34]==0);
            }
            case 6 -> {
                String clue=s[28]==1?"隐藏宝箱已开启":switch(s[27]){
                    case 4 -> "线索 · 货栈后岸";
                    case 5 -> "线索 · 栈道尽头的荷塘";
                    default -> "橘猫（提示宝箱位置）";
                };
                m.info(clue,s[22]==4?"摸猫可解除凶签，恢复生命上限，不额外回血。":
                    s[22]==5?"凶签已解除，生命上限已恢复。":"靠近宝箱自动开启。");
                if(s[26]==0||s[22]==4)m.add(25,s[22]==4?"摸猫 · 解签":"摸猫 · 问路");
            }
            case 7 -> {
                m.info("海岛奇兵"+(s[2]==0?"":" · "+quest(s)),s[2]==2?"已完成岛上挑战。":
                    s[3]==2?"河畔海盗已被击败。接取后，在船边登岛。":
                    "接取后，河畔海盗将主动攻击。击败他们后，可在船边前往老巢。");
                if(s[2]==0)m.add(1,"接取悬赏");
            }
            case 8 -> {
                if(s[3]==2){
                    m.info("海岛奇兵 · "+quest(s),s[2]==1?"前往海盗老巢。多人同行需要全队同意。":
                        s[2]==2?"已完成岛上挑战。":"先到悬赏所接取任务，才能乘船登岛。");
                    if(s[2]==1)m.add(3,"登船");
                }else{
                    m.info("海盗（是否交战）",s[2]==1?"已接取悬赏，海盗已敌对。":"主动开战后，需击败河畔海盗。也可直接离开。");
                    m.add(2,"开战");
                }
            }
            case 9 -> {
                m.info("海岛奇兵 · 返港","返回花港，继续本层探索。多人同行需要全队同意。");
                m.add(4,"返回花港");
            }
            case 10 -> {
                m.info("海岛奇兵 · 岛心场地","开始挑战后，击败海盗首领才能完成悬赏。");
                m.add(7,"挑战首领");
            }
            case GAZE -> {
                if(s[31]==2&&FireCard.gift(s[32])){
                    if(choice==0&&FireCard.gift(s[33])){
                        m.info("选择一项查看效果","同时符合两项条件，仅可激活其中一项。");
                        m.add(-26,FireCard.name(form,s[32]));
                        m.add(-27,FireCard.name(form,s[33]));
                    }else{
                        int index=choice==27&&FireCard.gift(s[33])?33:32;
                        int gift=s[index];
                        m.info("激活「"+FireCard.name(form,gift)+"」",FireCard.desc(form,gift,1));
                        m.add(index==33?27:26,"使用");
                    }
                }else if(s[31]==3)m.info("力量已使用","已获得女神祝福。");
                else m.info("力量潜伏中","达成当前进阶形态的女神祝福条件后，可使用一次。暂不使用会跨层保留。");
            }
            case VOTE -> {
                m.info("同意 "+s[6]+"/"+s[7]+"  ·  剩余 "+s[13]+" 秒",s[5]==1?
                    "前往海盗老巢，需要全员同意。若超时或拒绝，将留在花港。":
                    "全队返回花港。若超时或拒绝，将留在岛上。");
                m.add(5,s[8]==1?"已同意":"同意",s[8]==0);
                m.add(6,"拒绝");
            }
            default -> {}
        }
        m.add(0,id==GAZE&&s[31]==2?"暂不使用":id==VOTE?"收起":"离开");
        return m;
    }
}
