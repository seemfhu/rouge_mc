package io.embercrypt;

/** Shared client/server definitions. Numbers are base values, before spell power and cooldown modifiers. */
public final class FireText {
    private FireText(){}
    public static int seconds(int id) {
        return switch(id){case 14->3;case 15->4;case 16->2;case 17,19->5;case 18->1;default->0;};
    }

    public static String basic(int form){
        return switch(form){
            case 1 -> "18格追踪连射，每0.15秒4火伤，耗3法力/弹";
            case 2 -> "20格，吟唱1.5秒，半径4格45火伤，耗25法力";
            case 3 -> "9格60°扇形，每0.25秒5火伤，耗18法力/秒";
            case 4 -> "18格内降雨，半径5格，每秒10箭，每箭5火伤，耗24法力/秒";
            default -> "16格，每0.65秒6火伤，免费。主击叠1层灼烧";
        };
    }
    public static String desc(int form,int id,int rank){
        int n=Math.max(1,Math.min(rank,3));
        if(id==21)return switch(form){
            case 1->"背后环绕两枚火种，每4发协同射出两枚4伤追踪弹";
            case 2->"爆心另炸出6枚熔核，落地各造成半径2格12火伤";
            case 3->"吐息角度+30°，每4次喷吐追加一道15火伤冲击波";
            case 4->"每20支主箭坠下一颗陨星，半径4格30火伤";
            default->"进阶后可觉醒";
        };
        if(id==20)return "暴击率+20%，移速+25%，攻速+60%。"+(form==2?"不加快蓄力":"持续耗蓝+60%")+"，取消追踪，偏移±12°";
        if(id>=14&&id<=19)return "主击命中，冷却"+seconds(id)+"秒。"+switch(id){
            case 14->"连锁至多4敌，各受"+(3+3*n)+"雷伤";
            case 15->"4格内"+(4+4*n)+"火伤，护甲−20%持续5秒";
            case 16->"消耗目标灼烧，3格内"+(4+4*n)+"火伤，每层再加3";
            case 17->"3格焚地持续4秒，每半秒"+(2+n)+"火伤，同区取最高";
            case 18->"3格内加"+(2*n)+"层灼烧。每层每秒1火伤，持续4秒，至多10层";
            default->"4格内目标承受你的火伤+"+(5+10*n)+"%，持续4秒";
        };
        return switch(form){
            case 1 -> switch(id){
                case 9 -> "每发多射1枚"+n+"火伤副弹";
                case 10 -> "持续连射2秒内逐渐加速至+"+(15*n)+"%";
                case 11 -> "目标死亡后转追"+(4+2*n)+"格内的敌人。怒火下改为偏移缩至±"+(12-3*n)+"°";
                case 12 -> "主弹命中分裂两枚火种，对附近其他敌人各造成"+(n+1)+"火伤";
                case 13 -> "主弹暴击回复"+(2*n)+"法力，冷却0.5秒";
                default -> "";
            };
            case 2 -> switch(id){
                case 9 -> "爆炸半径扩大至"+(4+n)+"格";
                case 10 -> "0.5秒后原地再炸，造成首爆"+(20*n)+"%基础伤害";
                case 11 -> "中心2格内首爆伤害+"+(25*n)+"%";
                case 12 -> "爆心留下3格焚地3秒，每半秒"+(2+n)+"火伤";
                case 13 -> "吟唱时间+"+(15*n)+"%，首爆伤害+"+(35*n)+"%";
                default -> "";
            };
            case 3 -> switch(id){
                case 9 -> "扇形角度+"+(20*n)+"°";
                case 10 -> "吐息距离+"+(2*n)+"格";
                case 11 -> "连喷同一目标，每次增伤"+(5*n)+"%，叠5次，1秒后消散";
                case 12 -> "命中使护甲降低"+(10*n)+"%，持续3秒，同类取最高";
                case 13 -> "每秒沿吐息留下火径2秒，每半秒"+(2+n)+"火伤";
                default -> "";
            };
            case 4 -> switch(id){
                case 9 -> "主箭每秒多落"+(3*n)+"支，每秒耗蓝不变";
                case 10 -> "箭雨随敌人移动，锁定箭占比提升至"+(60+n*10)+"%";
                case 11 -> "主箭落地时半径2格内另造成"+n+"火伤";
                case 12 -> "每10支主箭留下3格焚地3秒，每半秒"+(2+n)+"火伤";
                case 13 -> "每4支主箭追加"+n+"支5火伤副箭，优先次要敌群";
                default -> "";
            };
            default -> "";
        };
    }
}
