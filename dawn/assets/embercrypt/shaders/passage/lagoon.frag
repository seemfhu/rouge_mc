#version 150
uniform vec4 Tempest;  // precipitation, ground film, cloud opening, lightning style
uniform vec4 SkyBreak; // fifth floor, lightning, dark banks, brightness
uniform vec4 Court;    // storm radius, cloud front progress

// Local coordinates belong to the same node-6 atlas on all three passes.
// Keep the south quay and the unbroken central octagon visible in darkness.
float oceanMask(vec2 pos){
    vec2 d=abs(pos-.5);
    float width=Court.x>.0?Court.x:1.;
    float r=max(max(d.x,d.y),.625*(d.x+d.y));
    float dock=(1.-smoothstep(3.5,8.5,d.x))*smoothstep(19.,24.,pos.y)*(1.-smoothstep(46.,52.,pos.y));
    float far=smoothstep(13.*width,25.8*width,r);
    return far*mix(.42,1.,smoothstep(21.,26.,r))*(1.-.91*dock);
}
// Light reaches the north-west quay first, before the receding cloud edge
// crosses the fighting floor. The mask is pinned to the world, not the screen.
float opening(vec2 p){
    float front=.47+clamp(dot(p,vec2(.009,.006)),-.29,.29);
    float f=Court.y>0.?Court.y:Tempest.z;
    return .37*Tempest.z+.63*smoothstep(front-.19,front+.22,f);
}
uniform float StrikeClock;

// Shared moonlight grade for terrain layers only. Lift deep blues, hold
// amber highlights and roll off over-range light without clipping a channel.
vec3 moonGrade(vec3 light) {
    float peak=max(light.r,max(light.g,light.b));
    vec3 tint=mix(vec3(.865,.97,1.06),vec3(1.02,.997,.975),smoothstep(.06,.94,peak));
    float warm=smoothstep(.035,.39,light.r-light.b);
    tint+=warm*vec3(.065,.014,-.045);
    return light*tint/(1.+.82*max(0.,peak-.89));
}

uniform sampler2D Mirror;
uniform float Time;
uniform float Strength;
uniform vec3 Weather; // storm, gust, sheet lightning
uniform vec4 Style; // moonlight, storybook, dark fantasy, twilight
uniform int LightCount;
uniform vec4 Sources[3];
uniform vec4 Radiance[3];
in vec2 water;
flat in int nearby;
flat in int hitMask;
uniform int HitCount;
uniform vec4 Impacts[8];
uniform vec4 Coast; // tier, sluice x/z, elapsed time or -1
// Same strike slots as StormFront. No projected glow on dry pixels.
const vec2 seaStrike[8]=vec2[8](vec2(11.,39.),vec2(26.,8.),vec2(9.,26.),vec2(-25.,-5.),
    vec2(26.,-6.),vec2(-9.,26.),vec2(22.,19.),vec2(18.,-24.));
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

    // Blend the material parameters before shading. The bake, wave field
    // and reflection taps are shared, even between two districts.
    vec4 s=Style;
    if(dot(s,vec4(1.))<.001)s=vec4(0.,0.,0.,1.);
    // The live framebuffer is display-referred, unlike the HDR proofs.
    vec3 deep=mat4x3(vec3(.038,.086,.142),vec3(.114,.519,.590),
                     vec3(.074,.034,.134),vec3(.027,.149,.285))*s;
    vec3 shallow=mat4x3(vec3(.047,.286,.351),vec3(.343,.861,.749),
                        vec3(.139,.091,.337),vec3(.044,.474,.526))*s;
    vec3 marine=mat4x3(vec3(.19,.75,1.),vec3(.32,1.,.86),
                       vec3(.235,.30,1.),vec3(.05,.82,1.))*s;
    vec3 saffron=mat4x3(vec3(1.,.42,.11),vec3(1.,.55,.24),
                        vec3(1.,.153,.020),vec3(1.,.41,.097))*s;
    float dawn=SkyBreak.x>.5?opening(water):0.;
    if(SkyBreak.x>.5){
        deep=mix(deep,vec3(.026,.229,.302),dawn);
        shallow=mix(shallow,vec3(.192,.62,.64),dawn);
        marine=mix(marine,vec3(.37,.87,.93),dawn);
    }
    float silver=dot(s,vec4(.91,.52,.48,.91));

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
    float lane=sin(p.x*.95+p.y*.077+.43*wave);
    float path=smoothstep(.14,1.,lane)*moon;
    float crest=smoothstep(.46,.94,.61*ripple+.29*swell+.10*curl);
    float flash=crest*smoothstep(.54,.97,grain)*(.65+.35*glint);
    float shimmer=smoothstep(.83,.998,.59*ripple+.24*swell+.17*glint);

    // Water plane stays anchored. Only reflected radiance refracts.
    // Calm banks, crisp nearby shapes, stormier open water.
    float calm=smoothstep(0.,2.9,d);
    float windScale=(.36+.56*calm)*dot(s,vec4(1.04,.66,1.15,.93))+.68*Weather.x;
    windScale*=1.-.47*dawn;
    vec2 offset=(vec2(.115*wave)+vec2(1.,-1.)*(.067*ripple+.051*glint))*windScale;
    float rippleLight=0.;
    if(hitMask!=0)for(int i=0;i<HitCount;i++){
        if((hitMask & (1<<i))==0)continue;
        vec4 event=Impacts[i];
        vec2 delta=water-event.xy;
        float dist=length(delta);
        if(dist>1.14)continue;
        float a=event.z,front=dist-(.055+.98*a);
        float fade=(1.-a)*(1.-a)*event.w;
        float crest=(1.-smoothstep(.008,.070,abs(front)))
            +.49*(1.-smoothstep(.008,.047,abs(front+.205)));
        rippleLight+=fade*crest;
        offset+=delta/max(.08,dist)*(.082*crest*fade);
    }
    // A transient surge starts only on a closed-to-open gate change.
    if(Coast.x==3. && Coast.w>=0.){
        vec2 delta=water-Coast.yz;
        float dist=length(delta);
        float wavefront=dist-13.*Coast.w;
        float band=(1.-smoothstep(.08,.92,abs(wavefront+.23*ripple)))*(1.-smoothstep(2.25,4.,Coast.w));
        offset+=.17*band*delta/max(dist,.08);
        rippleLight+=band*(.41+.23*grain);
    }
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
    float skyband=.5+.5*sin(.39*p.x+.108*p.y+.34*curl+.21*swell);
    float k=clamp(.17+.66*shoal+.13*wave+.16*skyband+.12*moon-.21*path,0.,1.);
    vec3 bed=mix(deep,shallow,k*k);
    bed+=marine*net*shoal*(.045+.116*moon)*(.63+.37*swell);
    // Moon shadow falls on the bed. Keep the reflected building's own
    // lighting separate to avoid darkening the same occlusion twice.
    bed*=.59+.41*moon;
    vec3 surface=bed+marine*(.008+.026*skyband)*(.71+.29*wave);
    vec3 mirrorTint=mat4x3(vec3(.63,.75,.84),vec3(1.02,1.11,1.04),
                           vec3(.73,.44,.74),vec3(.87,.99,1.06))*s;
    vec3 mirror=ref.rgb*mirrorTint*(.955+.077*wave);
    float visibility=dot(s,vec4(.86,.46,.78,.81))*(.91+.14*smoothstep(.78,1.27,Strength));
    visibility*=1.-.20*Weather.x;
    surface=mix(surface,mirror,wall*visibility*(.975-.18*shoal));
    surface+=bed*.13*wall;
    // Tint only the baked lamp images. Keep the cool and warm light
    // families distinct, and leave real-time spell colours alone.
    vec3 lamp=mix(marine,saffron,smoothstep(-.22,.18,ref.r-ref.b));
    surface=mix(surface,mix(ref.rgb,lamp*max(ref.r,ref.b),.43)*(.94+.16*crest+.09*glint),hot);
    // Taper reflected light along the wind direction, reusing the same
    // three taps for the coloured streaks in all four palettes.
    float run=.37+.49*grain+.14*glint;
    vec4 tail=texture(Mirror,reflected-vec2((1.22+.42*swell+.29*glint)/128.));
    trail+=tail.rgb*smoothstep(.74,.97,tail.a)*.57*run;
    vec3 streak=mix(marine,saffron,smoothstep(-.14,.14,trail.r-trail.b));
    trail=mix(trail,streak*max(trail.r,trail.b),.55);
    surface+=trail*(.18+.52*crest+.14*glint)*run;
    surface+=marine*(.09+.062*grain)*silver*path*(1.-.76*wall);
    // A broken ribbon of skylight on the open channel. Keep the lit
    // strokes short, with an unbroken darker band below façades.
    float opening=(1.-.9*wall)*(1.-shoal)*(.41+.59*moon);
    float flank=smoothstep(.42,.94,skyband);
    vec3 skyLight=mix(marine,vec3(.78,.95,1.),.68);
    surface+=opening*silver*flank*(marine*.059*(.58+.42*wave)
             +skyLight*crest*(.16+.31*grain));
    surface+=skyLight*(1.-.76*wall)*(silver*flash*(.085+.22*moon+.74*path)
              +dot(s,vec4(.45,.79,.16,.74))*shimmer*(.31+.68*path)*moon);
    float edge=1.-smoothstep(.021,.085,d+.02*wave);
    float wash=1.-smoothstep(.018,.107,abs(d-.26-.11*swell-.057*ripple));
    float foam=(edge*.58+wash*.35*smoothstep(-.49,.62,bend))*(.46+.54*moon);
    surface+=mix(marine,skyLight,.34)*foam*(.52+.36*grain);
    if(Weather.x>0. && Tempest.x>0.){
        vec3 settled=surface;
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
        foam=max(foam,foamLight*Tempest.x);
        surface=mix(settled,surface,Tempest.x);
    }
    if(Weather.z>.001){
        vec2 delta=water-seaStrike[int(mod(floor((StrikeClock>0.?StrikeClock:Time)/16.),8.))];
        vec2 viewRay=vec2(delta.x-delta.y,delta.x+delta.y)*.7071;
        float trail=1.-smoothstep(.035,.44+.4*calm,abs(viewRay.x+.35*wave+.19*glint));
        trail*=smoothstep(-.7,.45,viewRay.y)*(1.-smoothstep(2.,14.,viewRay.y));
        float core=1./(1.+1.9*dot(delta,delta));
        surface+=vec3(.59,.83,1.17)*Weather.z*(core+trail*(.11+.73*crest+.31*grain));
    }
    if(Coast.x==1. || Coast.x==2.){
        float front=.39+.33*sin(.78*water.x+.32*water.y-t*31.)+.13*wave;
        float white=(1.-smoothstep(.012,.22,abs(d-front)))*(.32+.68*grain);
        surface+=vec3(.32,.68,.73)*white*(Coast.x==1.?.65:.37);
    }
    if(Coast.x>=0. && Coast.x<4.){
        // Fish pass beneath sunlit shallows, fading below walls and reflections.
        vec2 f=vec2(p.x-Time*1.125,p.y);
        vec2 cellID=floor(f/vec2(16.,9.));
        float pick=hash(vec2(mod(cellID.x,9.),cellID.y));
        vec2 q=mod(f,vec2(16.,9.))-vec2(8.,3.+pick*3.);
        if(abs(q.x)<.9 && abs(q.y)<.7 && pick>.41){
            q.y+=.09*sin(q.x*5.+t*117.);
            float fish=1.-smoothstep(.75,1.1,length(q*vec2(2.25,6.9)));
            if(q.x<-.23&&q.x>-.64&&abs(q.y)<(-q.x-.23)*.43)fish=1.;
            surface*=1.-fish*.41*shoal*(1.-wall);
        }
    }
    if(SkyBreak.x>.5){
        float offshore=oceanMask(water);
        float horizon=smoothstep(23.,32.,length(water));
        float dark=max(.52*offshore,horizon)*SkyBreak.z*(1.-SkyBreak.y);
        surface*=max(.039,1.-dark);
        surface+=vec3(.057,.103,.168)*SkyBreak.y*(.44+crest);
        float sunPatch=1.-smoothstep(.05,6.2,abs(p.x+7.+.19*p.y+.84*wave));
        surface+=dawn*(vec3(.028,.105,.121)+vec3(.85,.61,.30)*sunPatch*(.17+.65*crest+.42*shimmer));
        surface*=mix(SkyBreak.w,1.,.79*dawn);
    }
    surface+=rippleLight*vec3(.50,.80,.93);
    if(nearby!=0)surface+=spell(wave,crest);
    // Hue-preserving shoulder on reflected lamps and spell flashes.
    surface=moonGrade(surface);
    float opacity=.87+.12*wall+.13*hot+.042*shoal+.12*flash+.15*foam;
    color=vec4(surface,min(.98,opacity*Strength));
}
