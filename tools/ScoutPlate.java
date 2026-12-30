package io.embercrypt.client;

import io.embercrypt.*;
import java.io.File;
import javax.imageio.ImageIO;

/** Offline briefing preview. Supply an output PNG and optionally a one-based floor and run origin. */
public final class ScoutPlate extends BookPlate {
    private ScoutPlate()throws Exception{}
    public int m_280182_(){return W;}
    public int m_280206_(){return H;}
    public static void main(String[] args)throws Exception{
        int tier=args.length>1?Integer.parseInt(args[1])-1:0;
        int origin=args.length>2?Integer.parseInt(args[2]):0;
        var f=new VaultNet.Frame(3*tier,0,0,0,0,0,0,0,0,0,0,0,origin,0,0);
        var draw=new ScoutPlate();
        VaultView.u=VaultView.v=-1;
        FieldGuide.open(f);
        FieldGuide.render(draw,W,H,f);
        draw.g.dispose();
        ImageIO.write(draw.surface,"png",new File(args[0]));
    }
}
