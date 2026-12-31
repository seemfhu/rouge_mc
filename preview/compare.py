"""Render paired views, with all scene data read from the two published archives."""
from pathlib import Path
import sys
from PIL import Image,ImageFont,ImageDraw
from scene import render

shots=[
    ('Mooncourt',4,'湖心王庭','灯柱与岸墙的水面倒影',(6,2,9),29),
    ('Market',4,'铜灯集市','船帆、檐口与湿石板',(4,2,-22),36),
    ('Garden',1,'樱津花港','树下的柔影与接触阴影',(-9,2,8),34),
    ('Fleet',3,'铜灯船队','木甲板与深水反射',(23,2,-6),40),
    ('Storm',5,'风暴之眼','浪涌下的灯影与材质分区',(13,2,19),32)]
def font(size,bold=False):
    weight='Bold' if bold else 'Regular'
    return ImageFont.truetype('/usr/share/fonts/opentype/noto/NotoSansCJK-'+weight+'.ttc',size,index=2)
def compare(before,after,out):
    w,h,g=1200,800,6
    Path(out).mkdir(parents=True,exist_ok=True)
    for key,tier,title,topic,center,span in shots:
        sheet=Image.new('RGB',(w*2+g,h+154),'#0b1723')
        d=ImageDraw.Draw(sheet)
        for i,root in enumerate([before,after]):
            pic=render(root,tier,center,span,width=1800,height=1200)
            x=(w+g)*i
            sheet.paste(pic.resize((w,h),Image.Resampling.LANCZOS),(x,88))
            color='#97acc5' if not i else '#74ebdf'
            d.rectangle((x+26,28,x+31,61),fill=color)
            d.text((x+50,43),'3.1.0    /    原版光影' if not i else '3.1.0-render.1    /    沉月光影 II',
                fill=color,font=font(31,True),anchor='lm')
            d.text((x+w-28,43),f'{tier:02}     {title}',font=font(30),anchor='rm',fill='#edf5fc')
        d.text((28,h+120),topic,font=font(25),fill='#dbe8fa',anchor='lm')
        d.text((w*2-26,h+120),'同机位离线渲染    /    模组地图与着色器    /    方块基础材质为示意',
               font=font(23),fill='#a4b8cf',anchor='rm')
        sheet.save(Path(out)/(key+'.jpg'),quality=94,subsampling=0)
        print(key,flush=True)
if __name__=='__main__':compare(*sys.argv[1:])
