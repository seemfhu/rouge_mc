#version 150
uniform int Kind;
uniform vec3 Feet;
uniform float Strength;
uniform sampler2D Shade;
uniform sampler2D Irradiance;
uniform int Quality;
uniform float Time;
uniform int LightCount;
uniform vec4 Sources[8];
uniform vec4 Radiance[8];
flat in vec3 normal;
flat in int mask;
in vec3 local;
out vec4 colour;

// Shore distance lives in the baked alpha channel. Phase wraps at 128 seconds.
float glints(vec2 p){
    float t=Time*.049087385;
    float a=sin(dot(p,vec2(2.2,3.8))+t*17.);
    float b=sin(dot(p,vec2(-4.1,2.6))-t*24.);
    float ribbon=1.-smoothstep(.04,.34,abs(a+b*.72));
    if(Quality==2){
        float crest=sin(dot(p,vec2(-1.6,7.1))+t*33.+a);
        ribbon+=.6*(1.-smoothstep(.03,.29,abs(crest+b*.62)));
    }
    return .22+.78*ribbon*(.7-.3*b);
}
vec3 light(){
    vec3 value=vec3(0.);
    if(Quality>0){
        vec4 baked=texture(Irradiance,.5+(local.xz+normal.xz*.16)/128.);
        float wallGain=1.-.36*smoothstep(1.,4.,local.y);
        value=baked.rgb*(Kind==3?.58*wallGain:.61);
        if(baked.a>.003 && local.y<2.8){
            float gain=baked.a*(1.-smoothstep(.3,2.8,local.y));
            vec2 p=local.xz+normal.xz*local.y*1.4;
            value+=vec3(.075,.39,.47)*gain*glints(p)*(Kind==3?.86:.54);
        }
    }
    if(mask!=0){
        vec3 energy=vec3(0.);
        for(int i=0;i<LightCount;++i){
            if((mask&(1<<i))==0)continue;
            vec3 delta=Sources[i].xyz-local;
            float radius=Sources[i].w;
            float fall=max(0.,1.-dot(delta,delta)/(radius*radius));
            // Broad spill with a brighter core, smoothly bounded during volleys.
            energy+=Radiance[i].rgb*(Radiance[i].a*fall*fall*(.45+.90*fall));
        }
        value+=energy*.92/(1.+energy);
    }
    return value;
}
// Premultiplied shadow and additive light share one draw. Leave contrast
// under the player's feet and keep the two navigation colours legible.
void compose(vec3 ink,float opacity,vec3 glow){
    float peak=max(glow.r,max(glow.g,glow.b));
    float alpha=min(.96,opacity+(1.-opacity)*peak*.41);
    if(alpha<.001)discard;
    colour=vec4(ink*opacity+glow,alpha)*Strength;
}
void main(){
    vec3 glow=light();
    if(Kind==3){
        // A westward key leaves the east-facing walls a cool shade. Retain
        // the reflected light along the waterline and the warm lamp pools.
        float shade=normal.x*.24+normal.z*.08;
        compose(vec3(.013,.055,.115),shade,glow);
        return;
    }
    // Filter within one receiver. Raised and lower bridge tiles never bleed.
    vec2 point=floor(local.xz)+clamp(fract(local.xz),vec2(.0625),vec2(.9375));
    vec4 shade=texture(Shade,.5+point/128.);
    float umbra=smoothstep(.17,.83,shade.r);
    float shadow=clamp(mix(shade.r,umbra,.57)*.62+shade.g*.44,0.,.78);
    if(Quality>0){
        // The blue lift is confined to the directly lit planes.
        glow+=vec3(.031,.060,.083)*(1.-umbra)*(1.-shade.g);
    }
    vec2 offset=local.xz-Feet.xz;
    float d=length(offset);
    float height=Feet.y-local.y;
    // Keep the foot contact in place on a jump, soften it as the gap grows.
    float contact=(1.-smoothstep(.18,.60+.08*max(0.,height),d))
                    *(1.-smoothstep(.04,1.95,abs(height)))*.52;
    float opacity=1.-(1.-shadow)*(1.-contact);
    vec3 ink=vec3(.015,.048,.122);
    // Only near the player: amber continuous at a solid obstruction.
    // A cyan broken line marks a covered but walkable threshold.
    float nearFeet=1.-smoothstep(2.05,3.65,d);
    float tick=1.-smoothstep(.54,.69,fract(3.*(local.x+local.z)));
    float wall=smoothstep(.50,.94,shade.b);
    float roof=smoothstep(.50,.94,shade.a)*tick;
    float edge=Kind==0?max(wall,roof)*nearFeet:0.;
    vec3 accent=wall>=roof?vec3(1.,.68,.21):vec3(.29,.95,.92);
    ink=mix(ink,accent,edge);
    opacity=mix(opacity,.92,edge);
    compose(ink,opacity,glow*(1.-edge)*(1.-contact)*(1.-shade.g*.48));
}
