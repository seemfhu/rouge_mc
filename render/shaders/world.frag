#version 150
uniform sampler2D Scene;
uniform sampler2D Depth;
uniform sampler2D Irradiance;
uniform int Tier;
uniform int Quality;
in vec3 nearPoint;
in vec3 direction;
out vec4 color;

// The atlas contains sky access and two families of local lights at each
// voxel. Keep world-space sampling independent of zoom and screen resolution.
ivec2 page(ivec3 c){
    return c.xz+ivec2(64,576)+128*ivec2(c.y&3,c.y>>2);
}
float luminance(vec3 c){return dot(c,vec3(.236,.683,.081));}
float sampleAO(ivec2 p,float z,float scale){
    ivec2 size=textureSize(Depth,0);
    float dz=(z-texelFetch(Depth,clamp(p,ivec2(0),size-1),0).r)*scale;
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
    // All the near-facing orthographic normals are positive in this district.
    ivec3 cell=ivec3(floor(pos-.035*normal));
    bool volume=cell.y>=0 && cell.y<16 && all(lessThan(abs(vec2(cell.xz)+.5),vec2(64.)));
    ivec2 q=page(clamp(cell,ivec3(-64,0,-64),ivec3(63,15,63)));
    int info=volume?int(texelFetch(Irradiance,q,0).a*255.+.5):0;
    int lamp=volume?int(texelFetch(Irradiance,q+ivec2(512,0),0).a*255.+.5):0;
    int mat=info>>4;
    float sun=mat==0?1.:float(info&15)/15.;
    float warm=float(lamp>>4)/15.;
    float ice=float(lamp&15)/15.;
    float top=normal.y;
    float upper=smoothstep(1.1,3.8,pos.y);
    // Key light strengthens on roofs, leaving walking shadows to DepthCue.
    float access=mix(1.,.48+.52*sun,upper);
    float key=(.29*normal.z+.065*normal.x+.96*top)*access;
    float ao=0.;
    if(Quality>=2){
        int d=clamp(int(.145/max(.001,span)+.5),2,9);
        float units=length(direction);
        ao=sampleAO(pixel+ivec2(0,d),z,units)+sampleAO(pixel-ivec2(0,d),z,units)
          +sampleAO(pixel+ivec2(d,0),z,units)+sampleAO(pixel-ivec2(d,0),z,units);
        ao=min(1.,ao*.48);
    }
    // A warm western sun in the harbour, cooler jade and indigo offshore.
    float garden=Tier==0?1.:0.;
    float storm=Tier>=4?1.:0.;
    float fleet=Tier==2?1.:0.;
    vec3 albedo=inputColor.rgb;
    float grey=luminance(albedo);
    float bright=max(albedo.r,max(albedo.g,albedo.b));
    float chroma=bright-min(albedo.r,min(albedo.g,albedo.b));
    float neutral=1.-smoothstep(.025,.32,chroma);
    float leaf=mat==3?1.:0.;
    float cloth=mat==9?1.:0.;
    vec3 ambient=mix(vec3(.391,.504,.695),vec3(.312,.414,.586),storm);
    vec3 moon=mix(vec3(.46,.525,.49),vec3(.76,.57,.37),garden);
    moon+=fleet*vec3(.035,.015,-.025);
    vec3 source=mix(vec3(grey),albedo,.83+.16*leaf-.12*cloth);
    // Lower exposure on bright decorative paving and reserve white for spells.
    source*=1.-.11*neutral*smoothstep(.46,.94,grey);
    vec3 c=source*(ambient+moon*key);
    // Softer transmitted light in foliage, without losing dark branches.
    c+=leaf*source*vec3(.174,.114,.083)*(.46+.54*sun);
    // Reflected sky along frame and roof edges. Maintain a mild fill
    // on dark vanilla faces that have already received block shading.
    c+=vec3(.027,.043,.051)*(1.-top)*upper*(1.-smoothstep(.16,.56,grey));
    vec3 dim=vec3(.017,.038,.083)+garden*vec3(.016,.003,.0);
    c+=dim*(1.-grey)*(.89-.23*key);
    c*=1.-.32*ao;
    // A grazing line of light on the exposed top lip. Avoid outlining every
    // individual block on level paving.
    float lip=(1.-smoothstep(.0,.11,1.-fract(pos.y)))*(1.-top)*sun*upper;
    c+=vec3(.078,.109,.13)*lip;
    // Offset the existing floor lighting at roofs and on vertical façades.
    float lift=mix(.07,1.,max(upper,1.-top));
    c+=lift*(.45+.55*grey)*(warm*vec3(.50,.225,.052)+ice*vec3(.032,.131,.162));
    // Distinct lamp materials remain visible even if the vanilla light map
    // has pushed their texture close to white.
    if(mat==6){
        float hot=smoothstep(.45,1.,grey);
        vec3 copper=vec3(1.,.56,.167)+vec3(0.,.31,.34)*hot;

        // The spectrum of luminous blocks is encoded in the sky nibble.
        int family=info&15;
        vec3 light=family==1?copper:(family==2?
                    mix(vec3(1.,.54,.73),vec3(1.,.865,.893),hot):vec3(.48,.903,1.));
        light+=vec3(.25,.11,.07)*hot;
        float buried=1.-smoothstep(.1,2.25,pos.y);
        float outputGain=(.73+.35*hot)*(1.-.26*buried);
        c=mix(c,light*outputGain,.60+.12*hot);
    }else{
        c*=1.-.115*storm;
        float high=max(c.r,max(c.g,c.b));
        c/=1.+.87*max(0.,high-.72);
    }
    // World-anchored shafts of warm light in the garden and low blue haze
    // in the outer districts. Keep the central walkable surface unobscured.
    float band=sin(dot(pos.xz,vec2(.32,-.63))+.13*pos.y);
    float mist=smoothstep(1.95,12.,pos.y)*(.038+.065*storm);
    c=mix(c,vec3(.38,.60,.775),mist);
    c+=vec3(.13,.075,.021)*garden*key*smoothstep(.1,.98,band)*(.55+.45*leaf);
    // Sparse pools of skylight make plain upper decks less uniform.
    float scatter=smoothstep(.18,.96,band+.27*sin(dot(pos.xz,vec2(.77,.29))));
    c+=vec3(.043,.077,.099)*scatter*access*upper*(.15+.85*top)*(1.-garden);
    float y0=luminance(c);
    c=mix(c,vec3(.017,.043,.089)+.87*c,smoothstep(.4,0.9,1.-y0)*.52);
    vec2 ndc=gl_FragCoord.xy/vec2(size)*2.-1.;
    float radius=dot(ndc,ndc);
    c*=1.-.167*smoothstep(.36,1.91,radius);
    color=vec4(c,inputColor.a);
}
