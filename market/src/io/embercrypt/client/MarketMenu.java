package io.embercrypt.client;

import io.embercrypt.FireCard;

/** Server-selected service. Negative actions change the local preview only.
 * Each actual purchase uses either the existing FireView token or the PortWire sequence. */
final class MarketMenu {
    private MarketMenu(){}
    static final int DESK=-40, PAGE=100;
    static boolean site(int id){return id>=40&&id<=51;}
    static boolean desk(int id){return id>=40&&id<=44;}
    static boolean direct(int id,int[] s){return desk(id)&&(id!=40||s[38]==0);}

    static String name(int id){
        return switch(id){
            case 40 -> "沉月集市";
            case 41 -> "铭刻台";
            case 42 -> "重铸师";
            case 43 -> "共鸣商";
            case 44 -> "女神像";
            case 45 -> "游商 · 刷新券";
            case 46 -> "游商 · 定向";
            case 47,48 -> "游商 · 护盾";
            case 49 -> "临水试法";
            case 50 -> "灯塔引航";
            case 51 -> "海盗副手";
            default -> "";
        };
    }
    static String name(int id,int[] s){
        if(id==40&&s[38]==52)return "巡堤工";
        if(id==40&&s[38]==53)return "船医";
        if(id==49&&s[40]>0)return "停止试法";
        if(id==46&&s[37]==0)return name(45);
        return name(id);
    }
    static int tone(int id){
        return switch(id){
            case 41 -> CardStyle.MARK;
            case 42 -> FireHud.HEAT;
            case 43 -> CardStyle.ECHO;
            case 44 -> CardStyle.GIFT;
            case 45,46,47,48 -> VaultHud.MINT;
            case 49,50 -> FireHud.SKY;
            default -> VaultHud.GOLD;
        };
    }
    static int symbol(int id){
        return switch(id){
            case 41 -> 39;
            case 42 -> 44;
            case 43 -> 3;
            case 44 -> 38;
            case 47,48 -> 34;
            case 49 -> 23;
            case 50 -> 42;
            case 51 -> 36;
            default -> 4;
        };
    }
    static HarborMenu build(int[] s,int id,int coins,int form,int choice){
        var m=new HarborMenu(name(id,s),symbol(id));
        boolean used=s[36]!=0,closed=s[41]!=0;
        String unavailable=used?"已使用":s[41]==1?"战斗已结束":s[41]==3?"无新牌可刷":"已有同类效果";
        if(desk(id)){
            if(id==40&&s[38]==52){
                m.info("巡堤站 · 挡浪援助","北关首次横浪时增加一条安全带。");
                m.add(52,used||closed?unavailable:"请求援助",!used&&!closed);
            }else if(id==40&&s[38]==53){
                m.info("补给船 · 船医急救","从补给船进入旗舰战可获得急救支援。交易不会锁定支援。");
            }else m.info(name(id),"靠近摊位后打开交易。");
            m.add(DESK,id==44?"查看祈愿":"打开集市");
        }else if(id<=48){
            int cost=id==48?15:id==47?10:id==46&&s[37]!=0?8:5;
            boolean afford=coins>=cost;
            String text=cost==15?"第五层首战获得最大生命 20% 的护盾。":
                cost==10?"本层终点战获得最大生命 20% 的护盾。":
                cost==8?"选择一项已持有、未满级的属性。下一次基础选牌会出现它。":
                (id==46?"没有可锁定的属性，改售刷新券。":"")+"下一次刷新基础祝福时免收金币。";
            m.info("持有 "+coins+" 金  ·  "+(used||closed?unavailable:cost+" 金"),text);
            if(!used&&!closed){
                if(!afford)m.add(id,"还差 "+(cost-coins)+" 金",false);
                else if(cost==8)target(m,s[37],form,choice);
                else m.add(id,"购买 · "+cost+" 金");
            }
        }else if(id==49){
            int left=s[40];
            m.info(left>0?"试法剩余 "+left+" 秒":"试法 · 10 秒", "向水面幻影试射。不消耗金币，也不计入战报。");
            m.add(49,left>0?"结束试法":"开始试法");
        }else if(id==50){
            m.info(used?"白帆船已回应":"向白帆船发送信号","沿通往北关的岸边前进，在直角弯领取一张基础祝福刷新券。");
            if(!used)m.add(50,"点亮灯塔");
        }else if(id==51){
            m.info("海盗船 · 牵制","从海盗船进入旗舰战，副手会在开场牵制后排。");
        }
        m.add(0,"离开");
        return m;
    }

    /** Two names per page leave room for next and exit at GUI width 320. */
    private static void target(HarborMenu m,int mask,int form,int choice){
        int[] list=java.util.Arrays.stream(FireCard.BASE).filter(i->(mask&(1<<i))!=0).toArray();
        int pages=(list.length+1)/2;
        if(pages==0)return;
        int item=choice-60;
        if(FireCard.base(item)&&(mask&(1<<item))!=0){
            int index=0;
            while(index<list.length&&list[index]!=item)index++;
            m.info("锁定「"+FireCard.name(form,item)+"」","下次基础选牌时必定出现一次。锁定消耗 8 金，不直接升级。");
            m.add(choice,"确认 · 8 金");
            m.add(-PAGE-index/2,"重选");
            return;
        }
        int page=choice>=PAGE&&choice<PAGE+pages?choice-PAGE:0;
        m.lead+="  ·  "+(page+1)+"/"+pages;
        for(int i=2*page;i<Math.min(list.length,2*page+2);i++){
            int key=list[i];m.add(-60-key,FireCard.name(form,key));
        }
        if(pages>1)m.add(-PAGE-(page+1)%pages,page==pages-1?"首页":"下页");
    }
}
