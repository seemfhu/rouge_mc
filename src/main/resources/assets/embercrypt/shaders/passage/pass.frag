#version 150
// This pass outputs premultiplied colours over the live, already rendered destination.
in vec2 uv;
out vec4 frag;
uniform sampler2D Before, OldZ, LiveZ;
uniform int DepthMask;
uniform mat4 FromClip, ToClip, ToSource;
uniform vec3 FromEye, ToEye, Tint;
uniform float Aspect, Age, Reveal, Reach;
uniform vec3 Wake;
uniform float Span, Radius;
// @scene

// Unproject each depth in its own camera basis. Offsets are eye minus feet, in
// blocks, computed on the CPU in doubles. No subtraction of large floats here.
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
float waveField(vec2 p,vec2 oldUV) {
    float r=length(p+vec2(0.,.048))*Reach*1.65;
    float current=r, previous=r;
    if ((DepthMask & 2)!=0) current=distanceAt(ToClip,ToEye,uv,texture(LiveZ,uv).r);
    if ((DepthMask & 1)!=0) previous=distanceAt(FromClip,FromEye,oldUV,texture(OldZ,oldUV).r);
    // A near surface in either room should meet the front even when it maps
    // to distant sky in the other. Bound the correction at silhouettes.
    float d = DepthMask==3 ? min(previous,current)+min(.72,abs(previous-current)*.22)
                          : ((DepthMask & 2)!=0 ? current:previous);
    float knee=Reach*.78;
    return d<=knee ? d : knee+.2*Reach*(1.-exp(-(d-knee)/(.2*Reach)));
}
void main(){
    vec2 p=(uv-.5)*vec2(Aspect,1.);
#ifdef MIST
    // No movie, blur, colour copy or depth read on entry and defeat.
    frag=pixelMist(p,Reveal<0.?clamp(Age/.82,0.,1.):1.-Reveal,Age);
#else
    vec2 oldUV=uv;
#ifdef RETURN
    if (Reveal<0.) {
        vec4 cloud=pixelMist(p,clamp(Age/2.16,0.,1.),Age);
        frag=mix(cloud,vec4(nightSea(p,Age),1.),smoothstep(2.16,2.86,Age));
        return;
    }
    vec3 base=nightSea(p,Age);
    float t=smoothstep(0.,1.,Reveal);
#else
    // In the fixed orthographic view, a point anywhere on the same ray maps to
    // the same old texel. Translate and zoom from the landing anchor, not the
    // moving player. Ease the last few texels back into frame at the trailing
    // border. Exposing an uncovered strip here shows the new floor ahead of
    // the wave, and ordinary clamp-to-edge smears single texels into streaks.
    vec3 ray=relativeAt(ToClip,ToEye,uv,.5);
    vec4 h=ToSource*vec4(ray-FromEye,1.);
    vec2 shift=h.xy/max(h.w,.000001)*.5+.5-uv;
    vec2 margin=mix(uv,1.-uv,step(vec2(0.),shift));
    oldUV=uv+shift*smoothstep(vec2(0.),max(2.05*abs(shift),vec2(.00001)),margin);
    vec3 base=texture(Before,oldUV).rgb;
    float t=clamp(Reveal,0.,1.);
#endif
    if (t>=1.) {frag=vec4(0.);return;}
#ifdef RETURN
    float radius=mix(-.86,Reach+1.45,t*(.66+.34*t));
    float delta=waveField(p,oldUV)-radius;
    float alpha=smoothstep(-.38,.38,delta);
    float glow=exp(-abs(delta)*2.7);
    float spark=1.-smoothstep(.028,.125,abs(delta));
    float trail=exp(-abs(delta+.63)*15.)*.33;
    float gate=smoothstep(0.,.068,t)*(1.-smoothstep(.91,1.,t));
    vec3 edge=((.49*glow+trail)*Tint+spark*vec3(1.,.88,.64)*.78)*gate;
    frag=vec4(base*alpha+edge,alpha);
#else
    // The terrain matte tracks the projected circle even without either depth
    // attachment. Depth may curve it slightly over a building, never push the
    // reveal off screen. The bright crest is drawn once, after water and FX.
    float planar=length((uv-Wake.xy)*vec2(Aspect,1./Wake.z))*Span;
    float warp=DepthMask==0?0.:clamp(waveField(p,oldUV)-planar,-.40,.40);
    float delta=planar+warp-Radius;
    float alpha=smoothstep(-.45,.45,delta);
    vec3 foam=vec3(.09,.33,.39)*exp(-abs(delta)*1.6);
    frag=vec4(base*alpha+foam,alpha);
#endif
#endif
}
