"""Forge 1.20.1 client API used by the loadout, build and victory screens."""
extend('Screen','''
public Screen(){} protected Screen(Component title){}
public boolean m_7043_(){return true;}
public void m_7379_(){}
public boolean m_7933_(int key,int scan,int modifiers){return false;}
public boolean m_6375_(double x,double y,int button){return false;}
public boolean m_6050_(double x,double y,double distance){return false;}
public void m_88315_(GuiGraphics graphics,int x,int y,float tick){}
''')
mc('client.gui.screens.inventory.InventoryScreen','''
public static java.util.function.Consumer<int[]> draw;
public static void m_274545_(GuiGraphics graphics,int x,int y,int size,float dx,float dy,LivingEntity actor){if(draw!=null)draw.accept(new int[]{x,y,size});}
''','class',' extends Screen')
mc('client.KeyMapping','public boolean m_90832_(int key,int scan){return key==69;}')
mc('client.Options','public final KeyMapping f_92092_=new KeyMapping();')
extend('Minecraft','''
public final Options f_91066_=new Options();
public void m_91152_(Screen s){f_91080_=s;}
''')

