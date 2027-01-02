package io.embercrypt.client;
public class ChartCheck {
    public static void main(String[] args) throws Exception {
       var f = LanternPreview.scene(false);
       assert !LanternRoutes.visible();
       WaterHud.key(77,f);
       assert LanternRoutes.visible() && HarborUI.pauseAdvance();
       WaterHud.key(77,f);
       assert !LanternRoutes.visible() && !HarborUI.pauseAdvance();
       assert FireGateMenu.chart(null,480,270,f,240,18,true);
       assert LanternRoutes.visible() && HarborUI.pauseAdvance();
       assert FireGateMenu.chart(null,480,270,f,31,243,true);
       assert !LanternRoutes.visible() && !HarborUI.pauseAdvance();
       System.out.println("PASS chart pause by click and key");
    }
}
