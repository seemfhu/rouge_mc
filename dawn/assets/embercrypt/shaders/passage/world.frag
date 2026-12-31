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

uniform sampler2D Scene;
uniform sampler2D Depth;
uniform sampler2D Irradiance;
uniform int Tier;
uniform int Quality;
uniform float WindTime;
uniform vec4 Style; // moon, storybook, storm, twilight
in vec3 nearPoint;
in vec3 direction;
out vec4 color;

// Two alpha pages per voxel. The RGB planes still belong to DepthCue.
ivec2 page(ivec3 c){
    return c.xz+ivec2(64,576)+128*ivec2(c.y&3,c.y>>2);
}
float luminance(vec3 c){return dot(c,vec3(.236,.683,.081));}
vec3 palette(vec3 a,vec3 b,vec3 c,vec3 d){
    return a*Style.x+b*Style.y+c*Style.z+d*Style.w;
}
// Share the four contact probes with a small, depth-limited focus kernel.
// Neither sky nor the far side of a silhouette can leak into a foreground edge.
float probe(ivec2 pixel,float z,float units,bool soften,vec3 center,inout vec3 offset){
    ivec2 p=clamp(pixel,ivec2(0),textureSize(Depth,0)-1);
    float dz=(z-texelFetch(Depth,p,0).r)*units;
    if(soften && abs(dz)<.43){
        offset+=(texelFetch(Scene,p,0).rgb-center)*(1.-smoothstep(.21,.43,abs(dz)));
    }
    return smoothstep(.10,.45,dz)*(1.-smoothstep(1.,2.75,dz));
}
void main(){
    ivec2 pixel=ivec2(gl_FragCoord.xy);
    ivec2 size=textureSize(Depth,0);
    vec4 inputColor=texelFetch(Scene,pixel,0);
    float z=texelFetch(Depth,pixel,0).r;
    vec3 pos=nearPoint+direction*z;
    vec3 dx=dFdx(pos),dy=dFdy(pos);
    float span=length(dFdx(nearPoint));
    vec3 normal=abs(cross(dx,dy));
    normal=normal/max(.000001,normal.x+normal.y+normal.z);
    color=inputColor;
    if(z>=.999999 || max(abs(pos.x),abs(pos.z))>63.95 || pos.y< -2.1 || pos.y>20.3)return;
    if(dot(Style,vec4(1.))<.5)return;
    // All the near-facing orthographic normals are positive in this district.
    ivec3 cell=ivec3(floor(pos-.035*normal));
    bool volume=cell.y>=0 && cell.y<16 && all(lessThan(abs(vec2(cell.xz)+.5),vec2(64.)));
    ivec2 q=page(clamp(cell,ivec3(-64,0,-64),ivec3(63,15,63)));
    int info=volume?int(texelFetch(Irradiance,q,0).a*255.+.5):0;
    int lamp=volume?int(texelFetch(Irradiance,q+ivec2(512,0),0).a*255.+.5):0;
    int mat=info>>4;
    float sun=(mat==0 || mat==6)?1.:float(info&15)/15.;
    float warm=float(lamp>>4)/15.;
    float ice=float(lamp&15)/15.;
    float top=normal.y;
    float upper=smoothstep(1.1,3.8,pos.y);
    vec2 ndc=gl_FragCoord.xy/vec2(size)*2.-1.;
    float radius=dot(ndc,ndc);
    float ao=0.;
    vec3 texel=inputColor.rgb;
    if(Quality>=2){
        int d=clamp(int(.13/max(.001,span)+.5),1,7);
        float units=length(direction);
        float focus=(Style.y+.45*Style.w)*smoothstep(3.,8.,pos.y)*smoothstep(.23,1.,radius);
        bool soften=focus>.01 && mat!=6;
        vec3 offset=vec3(0.);
        ao+=probe(pixel+ivec2(0,d),z,units,soften,texel,offset);
        ao+=probe(pixel-ivec2(0,d),z,units,soften,texel,offset);
        ao+=probe(pixel+ivec2(d,0),z,units,soften,texel,offset);
        ao+=probe(pixel-ivec2(d,0),z,units,soften,texel,offset);
        ao=min(1.,ao*.48);
        texel+=offset*(.174*focus);
    }
    // Terrain itself stays fixed. Displace material detail inside a leaf or
    // cloth face only. Reject fetches across a discontinuity in scene depth.
    float flutter=0.;
    bool tree=mat==3, textile=mat==9 && pos.y>2.2;
    bool pendant=mat==6 && Tier==2 && pos.y>2.5;
    if(WindTime>=0. && (tree||textile||pendant)){
        float t=WindTime*.049087385;
        float gust=sin(.32*pos.x+.17*pos.z-31.*t);
        float ripple=sin(1.81*pos.y+pos.x*.72+pos.z*1.23-49.*t);
        flutter=tree?.57*gust+.43*ripple:(pendant?gust:.24*gust+.76*ripple);
        float sizeWorld=tree?.065:(pendant?.056:.098);
        vec2 d=vec2(flutter,.38*ripple)*sizeWorld/max(.001,span);
        if(Quality>=2){
            ivec2 other=clamp(pixel+ivec2(round(d)),ivec2(0),size-1);
            float stepZ=abs(texelFetch(Depth,other,0).r-z)*length(direction);
            if(stepZ<.16)texel=mix(texel,texelFetch(Scene,other,0).rgb,.58);
        }
        texel*=1.+(tree?.119:.083)*flutter;
    }
    // Project gaps in the cloud layer along Terrace's shadow rays. Same
    // world-space pattern across roofs and walls regardless of camera motion.
    vec2 plane=pos.xz+pos.y*vec2(1.1,.48);
    float beam=dot(plane,vec2(.259,.648));
    float strand=.63*sin(beam)+.153*sin(3.43*beam-.25)+.127*sin(6.53*beam-.17);
    float wave=smoothstep(-.32,.82,strand);
    float gap=smoothstep(-.69,.64,strand+.5*sin(dot(plane,vec2(.91,-.31))));
    float clouds=mix(.75+.25*wave,(.44+.84*wave)*(.31+.79*gap),Style.y+Style.w);
    // The later floor pass owns sharp shadows and most of the local light at
    // walking height. Let more of the directional key reach the ground here.
    float lift=mix(.07,1.,max(upper,1.-top));
    float access=mix(1.,.13+.87*sun,lift);
    float key=(.24*normal.z+.065*normal.x+.96*top)*access*mix(.85,clouds,.54+.46*lift);
    float air=.42+.39*top+.085*normal.x+.185*normal.z;
    vec3 sky=palette(vec3(.057,.12,.263),vec3(.448,.56,.794),vec3(.098,.062,.163),vec3(.16,.208,.409));
    vec3 direct=palette(vec3(.252,.456,.863),vec3(1.72,1.11,.537),vec3(.16,.172,.33),vec3(1.22,.723,.431));
    // At blue hour the sun fades before the lanterns. A straight mix of
    // warm and cool keys would turn neutral white on the pale stone paths.
    float blueHour=4.*Style.x*Style.w;
    direct*=mix(vec3(1.),vec3(.44,.73,1.),blueHour);
    sky*=mix(vec3(1.),vec3(.58,.85,1.04),blueHour);
    vec3 amber=palette(vec3(1.,.42,.11),vec3(1.,.55,.24),vec3(1.,.153,.02),vec3(1.,.41,.097));
    vec3 marine=palette(vec3(.19,.75,1.),vec3(.32,1.,.86),vec3(.235,.30,1.),vec3(.05,.82,1.));
    vec3 flux=lift*(amber*warm*dot(Style,vec4(1.19,1.62,2.43,2.71))
                   +marine*ice*dot(Style,vec4(.44,.31,.39,.49)));
    // Scene already has vanilla block lighting. Approximate linear albedo and
    // leave some fill in the dark faces instead of applying shading twice.
    float grey=luminance(texel);
    vec3 albedo=texel*mix(texel,vec3(1.),.13+.13*(1.-top));
    albedo=mix(vec3(luminance(albedo)),albedo,dot(Style,vec4(.86,.95,.72,.86)));
    float chroma=max(texel.r,max(texel.g,texel.b))-min(texel.r,min(texel.g,texel.b));
    float pale=smoothstep(.54,.92,grey)*(1.-smoothstep(.025,.32,chroma));
    albedo*=1.-pale*dot(Style,vec4(.34,.16,.47,.34));
    float day=0.;
    float off=0.;
    if(SkyBreak.x>.5){
        day=opening(plane);
        off=oceanMask(pos.xz);
        // Direct sunlight uses the existing baked shadow and cloud probes.
        float shafts=.5+.5*sin(beam*.82+2.5*Tempest.z+.16*strand);
        sky=mix(sky,vec3(.47,.68,.91),day);
        direct=mix(direct,vec3(1.67,1.22,.73)*(.58+.72*shafts+.26*gap),day);
        flux*=1.-.47*day;
        sky+=vec3(.21,.35,.56)*SkyBreak.y*(.29+.92*off);
        direct+=vec3(.21,.32,.50)*SkyBreak.y*(.45+.52*off);
    }
    vec3 c=albedo*(sky*air+direct*key+flux)+.026*flux;
    if(mat==3)c+=.17*(.4+.6*sun)*albedo*(direct+flux);
    if(mat==4 || mat==5)c+=.13*albedo*sky;
    float lip=smoothstep(.91,.996,fract(pos.y-.001))*(1.-top)*upper;
    c+=lip*(.022+.09*sun)*(sky+.43*direct);
    if(WindTime>=0.&&Tier==1&&pos.y<1.03&&top>.68){
        float swash=sin(pos.x*.78+pos.z*.32-WindTime*1.5217089);
        c+=vec3(.011,.021,.031)*smoothstep(.35,.95,swash);
    }
    c*=1.-.40*ao;
    if(mat==6){
        // The skylight nibble is a spectrum id on emissive blocks. Reserve
        // the brightest cores for elevated lamps and the arch.
        int family=info&15;
        vec3 pearl=palette(vec3(.969,.565,.346),vec3(1.,.387,.312),vec3(1.,.118,.015),vec3(1.,.296,.068));
        vec3 bulb=family==1?amber:(family==2?pearl:marine);
        float power=family==1?3.55:(family==2?2.81:1.15);
        power*=mix(.38,1.,smoothstep(.65,3.5,pos.y));
        float core=smoothstep(.29,.94,grey);
        core*=core;
        c=c*.19+power*(bulb*(.082+.918*core)*(.78+.22*top)+.037*core*core);
    }
    // Veil only elevated architecture, never the clear central combat plane.
    float storm=Tier>=4?1.:0.;
    float farEdge=smoothstep(.23,1.,ndc.y);
    float aerial=smoothstep(2.5,13.,pos.y)*(.55+.45*smoothstep(.04,1.,radius));
    // Light catches the far edge of the orthographic scene. Keep the
    // navigable centre clear and avoid veiling the emissive lamp cores.
    aerial+=farEdge*farEdge*(mat==6?.08:.38)*(.2+.8*upper);
    vec3 veil=palette(vec3(.075,.197,.42),vec3(1.,.657,.314),vec3(.11,.045,.19),vec3(.71,.414,.441));
    c=mix(c,veil,aerial*(dot(Style,vec4(.054,.178,.056,.079))+.025*storm));
    vec3 rays=palette(vec3(.015,.046,.089),vec3(.35,.229,.080),vec3(0.),vec3(.14,.092,.056));
    c+=rays*wave*wave*(.027+.40*aerial)*(.42+.58*access);
    vec3 airlight=palette(vec3(.01,.034,.12),vec3(.35,.172,.087),
                          vec3(.047,.014,.09),vec3(.115,.062,.136));
    c+=airlight*farEdge*farEdge*(.11+.29*upper);
    c*=1.-smoothstep(.23,2.,radius)*dot(Style,vec4(.42,.31,.64,.42));
    c*=dot(Style,vec4(.92,1.08,.95,1.08));
    // Filmic shoulder and split-tone toe from the market study. Preserve
    // source alpha so modded transparent layers can still composite normally.
    c=sqrt(clamp(c*(2.51*c+.03)/(c*(2.43*c+.59)+.14),0.,1.));
    float luma=luminance(c);
    c=mix(vec3(luma),c,dot(Style,vec4(.92,.97,1.01,1.)));
    vec3 toe=palette(vec3(.011,.024,.041),vec3(.076,.05,.117),vec3(.022,.009,.048),vec3(.018,.042,.078));
    float shadow=1.-luma;
    c+=shadow*shadow*shadow*toe;
    if(SkyBreak.x>.5){
        float reveal=SkyBreak.y;
        float dim=SkyBreak.z*(1.-reveal);
        float light=1.-dim*(.13+.86*off);
        c*=max(.038,light);
        c*=1.-.15*day-.10*reveal;
        // Cool rim during the flash. A warmer, directional light returns
        // with dawn. Keep fine stone contrast and avoid clipping lamp cores.
        c+=vec3(.035,.068,.114)*reveal*(.18+off)*(.2+.8*access);
        float band=dot(plane,vec2(.236,.11))+Tempest.z*3.9;
        float veilSun=wave*gap*(.29+.71*access);
        float edgeSun=1.-smoothstep(.03,.19,abs(Court.y-.47-clamp(dot(plane,vec2(.009,.006)),-.29,.29)));
        c+=vec3(1.,.79,.43)*(.037+.125*veilSun+.083*edgeSun)*day*(1.-.6*luma);
        c+=vec3(.115,.079,.034)*day*smoothstep(.34,.91,sin(band))*veilSun;
        c*=mix(SkyBreak.w,1.,.75*day);
        c=mix(c,vec3(.009,.019,.039),off*dim*.15);
    }
    color=vec4(c,inputColor.a);
}
