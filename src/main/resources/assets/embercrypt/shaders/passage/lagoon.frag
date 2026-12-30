#version 150
uniform sampler2D Mirror;
uniform float Time;
uniform float Strength;
in vec2 water;
out vec4 color;
float hash(vec2 p){
    vec3 a=fract(p.xyx*vec3(.1031,.11369,.13787));
    a+=dot(a,a.yzx+19.19);
    return fract((a.x+a.y)*a.z);
}
void main(){
    vec2 pixel=vec2(textureSize(Mirror,0));
    vec2 uv=.5+water/128.;
    // Only the colour moves. Never refract the shoreline mask onto a dry tile.
    vec4 still=texelFetch(Mirror,ivec2(uv*pixel),0);
    if(still.a==0.)discard;

    // Fixed world-space facets, offset in the direction of the reflected rays.
    // All speeds complete whole cycles in 128 seconds, including at clock wrap.
    const float tau=6.2831853;
    float t=Time*(tau/128.);
    vec2 p=vec2(water.x-water.y,water.x+water.y)*.70710678;
    vec2 facet=floor(p*vec2(1.55,8.));
    float n=hash(facet);
    float slow=sin(facet.y*.91+facet.x*.48+24.*t);
    float crest=sin(facet.y*2.33-facet.x*.27-43.*t+n*2.5);
    float wave=(n-.5)*.52+slow*.085+crest*.115;
    vec2 shifted=uv+(vec2(wave)+vec2(1.,-1.)*(.048*slow))/128.;
    vec4 ref=texture(Mirror,shifted);
    if(ref.a<.12)ref=still;

    // Elongate only the bright parts of the reflection, leaving silhouettes legible.
    vec2 stepUV=vec2(.47/128.);
    vec4 a=texture(Mirror,shifted-stepUV);
    vec4 b=texture(Mirror,shifted+stepUV);
    vec3 trail=a.rgb*smoothstep(.69,.97,a.a)+b.rgb*smoothstep(.69,.97,b.a);
    float hot=smoothstep(.69,.96,ref.a);
    float flicker=.91+.13*crest+.11*slow;
    float glint=smoothstep(.76,.995,n)*smoothstep(.86,1.,crest)*(.5+.5*slow);
    vec3 tint=ref.rgb*vec3(.85,.98,1.)*flicker;
    tint+=trail*(.12+.06*slow)+glint*vec3(.21,.51,.62);
    tint=mix(tint,ref.rgb*1.08,hot*.62);
    float opacity=.19+.39*ref.a+hot*.19+.1*glint;
    color=vec4(tint,min(.92,opacity*Strength));
}
