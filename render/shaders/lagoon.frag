#version 150
// @moonGrade
uniform sampler2D Mirror;
uniform float Time;
uniform float Strength;
uniform vec3 Weather; // storm, gust, sheet lightning
uniform int LightCount;
uniform vec4 Sources[3];
uniform vec4 Radiance[3];
in vec2 water;
flat in int nearby;
out vec4 color;
float hash(vec2 p){
    vec3 a=fract(p.xyx*vec3(.1031,.11369,.13787));
    a+=dot(a,a.yzx+19.19);
    return fract((a.x+a.y)*a.z);
}
// Six low bits encode a distance in eighths of a block, saturating at 7.875.
// The first wet and dry samples straddle a bank by exactly one eighth.
float shore(vec4 cell){
    ivec3 b=ivec3(cell.rgb*255.+.5);
    return cell.a==0.?-1.:float(((b.r&3)<<4)|((b.g&3)<<2)|((b.b>>1)&3));
}
float sun(vec4 p){return 1.-float(int(p.b*255.+.5)&1);}
float bank(vec2 coord,ivec2 key,vec4 cell,out float moon){
    // Filter the shadow bit *after* decoding. Never filter water coverage.
    vec2 p=fract(coord)-.5;
    ivec2 dir=ivec2(sign(p))*(textureSize(Mirror,0).x/512);
    ivec2 last=textureSize(Mirror,0)-1;
    vec4 a=texelFetch(Mirror,clamp(key+ivec2(dir.x,0),ivec2(0),last),0);
    vec4 b=texelFetch(Mirror,clamp(key+ivec2(0,dir.y),ivec2(0),last),0);
    vec4 c=texelFetch(Mirror,clamp(key+dir,ivec2(0),last),0);
    p=abs(p);
    float m=sun(cell);
    moon=mix(mix(m,a.a>0.?sun(a):m,p.x),mix(b.a>0.?sun(b):m,c.a>0.?sun(c):m,p.x),p.y);
    return max(0.,mix(mix(shore(cell),shore(a),p.x),mix(shore(b),shore(c),p.x),p.y))*.125;
}
vec3 spell(float wave,float glint){
    vec3 energy=vec3(0.);
    for(int i=0;i<LightCount;i++){
        if((nearby&(1<<i))==0)continue;
        vec2 delta=water-Sources[i].xz;
        float h=Sources[i].y+.111111;
        float d=dot(delta,delta)+h*h;
        float fall=max(0.,1.-d/(Sources[i].w*Sources[i].w));
        float ring=1.-smoothstep(.03,.15,abs(fall-.48-.16*wave));
        // Reflected point projects toward the camera with height.
        vec2 q=delta-vec2(.905055*max(h,0.));
        float across=(q.x-q.y)*.707+.10*wave;
        float along=(q.x+q.y)*.707+.24*wave;
        float image=max(0.,1.-across*across*4.1-along*along*.48);
        energy+=Radiance[i].rgb*Radiance[i].a*fall*(
            fall*(.42+.35*glint)+.14*ring+image*image*(1.52+.86*glint));
    }
    return energy/(1.+energy);
}
void main(){
    vec2 uv=.5+water/128.;
    // Shore distances are stored on the original 4 samples/block lattice.
    vec2 coord=uv*512.;
    int stride=textureSize(Mirror,0).x/512;
    ivec2 key=clamp(ivec2(coord),ivec2(0),ivec2(511))*stride;
    vec4 still=texelFetch(Mirror,key,0);
    if(still.a==0.)discard;
    float moon;
    float d=bank(coord,key,still,moon);
    // At an exact bank/stone tie, float interpolation can round a land
    // pixel into the first wet texel. Reserve this subpixel edge for stone.
    if(d<.0005)discard;

    // The two wave trains run at different angles. Integer harmonics keep
    // the 128-second clock continuous. Facets align to the orthographic view.
    float t=Time*.049087385;
    vec2 p=vec2(water.x-water.y,water.x+water.y)*.70710678;
    vec2 facet=floor(p*vec2(4.1,13.)+vec2(0.,.6*sin(p.x*3.7)));
    float grain=hash(facet);
    float curl=sin(dot(p,vec2(1.39,1.18))+t*14.);
    float swell=sin(dot(p,vec2(.58,2.46))-t*26.+.81*curl);
    float ripple=sin(dot(p,vec2(-1.36,7.36))+t*51.+1.19*swell-.95*curl);
    float glint=sin(facet.y*1.36+facet.x*.57-t*71.+grain);
    float wave=.56*swell+.29*ripple+.15*glint;
    float lane=sin(p.x*.186+p.y*.037+.098*swell+.054*curl);
    float path=smoothstep(.56,.985,lane)*moon;
    float crest=smoothstep(.46,.94,.61*ripple+.29*swell+.10*curl);
    float flash=crest*smoothstep(.54,.97,grain)*(.65+.35*glint);
    float shimmer=smoothstep(.83,.998,.59*ripple+.24*swell+.17*glint);

    // Water plane stays anchored. Only reflected radiance refracts.
    // Calm banks, crisp nearby shapes, stormier open water.
    float calm=smoothstep(0.,2.9,d);
    float windScale=.36+.56*calm+.68*Weather.x;
    vec2 offset=(vec2(.115*wave)+vec2(1.,-1.)*(.067*ripple+.051*glint))*windScale;
    vec2 reflected=uv+offset/128.;
    vec4 ref=texture(Mirror,reflected);
    // Bilinear footprints must not mix empty texels into edge silhouettes.
    if(ref.a<.11 || d<.09)ref=still;
    float hot=smoothstep(.72,.94,ref.a);
    float wall=smoothstep(.21,.42,ref.a);
    vec4 a=texture(Mirror,reflected-vec2((.35+.11*glint)/128.));
    vec4 b=texture(Mirror,reflected-vec2((.85-.16*ripple)/128.));
    vec3 trail=a.rgb*smoothstep(.71,.95,a.a)+b.rgb*smoothstep(.71,.94,b.a)*.53;
    float shoal=1.-smoothstep(.04,2.85,d+.12*wave);
    float bend=sin(dot(water,vec2(4.51,-2.95))+t*19.+swell);
    float net=1.-smoothstep(.03,.24,abs(bend+.66*ripple));
    vec3 bed=mix(vec3(.024,.066,.156),vec3(.033,.238,.361),.41+.17*wave+.22*lane);
    bed=mix(bed,vec3(.029,.54,.531),.92*shoal);
    bed+=vec3(.052,.214,.155)*net*shoal*(.63+.37*swell);
    // Moon shadow falls on the bed. Keep the reflected building's own
    // lighting separate to avoid darkening the same occlusion twice.
    bed*=.54+.46*moon;
    vec3 sky=vec3(.035,.107,.183)*(.71+.29*wave);
    vec3 surface=bed+sky*(.49+.5*path);
    vec3 mirror=ref.rgb*vec3(.91,.993,1.06)*(.955+.077*wave);
    float visibility=mix(.77,.88,smoothstep(.78,1.27,Strength));
    visibility*=1.-.20*Weather.x;
    surface=mix(surface,mirror,wall*visibility*(.975-.18*shoal));
    surface+=bed*.13*wall;
    surface=mix(surface,ref.rgb*(.83+.16*crest+.09*glint),hot);
    // Taper reflected light along the wind direction.
    float run=.37+.49*grain+.14*glint;
    vec4 tail=texture(Mirror,reflected-vec2((1.22+.42*swell+.29*glint)/128.));
    trail+=tail.rgb*smoothstep(.74,.97,tail.a)*.57*run;
    surface+=trail*(.145+.49*crest+.125*glint)*run;
    surface+=vec3(.058,.144,.19)*path*(1.-.76*wall);
    // A broken ribbon of skylight on the open channel. Keep the lit
    // strokes short, with an unbroken darker band below façades.
    float skyband=.5+.5*sin(.39*p.x+.108*p.y+.34*curl+.21*swell);
    float opening=(1.-.9*wall)*(1.-shoal)*(.41+.59*moon);
    float flank=smoothstep(.42,.94,skyband);
    surface+=opening*(vec3(.016,.089,.108)*flank*(.58+.42*wave)
             +vec3(.37,.68,.87)*crest*flank*(.19+.36*grain));
    surface+=vec3(.73,.97,1.)*(flash*(.085+.22*moon+.74*path)
              +shimmer*(.32+.52*path)*moon)*(1.-.57*wall);
    float edge=1.-smoothstep(.021,.085,d+.02*wave);
    float wash=1.-smoothstep(.018,.107,abs(d-.26-.11*swell-.057*ripple));
    float foam=(edge*.58+wash*.35*smoothstep(-.49,.62,bend))*(.46+.54*moon);
    surface+=vec3(.31,.72,.77)*foam*(.60+.40*grain);
    if(Weather.x>0.){
        // A moving swell steepens into foam as it meets the actual shore.
        // Keep the wave crests underneath actors and the solid breakwater.
        float wind=Weather.y;
        float front=dot(p,vec2(1.38,.61))-t*72.+.46*curl+.19*swell;
        float bankWave=sin(front);
        float sea=sin(.53*p.x+1.19*p.y-t*45.+.32*curl);
        float breaking=.45*bankWave+.28*sea+.15*ripple+.12*swell;
        float cap=smoothstep(.55-.18*wind,.81,breaking+.17*grain);
        float surge=.66+.49*bankWave+.24*sea+.14*ripple;
        float reach=1.-smoothstep(.04,.52,d-surge);
        float lace=1.-smoothstep(.055,.34,abs(d-surge+.14*glint));
        float froth=reach*(.2+.23*net+.27*grain)+.37*lace;
        // Rain rings spread at independent, world-anchored impact sites.
        vec2 cell=water*.96;
        vec2 seed=floor(cell);
        float cycle=t*(151./6.2831853)+hash(seed+2.17);
        float age=fract(cycle);
        seed+=mod(floor(cycle),151.)*5.83;
        vec2 splash=fract(cell)-.5+.22*(vec2(hash(seed+4.41),hash(seed-.77))-.5);
        float radius=length(splash);
        float ring=1.-smoothstep(.018,.063,abs(radius-.37*age));
        float spray=ring*(1.-age)*smoothstep(.06,.26,age)*smoothstep(.31,.81,hash(seed));
        float foamLight=cap*(.44+.69*grain)+froth+.83*edge+.79*spray;
        surface=mix(surface*vec3(.52,.66,.84),vec3(.014,.097,.19),.29*(1.-hot));
        surface+=vec3(.01,.093,.117)*(.44+.56*breaking);
        surface+=vec3(.60,.92,1.)*foamLight*(.75+.25*moon);
        surface+=vec3(.09,.18,.235)*Weather.z*(.53+.47*sea+.51*cap);
        foam=max(foam,foamLight);
    }
    if(nearby!=0)surface+=spell(wave,crest);
    // Hue-preserving shoulder on reflected lamps and spell flashes.
    surface=moonGrade(surface);
    float opacity=.87+.12*wall+.13*hot+.042*shoal+.12*flash+.15*foam;
    color=vec4(surface,min(.98,opacity*Strength));
}
