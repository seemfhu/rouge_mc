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

float box(vec2 p,vec2 radius){
    vec2 d=abs(p)-radius;
    return max(d.x,d.y);
}
// A simplified block figure, not a duplicate of the player's skin. The
// foreground depth test reveals only the hidden portion of the locator.
void locate(){
    vec2 p=vec2(abs(local.x),local.y);
    float head=box(p-vec2(0.,1.51),vec2(.31,.34));
    float body=box(p-vec2(0.,.93),vec2(.285,.325));
    float arm=box(p-vec2(.37,.89),vec2(.115,.25));
    float boots=box(p-vec2(.163,.35),vec2(.121,.33));
    float d=min(min(head,body),min(arm,boots));
    float aa=clamp(fwidth(d)*.6,.009,.075);
    float outline=1.-smoothstep(.023-aa,.023+aa,abs(d));
    float key=1.-smoothstep(.072-aa,.072+aa,d);
    if(key<=0.)discard;
    vec3 ink=mix(vec3(.012,.075,.115),vec3(.13,.56,.59),step(d,-.04)*.52);
    ink=mix(ink,vec3(.51,1.,.95),outline);
    float alpha=key*mix(.62,.98,outline);
    colour=vec4(ink*alpha,alpha);
}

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
        value=baked.rgb*(Kind==3?.50*wallGain:.58);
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
    if(Kind==1){locate();return;}
    vec3 glow=light();
    if(Kind==3){compose(vec3(0.),0.,glow);return;}
    // Filter within one receiver. Raised and lower bridge tiles never bleed.
    vec2 point=floor(local.xz)+clamp(fract(local.xz),vec2(.0625),vec2(.9375));
    vec4 shade=texture(Shade,.5+point/128.);
    float shadow=clamp(shade.r*.35+shade.g*.46,0.,.65);
    vec2 offset=local.xz-Feet.xz;
    float d=length(offset);
    float height=Feet.y-local.y;
    // Keep the foot contact in place on a jump, soften it as the gap grows.
    float contact=(1.-smoothstep(.18,.60+.08*max(0.,height),d))
                    *(1.-smoothstep(.04,1.95,abs(height)))*.52;
    float opacity=1.-(1.-shadow)*(1.-contact);
    vec3 ink=vec3(.011,.037,.095);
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
