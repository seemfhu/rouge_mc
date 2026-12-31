#version 150
uniform vec4 Glass; // 128 s time, wind, flash, aspect
out vec2 q;
out vec2 tex;
flat out vec3 drop;
const vec2 Q[6]=vec2[6](vec2(-1,0),vec2(-1,1),vec2(1,1),vec2(-1,0),vec2(1,1),vec2(1,0));
vec3 hash3(vec2 p){
    vec3 a=fract(p.xyx*vec3(.1031,.11369,.13787));
    a+=dot(a,a.yzx+19.19);
    return fract((a.xxy+a.yzz)*a.zyx);
}
void main(){
    int id=gl_VertexID/6;
    vec3 key=hash3(vec2(float(id),8.72));
    float rate=17.+floor(29.*key.z);
    float age=Glass.x*(rate/128.)+key.x;
    vec3 seed=hash3(vec2(float(id),mod(floor(age),rate)+.92));
    float life=fract(age);
    bool big=(id%4)==0;
    float slide=smoothstep(.34,.97,life);
    float side=(id%2)==0?-1.:1.;
    if(big && (id%8)==0)side=1.;
    vec2 centre=vec2(side*(.644+.34*seed.x),seed.y*1.86-.94);
    if(big){
        centre.x+=.017*sin(8.*slide+seed.z*6.)+.036*slide;
        centre.y+=.28-slide*(.33+.41*seed.z);
    }
    if((id%7)==1)centre=vec2(seed.x*1.88-.94,.82+.16*seed.y);
    vec2 unit=vec2(1./Glass.w,1.);
    float size=big?.013+.013*seed.z:.004+.006*seed.z;
    size*=.64+.36*smoothstep(.0,.49,life);
    q=Q[gl_VertexID%6];
    q.x*=1.33;
    q.y=q.y*(big?8.45:2.68)-1.34;
    vec2 point=centre+unit*q*size;
    tex=point*.5+.5;
    gl_Position=vec4(point,0.,1.);
    float fade=smoothstep(.01,.22,life)*(1.-smoothstep(.80,1.,life));
    drop=vec3(size,big?slide:-1.,fade*(.76+.24*Glass.y));
}
