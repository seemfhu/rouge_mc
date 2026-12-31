#version 150
in vec2 uv;
flat in vec4 state;
flat in float extent;
flat in int ground;
out vec4 colour;
const float TAU=6.283185307;
const vec3 brass=/*gate.brass*/vec3(1.,.56,.11);
const vec3 gold=vec3(1.3,1.,.45);
const vec3 ink=vec3(.018,.036,.065);
float band(float d,float r,float aa){return 1.-smoothstep(r,r+aa,abs(d));}
float grain(vec2 q){
    vec3 h=fract(q.xyx*vec3(.1031,.11369,.13787));
    h+=dot(h,h.yzx+19.19);
    return fract((h.x+h.y)*h.z);
}
float cog(float a,float teeth){
    return smoothstep(.23,.49,cos(teeth*a));
}
// Paired bronze teeth, two independently rotating engraved chapter rings,
// a central padlock and a deep enamel substrate.
vec3 medallion(vec2 p,float t,float open,bool machine,float aa,out float mask){
    float r=length(p);
    float a=atan(p.y,p.x+.00001);
    float clock=t*3.+open*1.95;
    float outer=machine?1.+.109*cog(a+clock,16.):1.;
    mask=1.-smoothstep(outer-.015,outer+aa,r);
    vec3 body=mix(ink,vec3(.078,.119,.151),.49+.45*p.y);
    float light=.74+.26*cos(a-1.98);
    float face=band(r-.898,.07,aa);
    float gild=band(r-outer+.039,.014,aa)+.66*band(r-.721,.013,aa);
    if(machine){
        gild+=.72*band(r-.554-.055*cog(a-2.*clock,10.),.036,aa);
        body+=brass*.62*light*smoothstep(.94,1.,r);
    }else{
        gild+=.72*band(abs(p.x)+abs(p.y)-.71,.021,aa);
    }
    float detail=face*smoothstep(.49,.91,cos(24.*(a-clock)));
    vec3 c=body+brass*light*(.52*face+gild)+gold*detail;
    // Padlock silhouette is invariant under decoration and colour changes.
    float shackle=band(length(vec2(p.x,max(0.,p.y-.097)))-.15,.034,aa)
                  *smoothstep(.02,.069,p.y);
    vec2 box=abs(p-vec2(0,-.104))-vec2(.226,.167);
    float lock=1.-smoothstep(.0,aa,max(box.x,box.y));
    float hole=1.-smoothstep(.041,.041+aa,length(p-vec2(0,-.08)));
    hole=max(hole,band(p.x,.02,aa)*band(p.y+.145,.043,aa));
    c=mix(c,gold,max(lock,shackle));
    return mix(c,ink,hole);
}
void main(){
    float h=state.x;
    int family=int(state.y+.5);
    float open=state.z;
    // Every oscillation wraps after 128 seconds with DepthCue's clock.
    float t=state.w*TAU/128.;
    vec2 p=uv;
    float aa=max(.004,max(fwidth(p.x),fwidth(p.y))*.88);
    float x=abs(p.x);
    float q=x/extent;
    float retreat=smoothstep(.02,.82,open);
    float dissolve=1.-smoothstep(.53,.997,open);
    vec3 accent=family==0?/*gate.water*/vec3(.08,.92,.99):(family==1?brass:/*gate.amethyst*/vec3(.74,.37,1.1));
    if(ground>=2){
        // Barycentric edges cut across a darker amethyst core. Face lighting
        // and the lower glow follow the real, extruded triangle geometry.
        float tip=1.-p.x-p.y;
        float gleam=band(tip,.017,aa*.77);
        float facet=band(min(p.x,p.y),.009,aa*.53);
        float light=ground==2?.51:(ground==3?.19:(ground==4?.08:.32));
        vec3 glass=mix(ink,vec3(.35,.19,.77),light*(1.18-.54*tip));
        vec3 rim=vec3(1.06,.63,1.31)*(.65*gleam+.30*facet);
        colour=vec4(glass+rim,.96)*dissolve;
        return;
    }
    if(ground==1){
        float depth=abs(p.y);
        float lateral=1.-smoothstep(extent-.33,extent,x);
        float wave=sin(8.*x-57.*t)*.047+sin(13.*p.y+4.*p.x+31.*t)*.031;
        float spread=band(depth-.49-wave-.86*open,.02,aa);
        float tint=(1.-smoothstep(.18,1.48,depth))*lateral;
        float edge=band(depth-.55,.026,aa)+.57*band(depth-.68,.011,aa);
        float portion=smoothstep(-.2,.04,q-retreat);
        float spark=spread*(.6+.4*sin(7.*p.x+45.*t));
        float strength=(.15*tint+.63*edge)*portion;
        vec3 rgb=accent*(.71*strength+spark*(family==0?.74:.18));
        colour=vec4(rgb,min(.79,strength))*dissolve;
        return;
    }
    float y=p.y/h;
    float edge=min(p.y,h-p.y);
    float rim=extent-x;
    float drift=sin(4.1*p.x+1.3*p.y+31.*t);
    float curl=sin(8.3*p.x+.64*drift+1.43*p.y+29.*t);
    float curtain=retreat*(extent+.21)-x;
    float retained=1.-smoothstep(-.12,.06,curtain-.12-.18*curl*retreat);
    float tear=band(curtain-.18*curl*retreat,.025,aa)*smoothstep(.04,.21,open);
    if(family==1){
        retained=1.-smoothstep(-.04,.04,curtain-.05);
        tear=band(curtain,.022,aa)*smoothstep(.04,.21,open);
    }
    float foam=1.-smoothstep(.026,.24+.086*drift,p.y);
    vec3 face;
    float opacity;
    if(family==0){
        // Broken highlights follow falling water, with a frothing hem and
        // a brighter wake along the two retracting edges.
        float flow=sin(13.*p.x+.86*curl+1.5*drift+.91*p.y+36.*t);
        float peak=smoothstep(.68,.999,flow);
        float drops=grain(floor(vec2(12.*p.x+1.2*drift,3.1*p.y+40.*t/TAU)));
        float fleck=smoothstep(.89,1.,drops);
        vec3 body=mix(vec3(.012,.097,.18),vec3(.019,.4,.48),.5+.36*curl+.14*drift);
        face=body+accent*(peak*(.095+.16*fleck)+foam*.63+.13*fleck+.16*y*y);
        opacity=.33+.095*peak+.17*foam+.075*curl;
    }else if(family==1){
        // Inset vertical bronze leaves with brushed ribs and a gold seam.
        float cell=fract((x-.41*open)*1.25);
        float rib=band(cell-.5,.016,aa);
        float rimLight=.61+.25*drift+.14*curl;
        face=mix(ink,vec3(.32,.154,.047),.46*rimLight)+brass*(.26*rib+.11*cell);
        face+=brass*(band(edge-.08,.018,aa)+.52*band(edge-.25,.023,aa));
        opacity=.68+.1*rib;
    }else{
        // Interlocking black amethyst shards. The suspended stones drift
        // out of phase and slide towards the jambs as the lock opens.
        float col=floor((x-1.44*open)*1.42);
        float seed=grain(vec2(col,sign(p.x)+.5));
        float bob=.108*sin(seed*TAU+43.*t);
        vec2 grid=vec2(x-1.44*open,p.y-bob-.45*seed+open*seed)*vec2(1.42,.73);
        vec2 g=(fract(grid)-.5)*2.;
        float diamond=abs(g.x)*.89+abs(g.y)*.76;
        float stone=1.-smoothstep(.71,.75+aa,diamond);
        float cut=band(diamond-.699,.012,aa);
        float slope=g.y-.3*g.x;
        float faceLight=.12+.33*step(0.,slope)+.17*step(.0,g.x);
        float plasma=band(y-.5-.026*curl-.053*drift,.002,aa*.5);
        face=mix(accent*(.1+.19*plasma+.028*drift),
                 vec3(.23,.126,.461)*faceLight+accent*(.28*cut+.04*curl),stone);
        opacity=.19+.7*stone;
    }
    vec2 slot=vec2(p.x,p.y-h*.5);
    float rail=band(abs(slot.y)-.121,.019,aa);
    face+=brass*.44*rail;
    // Brass posts flank the moving surface, including the three-block
    // gangways. The warm padlock disappears before the walkway opens.
    float post=1.-smoothstep(.082,.125,rim);
    face=mix(face,ink+brass*(.32+.24*drift),post);
    face+=gold*.83*band(rim-.134,.013,aa);
    opacity=max(opacity,.83*post);
    face=face*retained+accent*.92*tear;
    opacity*=retained;
    float crest=1.-smoothstep(0.,.29,open);
    float size=family==1?1.17:(family==2?.98:.81);
    if(crest>0. && dot(slot,slot)<2.*size*size){
        float mask;
        vec3 enamel=medallion(slot/size,t,open,family==1,aa/size,mask);
        float halo=max(0.,1.-abs(length(slot)/size-1.)*3.);
        face+=accent*.22*halo*halo*crest;
        face=mix(face,enamel,mask*crest);
        opacity=mix(opacity,.98,mask*crest);
    }
    colour=vec4(face,opacity)*dissolve;
}
