#version 150
uniform vec3 Focus;
uniform vec3 View;
uniform int Detail;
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
vec3 horizon(){
    vec2 q=p+.14*Focus.xy;
    float t=Focus.z;
    // Bands of turquoise and violet wander at different apparent depths.
    float wave=q.y+.35*q.x+2.6*sin(q.x*.23+t*2.)+.7*cos(q.y*.87-t*3.);
    float veil=sin(wave*.34+View.z)*.5+.5;
    vec3 col=mix(vec3(.026,.056,.153),vec3(.119,.134,.334),veil);
    col+=vec3(.005,.205,.195)*pow(max(0.,1.-abs(cos(wave*.15))),2.);
    col+=vec3(.57,.78,.95)*stars(q*.66,.045);
    if(Detail>0){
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
