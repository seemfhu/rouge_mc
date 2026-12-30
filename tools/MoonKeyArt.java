import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Sixteen-pixel diagonal gold key, with a faceted tide crystal in its bow. */
class MoonKeyArt {
    public static void main(String[] args)throws Exception {
        var pixels=new String[]{
            "..........kkkk..",
            ".........kyyygk.",
            "........kywwyygk",
            ".......kywaccygk",
            ".......kyafbcwyk",
            ".......kgcbfawyK",
            ".......kgwcaaygk",
            "......kyggwyygk.",
            ".....kywgkgggk..",
            "....kywgk.kkk...",
            "...kywgk........",
            "..kywgkgk.......",
            ".kywgkygk.......",
            "kywgKgkk........",
            "kggkkygk........",
            ".kk..kk........."};
        int[] palette={0,0xff11243f,0xff694235,0xffb76c34,0xffffbb49,0xffffed98,
                       0xff238eae,0xff4eedeb,0xff345aa5,0xffdefff9};
        var image=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
        for(int i=0;i<256;i++)image.setRGB(i%16,i/16,palette[".kKgywacbf".indexOf(pixels[i/16].charAt(i%16))]);
        File out=new File(args[0]);out.getParentFile().mkdirs();
        ImageIO.write(image,"png",out);
        String[] chest={
            ".......w........",
            ".....kywykk.....",
            "...kyywaaffkk...",
            "..kycabbccfbyk..",
            ".kycaabccbfbyyk.",
            ".kywwyggggyyygk.",
            ".kgffkywwykbKgk.",
            ".kyyyyywwyyyygk.",
            ".kgkkyaffaykKgk.",
            ".kyfbycffcybkgk.",
            ".kycbbkyykbfkgk.",
            ".kybcbbkkbfKkgk.",
            ".kywwyyyyyygggk.",
            "..kgggkkkkgggk..",
            "...kk......kk...",
            "................"};
        for(int i=0;i<256;i++)image.setRGB(i%16,i/16,palette[".kKgywacbf".indexOf(chest[i/16].charAt(i%16))]);
        ImageIO.write(image,"png",new File(out.getParentFile(),"water_casket.png"));
    }
}
