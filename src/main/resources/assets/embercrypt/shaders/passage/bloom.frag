#version 150
uniform sampler2D Source;
uniform int Pass;
uniform float Gain;
in vec2 uv;
out vec4 color;

float peak(vec3 c){return max(max(c.r,c.g),c.b);}

// Soft knee. Retain the hue of saturated spell cores and sea lanterns.
// Pale, low-contrast paths have to be brighter to contribute.
vec3 lamp(vec3 c){
    float hi=peak(c), chroma=hi-min(min(c.r,c.g),c.b);
    float tint=smoothstep(.035,.34,chroma);
    float hot=smoothstep(.83-.11*tint,.986-.035*tint,hi);
    float energy=dot(c,vec3(.26,.53,.21));
    float bright=hot*mix(.38,1.,smoothstep(.34,.88,energy));
    vec3 hue=max(vec3(0.),c-1.35*(vec3(hi)-c));
    // Give near-white cores a little of their source tint in the penumbra.
    float warmth=smoothstep(-.06,.08,c.r-c.b);
    vec3 fringe=mix(vec3(.44,.91,1.),vec3(1.,.76,.32),warmth);
    hue*=mix(fringe,vec3(1.),tint);
    return hue*bright;
}

vec3 box(ivec2 size){
    ivec2 p=ivec2(gl_FragCoord.xy)*2;
    ivec2 q=min(p+ivec2(1),size-ivec2(1));
    return .25*(lamp(texelFetch(Source,p,0).rgb)+lamp(texelFetch(Source,q,0).rgb)
               +lamp(texelFetch(Source,ivec2(p.x,q.y),0).rgb)+lamp(texelFetch(Source,ivec2(q.x,p.y),0).rgb));
}

vec3 tap(vec2 d){return texture(Source,uv+d).rgb;}
vec3 soft(vec2 d){
    return .125*(4.*tap(vec2(0.))+tap(d)+tap(-d)+tap(vec2(d.x,-d.y))+tap(vec2(-d.x,d.y)));
}
vec3 spread(vec2 d){
    vec2 x=vec2(d.x,0.),y=vec2(0.,d.y);
    return (tap(2.*x)+tap(-2.*x)+tap(2.*y)+tap(-2.*y)
        +2.*(tap(x+y)+tap(x-y)+tap(y-x)+tap(-x-y)))/12.;
}

void main(){
    ivec2 size=textureSize(Source,0);
    vec2 stepUV=1./vec2(size);
    vec3 c;
    if(Pass==0)c=box(size);
    else if(Pass==1)c=soft(stepUV);
    else if(Pass==2)c=1.01*spread(stepUV*1.12);
    else if(Pass==3){
        c=spread(stepUV*.85);
        // A short horizontal glint, confined to the innermost halo.
        vec2 x=vec2(stepUV.x*2.3,0.);
        c+=.14*(tap(x)+tap(-x))+.07*(tap(2.*x)+tap(-2.*x));
    }else{
        vec3 halo=tap(vec2(0.));
        c=Gain*.56*halo/(1.+1.05*peak(halo));
    }
    color=vec4(c,1.);
}
