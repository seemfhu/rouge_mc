#version 150
// This pass outputs premultiplied colours over the live, already rendered destination.
in vec2 uv;
out vec4 frag;
uniform float Aspect, Age, Reveal;
// @scene

#ifdef RETURN
// The victory voyage is optional and independent of dungeon transfers.
uniform sampler2D LiveZ;
uniform int DepthMask;
uniform mat4 ToClip;
uniform vec3 ToEye;
uniform float Reach;
const vec3 Tint=vec3(1.,194./255.,81./255.);
vec3 relativeAt(mat4 inverseClip, vec3 eye, vec2 q, float z){
    vec4 h = inverseClip * vec4(q*2.-1.,z*2.-1.,1.);
    return h.xyz/max(.000001,h.w)+eye;
}
float distanceAt(mat4 inv,vec3 eye,vec2 q,float z){
    if (z < .999999) return length(relativeAt(inv,eye,q,z));
    // Void follows the ray/ground intersection. Orthographic rays have different
    // origins, so deriving the ray from the far point alone would warp the rim.
    vec3 a=relativeAt(inv,eye,q,0.), v=relativeAt(inv,eye,q,.99)-a;
    if (v.y >= -.00001 || a.y < 0.) return Reach;
    return length(a-v*(a.y/v.y)) + 1.25;
}
float waveField(vec2 p) {
    float d=DepthMask==0 ? length(p+vec2(0.,.048))*Reach*1.65 :
        distanceAt(ToClip,ToEye,uv,texture(LiveZ,uv).r);
    float knee=Reach*.78;
    return d<=knee ? d : knee+.2*Reach*(1.-exp(-(d-knee)/(.2*Reach)));
}
#endif
void main(){
    vec2 p=(uv-.5)*vec2(Aspect,1.);
#ifdef MIST
    // Entry, floor change, replay and defeat all use the same cloud banks.
    frag=pixelMist(p,Reveal<0.?clamp(Age/.82,0.,1.):1.-Reveal,Age);
#else
    if (Reveal<0.) {
        vec4 cloud=pixelMist(p,clamp(Age/2.16,0.,1.),Age);
        frag=mix(cloud,vec4(nightSea(p,Age),1.),smoothstep(2.16,2.86,Age));
        return;
    }
    vec3 base=nightSea(p,Age);
    float t=smoothstep(0.,1.,Reveal);
    if (t>=1.) {frag=vec4(0.);return;}
    float radius=mix(-.86,Reach+1.45,t*(.66+.34*t));
    float delta=waveField(p)-radius;
    float alpha=smoothstep(-.38,.38,delta);
    float glow=exp(-abs(delta)*2.7);
    float spark=1.-smoothstep(.028,.125,abs(delta));
    float trail=exp(-abs(delta+.63)*15.)*.33;
    float gate=smoothstep(0.,.068,t)*(1.-smoothstep(.91,1.,t));
    vec3 edge=((.49*glow+trail)*Tint+spark*vec3(1.,.88,.64)*.78)*gate;
    frag=vec4(base*alpha+edge,alpha);
#endif
}
