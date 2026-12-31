#version 150
uniform vec4 Tempest;  // precipitation, ground film, cloud opening, lightning style
uniform vec4 SkyBreak; // fifth floor, lightning, dark banks, brightness
uniform vec4 Court;    // storm radius, cloud front progress

uniform vec3 Focus;
uniform vec3 View;
uniform int Detail;
uniform vec3 Weather;
in vec2 p;
flat in vec3 rightAxis;
flat in vec3 upAxis;
flat in vec3 toEye;
flat in vec3 ornament;
out vec4 colour;

vec3 hash3(vec2 cell){
    vec3 v=fract(cell.xyx*vec3(.1031,.11369,.13787));
    v+=dot(v,v.yzx+19.19);
    return fract((v.xxy+v.yzz)*v.zyx);
}
float stars(vec2 point,float size){
    vec3 r=hash3(floor(point)+31.8);
    vec2 a=abs(fract(point)-.15-r.xy*.70);
    float d=max(a.x,a.y);
    float pin=1.-smoothstep(.0,size,d);
    if(r.z>.90){
        float crosshair=max(0.,1.-(min(a.x,a.y)*6.+d)/(.12+size));
        pin+=crosshair*crosshair*1.24+.18*max(0.,1.-d/.18);
    }
    return pin*r.z*(.76+.24*sin(11.*Focus.z+r.y*47.));
}
// Two octaves of drifting haze. The camera moves past each layer at a
// different speed. Only pixels beyond the shore take this path.
float mist(vec2 q){
    vec2 i=floor(q),u=fract(q);
    u=u*u*(3.-2.*u);
    return mix(mix(hash3(i).y,hash3(i+vec2(1.,0.)).y,u.x),
               mix(hash3(i+vec2(0.,1.)).y,hash3(i+1.).y,u.x),u.y);
}
vec3 curtain(vec2 q,float t){
    vec2 drift=vec2(cos(t*2.),sin(t*2.));
    float n=mist(q*.24+drift);
    float m=mist(q*.57-.83*drift+n);
    float a=.66*n+.34*m;
    float x=q.x+.19*q.y;
    float f=q.y+.32*q.x+1.4*sin(.48*x+2.*t)+.76*sin(.76*x-3.*t)+1.24*a;
    float y=abs(fract(f/13.)-.5)*13.;
    float arc=1.-smoothstep(.08,1.3,y);
    float halo=1.-smoothstep(.1,5.,y);
    float rays=sin(x*12.+1.3*sin(x*2.6-t*5.)+6.*a+4.*t)*.5+.5;
    vec3 light=mix(vec3(.40,.21,.73),vec3(.025,.74,.68),smoothstep(.15,.84,n));
    vec3 veil=light*(.44*halo+.34*arc)*(.35+.64*a)*(.56+.44*rays);
    veil+=vec3(.30,.20,.41)*smoothstep(.34,.89,a)*(.12+.61*halo);
    return veil;
}
vec3 ocean(){
    // Continue the dark sea beyond the last loaded blocks. Unlike the
    // ordinary sky, no stars or floating monuments pierce the squall.
    vec2 q=p+Focus.xy;
    float t=Focus.z;
    float cloud=sin(q.y*1.13+q.x*.53-t*45.);
    float crest=sin(q.x*1.38-q.y*.98-t*72.+cloud*.61);
    float chop=sin(q.y*5.1-q.x*2.16+t*104.+1.42*crest);
    vec3 salt=hash3(floor(q*vec2(2.2,8.6)));
    float breaking=.55*crest+.19*cloud+.26*chop;
    float tip=smoothstep(.64-.19*Weather.y,.99,breaking+.26*salt.r);
    vec3 sea=mix(vec3(.010,.046,.113),vec3(.047,.20,.315),.55+.45*breaking);
    sea+=vec3(.32,.57,.70)*tip*(.46+.5*salt.b);
    if(SkyBreak.x>.5){
        // Far water is never a screen mask. This path is drawn only at sky depth.
        float day=Tempest.z;
        float u=q.x+.22*q.y+.47*chop;
        float shaft=1.-smoothstep(.4,10.,abs(u+8.));
        vec3 calm=vec3(.032,.179,.244)+vec3(.032,.085,.094)*(.5+.5*crest);
        calm+=vec3(.94,.69,.36)*shaft*(.17+.42*tip+.14*salt.b);
        sea=mix(sea,calm,day);
        sea*=max(.04,1.-SkyBreak.z*(1.-SkyBreak.y));
        sea+=vec3(.077,.15,.245)*SkyBreak.y*(.62+.32*crest);
        return sea*mix(SkyBreak.w,1.,.8*day);
    }
    return sea+vec3(.085,.15,.21)*Weather.z*(.62+.32*crest);
}
vec3 horizon(){
    if(Weather.x>0.)return ocean();
    vec2 q=p+.14*Focus.xy;
    float t=Focus.z;
    // Bands of turquoise and violet wander at different apparent depths.
    float wave=q.y+.35*q.x+2.6*sin(q.x*.23+t*2.)+.7*cos(q.y*.87-t*3.);
    float veil=sin(wave*.34+View.z)*.5+.5;
    vec3 col=mix(vec3(.026,.056,.153),vec3(.119,.134,.334),veil);
    col+=vec3(.005,.205,.195)*pow(max(0.,1.-abs(cos(wave*.15))),2.);
    col+=vec3(.57,.78,.95)*stars(q*.66,.045);
    if(Detail>0){
        col=col*.76+curtain(q+vec2(0.,View.z*1.67),t);
        // A small meteor sweeps through a different part of the sky each
        // cycle. Fade it out before moving the origin to the next trail.
        float loop=t*(12./6.2831853);
        float age=fract(loop);
        if(age<.19){
            vec2 key=hash3(vec2(floor(loop),View.z)).xy;
            vec2 v=q-vec2(19.-age*200.,key.y*23.-9.);
            float wd=abs(v.y-.34*v.x+(age-.095)*68.);
            float tail=(1.-smoothstep(.005,.064,wd))*max(0.,1.-abs(v.x-1.5)/1.85);
            float spark=1.-smoothstep(.00,.18,abs(v.x)+wd);
            col+=vec3(.61,.94,1.)*(tail*.57+spark)*smoothstep(0.,.025,age)*(1.-smoothstep(.13,.19,age));
        }
        // Wide, stepped streaks like distant silver ripples on a dark sea.
        vec2 a=p+.44*Focus.xy;
        float row=floor(a.y*5.);
        vec2 tile=vec2(a.x*.34+.77*sin(row+t*3.),row);
        vec3 rip=hash3(floor(tile)+81.);
        float foam=abs(fract(tile.x)-.5)+.17*abs(fract(a.y*5.)-.5);
        float lit=(1.-smoothstep(.09,.4,foam))*smoothstep(.64,1.,rip.y);
        col+=vec3(.093,.32,.43)*lit*(.37+.63*veil)*(.55+.45*cos(t*24.+rip.x*19.));
        col+=vec3(.51,.82,.91)*stars((p+Focus.xy*.22)*1.95,.061);
    }
    if(Detail>1)col+=vec3(.97,.68,.38)*stars((p+Focus.xy*.39)*.39+38.,.025);
    return col;
}
float stroke(float v,float width,float aa){
    return 1.-smoothstep(width-aa,width+aa,abs(v));
}
vec3 carving(vec2 uv,float lit,float aa,vec3 jewel,float side){
    vec2 a=abs(uv);
    float d=max(a.x,a.y),diamond=a.x+a.y;
    float inlay=stroke(d-.875,.025,aa)+stroke(d-.71,.013,aa)*step(.52,min(a.x,a.y));
    float glyph=stroke(diamond-.51,.024,aa)+stroke(diamond-.65,.014,aa);
    float gleam=1.-smoothstep(.35-aa,.35+aa,d+min(a.x,a.y)*2.2);
    if(side>1.5){
        glyph=stroke(length(a)-.55,.026,aa)+stroke(diamond-.75,.013,aa);
        gleam=1.-smoothstep(.35-aa,.35+aa,length(uv));
        gleam*=smoothstep(.31-aa,.31+aa,length(uv-vec2(.15,.10)));
        gleam+=1.-smoothstep(.085-aa,.085+aa,abs(uv.x-.13)+abs(uv.y-.095));
    }else if(side>.5){
        glyph=stroke(d-.46,.026,aa)+stroke(diamond-.63,.019,aa);
        gleam=1.-smoothstep(.23-aa,.23+aa,diamond);
        gleam+=stroke(diamond-.33,.018,aa);
    }
    float torches=smoothstep(.65,.69,min(a.x,a.y))*step(d,.79);
    float seams=step(.97,fract(uv.x*2.5+.5))+step(.97,fract(uv.y*2.5+.5));
    vec3 body=vec3(.026,.090,.195)+jewel*(.108+.071*hash3(floor(uv*5.)).y-seams*.051);
    body*=lit;
    body=mix(body,vec3(.94,.60,.24)*(.50+lit*.5),inlay);
    body+=jewel*(.58*glyph+.74*stroke(d-.99,.024,aa)+.24*max(0.,1.-diamond*1.9));
    body+=vec3(.84,1.,.98)*(gleam+torches);
    return body;
}
vec4 monument(){
    vec3 jewel=mix(vec3(.20,.969,.946),vec3(.72,.48,1.),step(.71,ornament.z));
    // One closed-form ray/box intersection, no depth texture or ray marching.
    vec3 v=p.x*rightAxis+p.y*upAxis;
    vec3 e=toEye;
    e.xz=mix(vec2(.00001),e.xz,step(vec2(.00001),abs(e.xz)));
    vec3 t=(sign(e)-v)/e;
    float front=min(min(t.x,t.y),t.z);
    vec3 hit=v+front*e;
    float edge=max(max(abs(hit.x),abs(hit.y)),abs(hit.z));
    float aa=clamp(fwidth(p.x)*.75,.006,.045);
    float fill=1.-smoothstep(1.,1.+aa,edge);
    bool nearCube=ornament.x>.9;
    float r=length(p);
    vec3 body=vec3(0.);
    if(fill>.0){
        vec2 uv=front==t.x?hit.zy:front==t.y?hit.xz:hit.xy;
        float lambert=front==t.y?1.4:front==t.x?.82:.48;
        body=nearCube?carving(uv,lambert,aa,jewel,front==t.x?1.:front==t.y?0.:2.):jewel*(lambert*.53+.4*stroke(max(abs(uv.x),abs(uv.y))-.90,.10,aa));
    }
    vec3 c=body*fill;
    if(nearCube){
        float s=sin(ornament.y),b=cos(ornament.y);
        vec2 ring=mat2(b,-s,s,b)*p;
        float radius=length(ring*vec2(1.,2.64));
        float inside=ring.y<0.?1.:1.-fill;
        float edgeLight=stroke(radius-2.17,.026,aa*1.6)+.6*stroke(radius-2.39,.017,aa*1.6);
        float bend=max(0.,1.-abs(radius-2.17)*2.9);
        float phase=Focus.z*8.+ornament.z*19.;
        vec2 dotPos=vec2(cos(phase),sin(phase)/2.64)*2.17;
        vec2 spark=abs(ring-dotPos);
        float dotCore=1.-smoothstep(.105-aa,.105+aa,spark.x+spark.y);
        c+=vec3(.98,.70,.35)*inside*(.66*edgeLight+.21*bend*bend+dotCore);
        c+=jewel*max(0.,1.-r*.36)*(.18+.15*cos(phase))*(1.-fill);
    }
    return vec4(c,fill)*ornament.x;
}
void main(){
    colour=ornament.x==0.?vec4(horizon(),1.):monument();
}
