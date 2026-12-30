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

    // Two travelling wave trains warp the cached orthographic mirror.
    // Periods meet at the 128 s clock wrap, even for the fine surface facets.
    float t=Time*(6.2831853/128.);
    vec2 p=vec2(water.x-water.y,water.x+water.y)*.70710678;
    vec2 facet=floor(p*vec2(1.85,10.));
    float n=hash(facet);
    float swell=sin(dot(p,vec2(.63,3.05))-t*29.);
    float ripple=sin(dot(p,vec2(-1.27,8.24))+t*57.+swell*.92);
    float fine=sin(facet.y*1.46+facet.x*.49-t*82.+n);
    float wave=.163*swell+.083*ripple+.032*fine;
    vec2 shifted=uv+(vec2(wave)+vec2(1.,-1.)*(.061*ripple+.033*fine))/128.;
    vec4 ref=texture(Mirror,shifted);
    if(ref.a<.12)ref=still;
    float shadow=mod(floor(still.b*255.+.5),2.);
    float crest=smoothstep(.68,.98,ripple*.64+swell*.36);
    float spark=crest*smoothstep(.15,.92,n)*(.66+.34*fine);
    vec2 stepUV=vec2(.42/128.);
    vec4 a=texture(Mirror,shifted-stepUV);
    vec4 b=texture(Mirror,shifted+stepUV);
    vec3 trail=a.rgb*smoothstep(.69,.97,a.a)+b.rgb*smoothstep(.69,.97,b.a);
    float hot=smoothstep(.69,.96,ref.a);
    vec3 tint=ref.rgb*vec3(.86,1.,1.09)*(.94+.10*ripple+.08*fine);
    tint=mix(tint,ref.rgb*1.08,hot*.68)+trail*(.08+.046*ripple);
    tint*=1.-shadow*.59*(1.-hot);
    tint+=(vec3(.012,.054,.077)*(.74+.26*swell)+vec3(.39,.81,.96)*spark)*(1.-shadow*.89);
    float opacity=.33+.39*ref.a+hot*.15+.12*shadow+.14*spark;
    color=vec4(tint,min(.95,opacity*Strength));
}
