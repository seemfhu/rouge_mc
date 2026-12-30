package io.embercrypt;

import static java.lang.Math.*;

/** Signed local coordinates. Keep the combat dais and the doors invariant;
 * build the outer terraces by combining lobes, spurs and carved bays. */
final class Contours {
    private Contours(){}
    static boolean contains(int tier,int stage,int x,int z){
        int a=abs(x),b=abs(z);
        if(b>9||a>13)return false;
        boolean wing=stage==1,boss=stage==2;
        // A mirrored landing for each three-wide branch bridge. Clip only
        // the bridge-facing half so the far balconies can span 27 blocks.
        if(!wing){
            int landing=boss?z:-z;
            if(landing>=2&&a>9)return false;
            if(abs(landing-4)<=1||abs(landing-4)==2&&a>=7)return true;
        }

        // Protect the north arch, its three-wide approach, the south threshold,
        // service counters, chest and the four cardinal guard spawn pads.
        if(z<=-7&&a<=4||a<=2&&(z<=6||stage!=0))return true;
        if(a<=5&&b<=3||a<=3&&b<=6||a<=4&&z>=4&&z<=5)return true;
        if(a<=7&&b<=2||a<=8&&z==0||a==6&&z==-6)return true;
        if(wing&&a<=6&&z>=-3&&z<=-1)return true;
        if(boss&&a<=5&&z>=-6&&z<=-3)return true;

        // Orient the longer arms away from the bridge. The service islands
        // have an unbroken north/south axis and can project on either side.
        int fore=boss?-z:z;
        return switch(tier){
            // A blossom with paired lobes tucked around a domed heart.
            case 0 -> disk(a-6,fore+5,12)||disk(a-9,fore-4,wing?17:14)
                ||disk(a,fore-5,wing?16:20)||disk(a,z,62);
            // The crystal narrows to a transverse spear, with two extra facets.
            case 1 -> 2*a+3*b<=26||a+2*abs(z+6)<=(wing?11:8)
                ||a+abs(z-6)<=6&&a+b<=12;
            // Hammer-head forge. Square teeth alternate with open furnace bays.
            case 2 -> a<=5&&z<=7||a<=12&&b<=1||a<=9&&b<=2||a<=8&&fore>=-5&&fore<=6
                ||a>=10&&a<=12&&fore>=0&&fore<=6||a<=3&&b<=9;
            // Canted crescent. The angular bite on the right breaks symmetry.
            case 3 -> 4*(x+2)*(x+2)+5*z*z<465&&!disk(x-8,z-4,25)
                ||a<=7&&z<=-5||x>=6&&x<=11&&z<=-4
                ||!boss&&x>=0&&x<=9&&z>=6&&z<=8;
            // A citadel with twin empty light wells between the nave and two bastions.
            case 4 -> a+2*b<=13||a<=11&&b<=2||a<=7&&fore<=-3&&b<=7
                ||a>=10&&a<=13&&fore>=0&&fore<=7
                ||a>=4&&a<=12&&fore>=6&&fore<=8
                ||a<=5&&b<=7;
            // Tide palace. A trident's deep slots open between the three piers.
            case 5 -> a<=4||a<=11&&fore<=2&&fore>=-3
                ||abs(a-10)<=2&&fore<=8&&fore>0||a<=7&&fore<=0&&b<=6||a<=7&&fore<=3&&fore>0;
            // Stepped ziggurat descending toward the broad sun terrace.
            case 6 -> a<=switch(fore){
                case -9,-8 -> 4;case -7,-6 -> 6;case -5,-4,-3 -> 7;
                case -2,-1,0 -> 9;case 1,2,3 -> 11;case 4,5,6 -> 13;
                default -> wing?6:4;
            };
            // Four axial rays cross a pair of long diagonal star blades.
            default -> a+3*b<=13||3*a+b<=12||abs(a-b)<=2&&a+b<=16
                ||wing&&(a<=6&&z>=-8&&z<=-3||a<=9&&b<=2)||abs(a-b-3)<=2&&a+b<=18&&fore>=0;
        };
    }
    private static boolean disk(int dx,int dz,int r2){return dx*dx+dz*dz<=r2;}
}
