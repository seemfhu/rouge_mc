"""Compile precise top-face UVs, model lighting and animation metadata for all eight vaults."""
from pathlib import Path
import shutil, subprocess, json

def write(path,obj):
    path.parent.mkdir(exist_ok=True,parents=True)
    path.write_text(json.dumps(obj,ensure_ascii=False,separators=(',',':'))+'\n',encoding='utf-8')

def uv(column,row):
    # 128px sheet with 16px cells. Forge UV units are 1/16 of the whole texture.
    return [2*column,2*row,2*column+2,2*row+2]

def model(tier,family,panel):
    top,side= {
        'seal':(uv(panel%5,panel//5) if panel<25 else uv((panel-25)%3,5+(panel-25)//3),uv(5,0)),
        'lamp':(uv(5,4),uv(5,5)),
        'gem':(uv(5,3),uv(5,3)),
        'pave':(uv(5,6),uv(5,0)),
        'band':(uv(5,1),uv(5,2))
    }[family]
    faces={}
    for face in ['north','south','east','west','up','down']:
        part={'uv':top if face=='up' else side,'texture':'#sheet','cullface':face}
        if family in ('gem','lamp') or (family=='seal' and face=='up'):
            part['forge_data']={'block_light':13 if family=='seal' else 15,'ambient_occlusion':False}
        faces[face]=part
    return {'textures':{'particle':'#sheet','sheet':'embercrypt:block/vault_'+str(tier)},
            'elements':[{'from':[0,0,0],'to':[16,16,16],'faces':faces}]}

def build():
    out=Path('build/art')
    if out.exists():shutil.rmtree(out)
    root=out/'assets/embercrypt'
    png=root/'textures/block'
    subprocess.run(['java','-Djava.awt.headless=true','tools/Marquetry.java',str(png)],check=True)
    subprocess.run(['java','-Djava.awt.headless=true','tools/MoonKeyArt.java',str(root/'textures/item/moon_key.png')],check=True)
    names={'zh_cn':{'item.embercrypt.water_casket':'水城宝匣','item.embercrypt.moon_key':'沉月钥匙','item.embercrypt.moon_key.tip':'在主世界右键准备出征 · 可重复使用'},
           'en_us':{'item.embercrypt.water_casket':'Moonlit City Casket','item.embercrypt.moon_key':'Sunken Moon Key','item.embercrypt.moon_key.tip':'Use in the Overworld to prepare for a dive · Reusable'}}
    for t,(cn,en) in enumerate(zip(('樱庭','霜晶','赤烬','月白','深渊','翡翠','流金','星蚀'),
           ('Sakura','Hoarfrost','Cinder','Moonstone','Abyssal','Tidal','Solar','Eclipse'))):
        write(png/f'vault_{t}.png.mcmeta',{'animation':{'frametime':7,'interpolate':False}})
        for family,zh,eng in [('seal','辉纹拼花','Mosaic'),('lamp','宫灯','Lantern'),('gem','辉晶','Prism'),('band','雕金饰带','Frieze'),('pave','嵌铜石砖','Paver')]:
            name=family+'_'+str(t)
            key='block.embercrypt.'+name
            names['zh_cn'][key]=cn+zh
            names['en_us'][key]=en+' '+eng
            variants={}
            for i in range(34 if family=='seal' else 1):
                filename=name+('_'+str(i) if family=='seal' else '')
                variants['panel='+str(i) if family=='seal' else '']={'model':'embercrypt:block/'+filename}
                write(root/'models/block'/(filename+'.json'),model(t,family,i))
            write(root/'blockstates'/(name+'.json'),{'variants':variants})
    for lang,table in names.items():write(root/'lang'/(lang+'.json'),table)

if __name__=='__main__':build()

def audit(z):
    """Follow the packaged blockstate → model → animated sheet links."""
    root='assets/embercrypt/'
    packaged=set(z.namelist())
    assert len(packaged)==len(z.namelist()),'duplicate file in archive'
    states={k for k in packaged if k.startswith(root+'blockstates/')}
    assert len(states)==40
    models=set()
    for locale in ('zh_cn','en_us'):
        table=json.loads(z.read(root+'lang/'+locale+'.json'))
        assert set(table)=={'block.embercrypt.'+Path(n).stem for n in states}|{'item.embercrypt.water_casket','item.embercrypt.moon_key','item.embercrypt.moon_key.tip'}
    assert z.read(root+'textures/item/water_casket.png')[16:24]==bytes([0,0,0,16,0,0,0,16])
    assert z.read(root+'textures/item/moon_key.png')[16:24]==bytes([0,0,0,16,0,0,0,16])
    for key in states:
        family,tier=Path(key).stem.split('_')
        sheet='vault_'+tier
        variants=json.loads(z.read(key))['variants']
        assert set(variants)==({'panel='+str(i) for i in range(34)} if family=='seal' else {''})
        positions=set()
        for prop,v in variants.items():
            name=v['model']
            assert name.startswith('embercrypt:block/')
            filename=root+'models/'+name.split(':')[1]+'.json'
            models.add(filename)
            data=json.loads(z.read(filename))
            assert data['textures']['sheet']=='embercrypt:block/'+sheet
            element,=data['elements']
            assert element['from']==[0]*3 and element['to']==[16]*3
            sides=element['faces']
            for side in ('east','west','north','south','up','down'):
                f=sides[side]
                assert f['texture']=='#sheet' and f['cullface']==side
                l,t,r,b=f['uv']
                assert 0<=l<r<=16 and 0<=t<b<=16 and r-l==b-t==2 and l%2==t%2==0
            if family=='seal':
                positions.add(tuple(sides['up']['uv']))
                assert sides['up']['forge_data']['block_light']==13
            if family in ('lamp','gem'):
                assert all(s['forge_data']['block_light']==15 for s in sides.values())
        if family=='seal':assert len(positions)==34
        tex=root+'textures/block/'+sheet+'.png'
        assert z.read(tex)[16:24]==bytes([0,0,0,128,0,0,4,0])
        assert json.loads(z.read(tex+'.mcmeta'))['animation']['frametime']==7
    assert len(models)==304 and models=={k for k in packaged if k.startswith(root+'models/block/')}
    print('Pass (JAR audit): 40 blockstates, 304 unique models, all face UVs, minimum light, 8 animated sheets and both languages.')
