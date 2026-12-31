package io.embercrypt.client;

/** Static values for one shared shader permutation. No GL state or level
 * references are retained. Each draw uses its own atlas's zero-based tier. */
final class Dusk {
    final float a,b,c,d;
    final int fog;
    private Dusk(float a,float b,float c,float d){
        this.a=a; this.b=b; this.c=c; this.d=d;
        // VaultAir mixes this at 40% with the dimension's native fog.
        int r=Math.round(29*a+228*b+25*c+91*d);
        int g=Math.round(62*a+152*b+29*c+77*d);
        int blue=Math.round(115*a+120*b+70*c+119*d);
        fog=(r<<16) | (g<<8) | blue;
    }
    private static final Dusk MOON = new Dusk(1,0,0,0);
    private static final Dusk SUNSET = new Dusk(0,1,0,0);
    private static final Dusk STORM = new Dusk(0,0,1,0);
    private static final Dusk DUSK = new Dusk(0,0,0,1);
    private static final Dusk LEVEE = new Dusk(0,.52f,0,.48f);
    private static final Dusk MARKET = new Dusk(.4f,0,0,.6f);

    static Dusk resolve(int tier,int override){
        return switch(override){
            case 1 -> MOON;
            case 2 -> SUNSET;
            case 3 -> STORM;
            case 4 -> DUSK;
            default -> switch(tier){
                case 0 -> SUNSET;
                case 1 -> LEVEE;
                case 2 -> DUSK;
                case 3 -> MARKET;
                default -> STORM;
            };
        };
    }
}
