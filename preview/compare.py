"""Render paired views, with all scene data read from the two published archives."""
from pathlib import Path
import sys
from PIL import Image,ImageFont,ImageDraw
from scene import render

shots=[
    ('Garden',1,'樱津花港','树冠的受光面、檐下阴影和灯下铺地',(-9,2,8),34),
    ('Causeway',2,'白鹭长堤','堤岸的石阶和水道两旁的灯影',(-20,2,5),34),
    ('Fleet',3,'铜灯船队','甲板的明暗分区和航道的碎光',(23,2,-6),38),
    ('Market',4,'铜灯集市','棚布、檐口和灯下的石板',(4,2,-22),34),
    ('Mooncourt',4,'湖心王庭','岸墙与水下灯影的边界',(6,2,9),32),
    ('Storm',5,'风暴之眼','浪涌下的灯影与风暴中的战场',(13,2,19),34)]
def font(size,bold=False):
    weight='Bold' if bold else 'Regular'
    return ImageFont.truetype('/usr/share/fonts/opentype/noto/NotoSansCJK-'+weight+'.ttc',size,index=2)
def compare(before,after,out):
    w,h,g=1152,648,6
    Path(out).mkdir(parents=True,exist_ok=True)
    for key,tier,title,topic,center,span in shots:
        sheet=Image.new('RGB',(w*2+g,h+154),'#0b1723')
        d=ImageDraw.Draw(sheet)
        for i,root in enumerate([before,after]):
            pic=render(root,tier,center,span,width=w,height=h,quality=1,strength=.86)
            x=(w+g)*i
            sheet.paste(pic,(x,88))
            color='#97acc5' if not i else '#74ebdf'
            d.rectangle((x+26,28,x+31,61),fill=color)
            d.text((x+50,43),'render.1    /    更新前' if not i else 'render.2    /    更新后',
                fill=color,font=font(31,True),anchor='lm')
            d.text((x+w-28,43),f'{tier:02}     {title}',font=font(30),anchor='rm',fill='#edf5fc')
        d.text((28,h+120),topic,font=font(25),fill='#dbe8fa',anchor='lm')
        d.text((w*2-26,h+120),'同机位离线渲染    /    均衡光照  ·  柔和水面    /    基础方块材质为示意',
               font=font(23),fill='#a4b8cf',anchor='rm')
        sheet.save(Path(out)/(key+'.jpg'),quality=94,subsampling=0)
        print(key,flush=True)
if __name__=='__main__':compare(*sys.argv[1:])
