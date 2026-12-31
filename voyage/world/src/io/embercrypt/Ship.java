package io.embercrypt;

/** Decorative sloop pointed towards -X, with a clear three-wide gangway to the dock. */
final class Ship {
    private static final String PLANK = "dark_oak_planks", TIMBER = "stripped_dark_oak_log",
        DECK = "spruce_planks", BRASS = "gold_block", COPPER = "waxed_cut_copper",
        LIGHT = "ochre_froglight", SAIL = "black_wool", SEAM = "gray_wool",
        CRIMSON = "red_wool", RUSSET = "red_terracotta", BONE = "smooth_sandstone",
        TRIM = "birch_planks";
    private Ship() {}

    static void build(Isle a) {
        // Rounded bow, flared gunwales and a squared transom.
        int[] widths = {0,1,1,2,2,3,3,4,4,4,4,4,4,4,4,4,4,4,4,3,3,3,2};
        for (int i=0; i<widths.length; i++) {
            int x = -20+i, w = widths[i];
            for (int y=-4; y<=0; y++) {
                int radius = Math.max(0, w-Math.max(0,-1-y));
                for (int dz=-radius; dz<=radius; dz++) {
                    int z = 43+dz;
                    boolean side = Math.abs(dz)==radius || x==2;
                    String material = y<0 ? (y==-1 && side && i%4==0 ? COPPER : PLANK)
                        : !side ? DECK : i%5==0 ? COPPER : TIMBER;
                    a.put(x,y,z,material);
                }
            }
            for (int direction : new int[]{-1,1}) {
                int z = 43+direction*w;
                if (x>=1 && z<=43) continue;
                a.put(x,1,z, i%4==0 ? TIMBER : PLANK);
                if (i%4==0) a.put(x,2,z, COPPER);
                if (x<-16) a.put(x,2,z, i%2==0 ? BRASS : TRIM);
            }
        }
        for (int x=-23;x<=-17;x++) {
            a.put(x,x<-20?3:2,43, x==-23 ? BRASS : TIMBER);
        }
        for (int x : new int[]{-13,-9,-5}) {
            a.put(x,1,47,RUSSET);
            a.put(x,0,47,COPPER);
        }
        a.put(-14,1,42,TRIM);
        a.put(-14,2,42,DECK);
        a.put(-13,1,42,TIMBER);
        a.put(-4,1,41,DECK);
        // Lanterns and a raised chart cabin on the side opposite the gangway.
        for (int x=-3;x<=1;x++) {
            for (int z=44;z<=46;z++) {
                a.put(x,1,z,PLANK);
                a.put(x,2,z,(z==46 || x==1) && (x+z)%2!=0 ? LIGHT : TIMBER);
                a.put(x,3,z, COPPER);
            }
        }
        for (int x=-4;x<=2;x++) {
            for(int z=44;z<=47;z++) {
                a.put(x,4,z, x==-4 || x==2 || z==47 ? PLANK : DECK);
            }
        }
        for (int x : new int[]{-4,2}) {
            a.put(x,5,47,LIGHT);
            a.put(x,6,47,PLANK);
        }
        for (int z : new int[]{40,46}) {
            a.put(-15,2,z,TIMBER);
            a.put(-15,3,z,LIGHT);
            a.put(-15,4,z,PLANK);
        }

        // A low triangular flying jib and a line of stays.
        for(int i=0;i<10;i++) {
            int x = -22+i;
            int y = 4 + (i*10)/9;
            a.put(x,y,42,TIMBER);
            for (int j=4+i/4; j<y; j++)
                a.put(x,j,42, j==y-1 || j==4+i/4 ? RUSSET : CRIMSON);
        }
        a.put(-22,3,42,TIMBER);
        for(int x=-12;x<=-10;x++) a.put(x,14,42,TIMBER);

        // Main mast, angled yard and reefed edges. Two stair-stepped halves
        // keep the crest legible from the fixed orthographic camera.
        for(int y=1;y<=16;y++) a.put(-9,y,42,y==15?COPPER:TIMBER);
        String[] cloth = {
            ".................",
            ".....#######.....",
            "...###########...",
            ".###############.",
            ".##...#####...##.",
            ".##...#####...##.",
            "...####...####...",
            ".....#######.....",
            ".....##...##.....",
            "................."
        };
        for (int u=-10;u<=10;u++) {
            int dx=Math.floorDiv(u+1,2), dz=Math.floorDiv(-u+1,2);
            a.put(-9+dx,13,42+dz, Math.abs(u)==10 ? BRASS : TIMBER);
            for (int j=0;j<cloth.length && Math.abs(u)<=8;j++) {
                int swell = Math.abs(u)<=7 && j<=9 ? 1 : 0;
                int x=-9+dx+swell, z=42+dz+swell;
                int y=12-j;
                if (j==9 && (u==5 || u==-5)) continue;
                String material = cloth[j].charAt(8+u)=='#' ? BONE :
                    j==0 ? RUSSET : Math.abs(u)==8 ? SEAM : SAIL;
                a.put(x,y,z,material);
                if (swell==1 && (Math.abs(u)==7 || j==0 || j==9)) a.put(x-1,y,z-1,SAIL);
            }
        }
        // Swallowtail pennant.
        for(int i=1;i<=8;i++) {
            int z=42-(i>=4?1:0);
            a.put(-9+i,16,z,CRIMSON);
            if (i<6) a.put(-9+i,15,z,i==1?BRASS:CRIMSON);
            if (i>=4) a.put(-9+i,14,z,RUSSET);
        }
        a.put(-9,16,42,BRASS);
        // Keep two full blocks of head clearance up to the first dock column.
        for(int x=1;x<=6;x++) for(int z=41;z<=43;z++) {
            a.put(x,0,z,z==42 ? DECK : TRIM);
            a.put(x,1,z,"air");
            a.put(x,2,z,"air");
        }
    }
}
