#version 150
uniform sampler2D Front;
uniform vec4 View;
in vec2 pixel;
out vec4 colour;
const ivec2 step8[8]=ivec2[8](
    ivec2(1,0),ivec2(0,1),ivec2(-1,0),ivec2(0,-1),
    ivec2(1,1),ivec2(-1,1),ivec2(-1,-1),ivec2(1,-1));
float emptyAt(ivec2 p){
    if(any(lessThan(p,ivec2(0)))||any(greaterThanEqual(p,ivec2(View.zw))))return 1.;
    return step(1.,texelFetch(Front,p,0).r);
}
void main(){
    ivec2 p=ivec2(pixel);
    float d=texelFetch(Front,p,0).r;
    if(d>=1.)discard;
    // Extract the full silhouette BEFORE the main depth test. This never
    // invents an outline along the top of a wall or between overlapping limbs.
    float rim=0.;
    for(int i=0;i<8;i++)rim+=emptyAt(p+step8[i]);
    float alpha=min(.98,rim*.44);
    if(View.w>=90. && alpha<.98){
        for(int i=0;i<4;i++)alpha=max(alpha,.64*emptyAt(p+step8[i]*2));
    }
    if(alpha<.01)discard;
    // GREATER on the main target accepts only fragments behind an occluder.
    // A small bias rejects near equality against the visible skin itself.
    gl_FragDepth=max(0.,d-.00016);
    colour=vec4(vec3(.40,.99,.94)*alpha,alpha);
}
