"""Build a standard GeckoLib 4 geometry and matching swatch atlas from the rest mesh."""
import json,struct,zlib
from pathlib import Path
root=Path("build/encore")
assets=root/'generated/assets/embercrypt'
(assets/'geo').mkdir(parents=True,exist_ok=True)
(assets/'textures/entity').mkdir(parents=True,exist_ok=True)
bones=[]
colors=[]
for line in (root/'bind.txt').read_text().splitlines():
    t=line.split()
    if t[0]=='joint':
        _,name,parent,x,y,z=t
        b=dict(name=name,pivot=[-16*float(x),16*float(y),16*float(z)],cubes=[])
        if int(parent)>=0:b['parent']=bones[int(parent)]['name']
        bones.append(b)
    else:
        x,y,z,w,h,d=map(float,t[2:8])
        rgb=int(t[8])
        if rgb not in colors:colors.append(rgb)
        slot=colors.index(rgb)
        assert slot<32 and (w+d)*32<126 and (h+d)*16<62
        bones[int(t[1])]['cubes'].append(dict(origin=[round(-16*(x+w/2),5),round(16*(y-h/2),5),round(16*(z-d/2),5)],
            size=[16*w,16*h,16*d],uv=[slot%4*128+1,slot//4*64+1]))
geo=dict(description=dict(identifier='geometry.encore_dj',texture_width=512,texture_height=512,
    visible_bounds_width=9,visible_bounds_height=8,visible_bounds_offset=[0,3,0]),bones=bones)
out=assets/'geo/encore_dj.geo.json'
out.write_text(json.dumps({'format_version':'1.12.0','minecraft:geometry':[geo]},separators=(',',':'))+'\n')
def chunk(name,body):
    return struct.pack('>I',len(body))+name+body+struct.pack('>I',zlib.crc32(name+body))
tiles=colors+[0]*(32-len(colors))
pixels=b''.join((b'\0'+b''.join(n.to_bytes(3,'big')*128 for n in tiles[k:k+4]))*64 for k in range(0,32,4))
(assets/'textures/entity/encore_dj.png').write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',512,512,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(pixels,9))+chunk(b'IEND',b''))
# Decode the exported resource to feed the isolated Forge/Gecko test fixtures.
with (root/'baked.txt').open('w') as f:
    for b in json.loads(out.read_bytes())['minecraft:geometry'][0]['bones']:
        x,y,z=b['pivot']
        print('bone',b['name'],b.get('parent','-'),-x,y,z,file=f)
        for c in b['cubes']:
            u,v=c['uv']
            x,y,z=c['origin']
            w,h,d=c['size']
            print('box',-(x+w)/16,y/16,z/16,-x/16,(y+h)/16,(z+d)/16,tiles[u//128+4*(v//64)],file=f)
