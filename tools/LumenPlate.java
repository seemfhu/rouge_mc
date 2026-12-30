package io.embercrypt;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.*;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.IIOImage;
import static io.embercrypt.Arena.*;
import static java.lang.Math.*;

/**
 * Offline relief study, rendered from the real rooms and the first frame of the generated materials.
 * Vanilla textures, shadows, halos and backdrop are schematic. Does not require a game installation.
 * Run from project root after the build, alongside RoutePlate.java on the classpath.
 */
public final class LumenPlate {
    static final int W=924, H=770;
    static final double pitch=toRadians(38), slope=sin(pitch), rise=sqrt(2)*cos(pitch);
    static final int[] tones={0xff8da8,0x62cbff,0xff6f36,0xd9b7ff,0xb785ff,0x52e2ca,0xffbf52,0x7999ff};
    final int tier,hue;
    final BufferedImage atlas;
    final Graphics2D g;
    final Map<Integer,String> filled=new HashMap<>();
    final ArrayList<Cell> cells=new ArrayList<>();
    final ArrayList<Cell> lights=new ArrayList<>();
    final Map<String,int[]> cache=new HashMap<>();
    final BufferedImage tile=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
    final int[] pixels=((DataBufferInt)tile.getRaster().getDataBuffer()).getData();
    double ox,oy,scale;
    LumenPlate(int t,BufferedImage page) throws Exception {
        tier=t;hue=tones[t];
        File src=new File("build/art/assets/embercrypt/textures/block/vault_"+t+".png");
        atlas=ImageIO.read(src);
        g=page.createGraphics();
        g.translate((tier%2)*W,(tier/2)*H);
        g.setClip(0,0,W,H);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int room=t*3+2;
        double x0=1e3,x1=-1e3,y0=1e3,y1=-1e3;
        for(Column col:room(room))for(Cell c:col.blocks()){
            int x=c.x(),z=c.z()-center(room),h=c.y()-Y;
            String s=c.block();
            Cell m=new Cell(x,h,z,s);cells.add(m);
            if(light(s)>0)lights.add(m);
            if(!translucent(s))filled.put(key(x,h,z),s);
            x0=min(x0,x-z-1);x1=max(x1,x-z+1);
            y0=min(y0,slope*(x+z-1)-rise*h);y1=max(y1,slope*(x+z+1)-rise*(h-1));
        }
        cells.sort(Comparator.comparingInt(c->c.x()+c.z()+c.y()));
        scale=min((W-80)/(x1-x0),(H-100)/(y1-y0));
        ox=W*.5-scale*(x0+x1)*.5;oy=H*.5-16-scale*(y0+y1)*.5;
    }
    int x(double x,double z){return (int)round(ox+scale*(x-z));}
    int y(double x,double z,double h){return (int)round(oy+scale*((x+z)*slope-h*rise));}
    static int key(int x,int y,int z){return (x+64)<<16|(y+64)<<8|(z+64);}
    boolean has(int x,int y,int z){return filled.containsKey(key(x,y,z));}
    static int tint(int c,int f,double a){
        return rgb((c>>16&255)*(1-a)+(f>>16&255)*a,(c>>8&255)*(1-a)+(f>>8&255)*a,(c&255)*(1-a)+(f&255)*a);
    }
    static int rgb(double r,double g,double b){
        return RoutePlate.clamp((int)r)<<16|RoutePlate.clamp((int)g)<<8|RoutePlate.clamp((int)b);
    }
    static boolean small(String s){return s.equals("lantern")||s.equals("soul_lantern")||s.equals("pendant");}
    static boolean translucent(String s){return small(s)||s.contains("glass")||s.endsWith("wall")||s.equals("chain")||s.endsWith("azalea")||s.endsWith("_slab");}
    static double light(String s){
        if(s.startsWith("embercrypt:lamp"))return 1;
        if(s.startsWith("embercrypt:gem"))return .74;
        if(s.startsWith("embercrypt:seal"))return .085;
        if(small(s))return .56;
        if(s.endsWith("lantern")||s.endsWith("froglight")||s.equals("shroomlight"))return .86;
        return 0;
    }
    int glowColor(String s){
        if(s.startsWith("embercrypt:"))return hue;
        if(s.equals("pendant")||s.equals("lantern"))return 0xffb65e;
        if(s.endsWith("_slab")){
            String base=s.substring(0,s.length()-5);
            if(base.equals("purpur"))base="purpur_block";
            if(base.endsWith("_brick")||base.endsWith("_tile"))base+="s";
            return RoutePlate.material(base);
        }
        return RoutePlate.material(s);
    }
    // Java2D maps local U to +X and local V to +Z on top faces, matching the Forge model.
    int[] tile(String s,boolean top){
        return cache.computeIfAbsent(s+(top?"+":"-"),k->{
            if(s.startsWith("embercrypt:")){
                int col=5,row=0;
                if(s.contains(":seal_")&&top){
                    int n=Integer.parseInt(s.substring(s.indexOf('#')+1));
                    col=n<25?n%5:(n-25)%3;row=n<25?n/5:5+(n-25)/3;
                }else if(s.contains(":band_"))row=top?1:2;
                else if(s.contains(":gem_"))row=3;
                else if(s.contains(":lamp_"))row=top?4:5;
                else if(s.contains(":pave_")&&top)row=6;
                return atlas.getRGB(col*16,row*16,16,16,null,0,16);
            }
            boolean bricks=s.endsWith("bricks"), leaves=s.endsWith("_leaves"),glass=s.contains("glass");
            int[] texels=new int[256];
            Random r=new Random(k.hashCode());
            int ink=glowColor(s);
            if(s.equals("chain"))ink=0x776579;
            for(int n=0;n<256;n++){
                int i=n%16,j=n/16,d=min(min(i,15-i),min(j,15-j));
                double fac=1+(r.nextDouble()-.5)*(leaves?.5:.14);
                if(i==0||j==0)fac*=1.10;
                if(i==15||j==15)fac*=.82;
                if(bricks&&(j%8==7||i==(j<8?7:15)))fac*=.70;
                if(s.endsWith("_log")&&i%4==2)fac*=.70;
                if(s.endsWith("_block")&&d==2)fac*=.79;
                if(s.contains("pillar")&&!top&&i%4==0)fac*=.72;
                if(s.equals("chest")){
                    ink=(d<1||j==5&&!top)?0x582d22:(!top&&abs(i-8)<=1&&abs(j-6)<=2)?0xffea90:0xd27e34;
                }
                int c=RoutePlate.light(ink,fac);
                if(leaves&&r.nextInt(7)==0)c=tint(c,0xffdfc8,.4);
                if(glass&&(d==0||i+j==10||i+j==12))c=tint(c,0xffffff,.45);
                if(small(s)&&(i<3||i>12||j<=2||j>=13))c=0x593f48;
                texels[n]=c|((glass&&d>0?136:255)<<24);
            }
            return texels;
        });
    }
    // Occlusion by the rim, eaves and nearby walls, sampled at face corners.
    double ambient(Cell m,int face,int u,int v){
        int x=m.x(),z=m.z(),h=m.y();
        boolean a,b,c;
        if(face==0){
            a=has(x+u,h+1,z);b=has(x,h+1,z+v);c=has(x+u,h+1,z+v);
        }else if(face==1){
            a=has(x+u,h,z+1);b=has(x,h+v,z+1);c=has(x+u,h+v,z+1);
        }else{
            a=has(x+1,h,z+u);b=has(x+1,h+v,z);c=has(x+1,h+v,z+u);
        }
        return (a?.72:1)*(b?.72:1)*(c?.88:1);
    }
    double shade(Cell m){
        double skylight=1;
        for(int i=1;i<=7;i++){
            int u=m.x()-i/2,v=m.z()+i/3,h=m.y()+i;
            if(has(u,h,v)){skylight=.71;break;}
        }
        return skylight;
    }
    void face(Cell m,int side,double x,double h,double r,double height,double sky){
        String s=m.block();
        double k=scale*(r*2+.018)/16,f=k*slope,dy=scale*rise*(height+.016)/16;
        var map=switch(side){
            case 0->new AffineTransform(k,f,-k,f,x,yRaw(m)-16*f+h);
            case 1->new AffineTransform(k,f,0,dy,x-16*k,yRaw(m)+h);
            default->new AffineTransform(k,-f,0,dy,x,yRaw(m)+h+16*f);
        };
        int[] tex=tile(s,side==0);
        double a=ambient(m,side,-1,-1),b=ambient(m,side,1,-1),c=ambient(m,side,-1,1),d=ambient(m,side,1,1);
        double red=0,green=0,blue=0;
        for(var l:lights){
            double dx=l.x()-m.x(),dz=l.z()-m.z(),dh=l.y()-m.y();
            double dist=dx*dx+dz*dz+dh*dh;
            if(dist>32||dist==0)continue;
            int col=glowColor(l.block());
            double amount=light(l.block())*.0026/(.8+dist);
            red+=amount*(col>>16&255);green+=amount*(col>>8&255);blue+=amount*(col&255);
        }
        double brightness=(side==0?.88*sky:side==1?.48:.69)*(.97+.06*floorMod(m.hashCode(),37)/37.);
        double fallback=s.startsWith("embercrypt:seal")?.95:light(s)>0?1.10:0;
        double fog=min(.84,max(0,-m.y()*.096))*(1-light(s)*.59);
        for(int n=0;n<256;n++){
            double u=(n%16+.5)/16,v=(n/16+.5)/16;
            if(side!=0)v=1-v;
            if(side==2)u=1-u;
            double oc=(1-v)*(a*(1-u)+b*u)+v*(c*(1-u)+d*u);
            double value=max(fallback,brightness*oc);
            int col=tex[n];
            int rgb=rgb((col>>16&255)*(value+.70*red),(col>>8&255)*(value+.73*green),(col&255)*(value*1.045+.8*blue)+4);
            pixels[n]=(col&0xff000000)|tint(rgb,0x101324,fog);
        }
        g.drawImage(tile,map,null);
    }
    double yRaw(Cell m){return oy+scale*((m.x()+m.z())*slope-rise*m.y());}
    void block(Cell c){
        String s=c.block();
        int a=c.x(),b=c.z(),t=c.y();
        double x=ox+scale*(a-b),r=.5,height=1,dy=0;
        if(s.endsWith("_slab")){height=.5;dy=.5;}
        if(s.equals("chain"))r=.082;
        if(s.endsWith("wall"))r=.337;
        if(small(s)){
            r=.225;height=.59;if(!s.equals("pendant"))dy=.41;
        }
        if(s.equals("chest")){r=.455;height=.875;dy=.125;}
        if(s.endsWith("azalea")){r=.43;height=.70;dy=.1;}
        dy*=rise*scale;
        if(r<.5||!has(a,t,b+1))face(c,1,x,dy,r,height,1);
        if(r<.5||!has(a+1,t,b))face(c,2,x,dy,r,height,1);
        if(r<.5||!has(a,t+1,b))face(c,0,x,dy,r,height,shade(c));
    }
    void halo(int x,int y,int radius,int color,int alpha){
        g.setPaint(new RadialGradientPaint(x,y,radius,new float[]{0,.31f,1},
            new Color[]{new Color(color|(alpha<<24),true),new Color(color|((alpha/3)<<24),true),new Color(color,true)}));
        g.fillRect(x-radius,y-radius,radius*2,radius*2);
    }
    void draw(){
        g.setColor(new Color(0x0b0e1b));g.fillRect(0,0,W,H);
        halo(W/2,H/2,620,hue,70);
        Random rng=new Random(7049+tier);
        for(int j=0;j<204;j++){
            int size=rng.nextInt(13)==0?3:1;
            g.setColor(new Color(hue|((30+rng.nextInt(90))<<24),true));
            g.fillRect(rng.nextInt(W),rng.nextInt(H),size,size);
        }
        for(Cell m:cells)block(m);
        for(Cell m:lights){
            int a=m.x(),z=m.z(),h=m.y();
            if(has(a,h+1,z)&&has(a+1,h,z)&&has(a,h,z+1))continue;
            double strength=light(m.block())*(h<0?.65:1.0);
            halo(x(a,z),y(a,z,h-.25),(int)(scale*(1.2+1.13*strength)),glowColor(m.block()),(int)(104*strength));
        }
        // Show unprojected pixels alongside the isometric study so the complete seal can be inspected.
        g.drawImage(atlas,34,H-112,114,H-32,0,0,80,80,null);
        g.setColor(new Color(hue));g.setFont(new Font("DejaVu Sans Mono",Font.BOLD,18));
        g.drawString("0"+(tier+1),135,H-84);g.drawLine(169,H-91,246,H-91);
        g.setColor(new Color(0xffefdc));
        g.setFont(new Font("Noto Serif CJK SC",Font.BOLD,29));g.drawString(theme(tier),134,H-42);
        g.setColor(new Color(0x2c3146));g.drawLine(W-1,0,W-1,H);g.drawLine(0,H-1,W,H-1);
        g.dispose();
    }
    /** Read the service symbols out of the same atlas tiles as the in-game UVs. */
    static void legend(String name)throws Exception{
        var page=new BufferedImage(1248,392,BufferedImage.TYPE_INT_RGB);
        var g=page.createGraphics();
        g.setColor(new Color(0xb0e1b));g.fillRect(0,0,1248,392);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        for(int i=0;i<8;i++){
            var role=new Branch[]{Branch.CAMP,Branch.ARCHIVE,Branch.FORGE,Branch.BARGAIN,
                Branch.HUNT,Branch.WELL,Branch.SHOP,Branch.STORM}[i];
            BufferedImage sheet=ImageIO.read(new File("build/art/assets/embercrypt/textures/block/vault_"+i+".png"));
            int x=312*(i%4),y=196*(i/4);
            var before=g.getTransform();
            g.translate(x+91,y+98);g.rotate(Math.PI/4);
            g.drawImage(sheet,-48,-48,48,48,0,80,48,128,null);
            g.setTransform(before);
            g.setColor(new Color(role.color));g.setFont(new Font("Noto Sans CJK SC",Font.BOLD,23));
            g.drawString(role.title,x+179,y+97);
            g.setColor(new Color(0xf3ded2));g.setFont(new Font("Noto Sans CJK SC",Font.PLAIN,16));
            g.drawString(new String[]{"生命与药水","技能强化","基础伤害","生命换契印","精英挑战","恢复与法术","选购补给","雷印强化"}[i],x+179,y+128);
        }
        g.dispose();ImageIO.write(page,"png",new File(name));
    }
    public static void main(String[]args)throws Exception{
        ImageIO.setUseCache(false);
        if(args.length>1)legend(args[1]);
        BufferedImage page=new BufferedImage(W*2,H*4,BufferedImage.TYPE_INT_RGB);
        for(int t=0;t<TIERS;t++)new LumenPlate(t,page).draw();
        File dst=new File(args[0]);
        if(args[0].endsWith(".jpg")){
            var encoder=ImageIO.getImageWritersByFormatName("jpeg").next();
            var options=encoder.getDefaultWriteParam();
            options.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            options.setCompressionQuality(.85f);
            try(var file=new java.io.FileOutputStream(dst);var stream=ImageIO.createImageOutputStream(file)){
                encoder.setOutput(stream);
                encoder.write(null,new IIOImage(page,null,null),options);
            }finally{encoder.dispose();}
        }else ImageIO.write(page,"png",dst);
    }
}
