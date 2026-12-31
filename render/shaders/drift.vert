#version 150
uniform mat4 Camera;
uniform vec3 Base;
uniform vec4 Items[128];
flat out int kind;
out vec2 uv;
flat out vec3 state;
const vec2 quad[6]=vec2[6](vec2(-1,-1),vec2(-1,1),vec2(1,1),vec2(-1,-1),vec2(1,1),vec2(1,-1));
void main(){
    int item=2*(gl_VertexID/6);
    vec4 point=Items[item], f=Items[item+1];
    uv=quad[gl_VertexID%6];
    kind=int(f.x+.5);
    state=f.yzw;
    vec3 right=vec3(.7071,0.,-.7071),up=vec3(-.43534,.78801,-.43534);
    vec2 q=uv;
    if(kind<=1){
        // The plane rolls during free fall, then settles flat against the water.
        float spin=f.z;
        float roll=mix(.25+.75*abs(cos(spin*1.6)),1.,f.w);
        q=mat2(cos(spin),sin(spin),-sin(spin),cos(spin))*vec2(q.x*roll,q.y);
        up=mix(up,vec3(-.7071,0.,-.7071),f.w);
    }else if(kind==4){q.x=q.x*.13-.31*q.y;q.y*=1.65;}
    gl_Position=Camera*vec4(Base+point.xyz+(right*q.x+up*q.y)*point.w,1.);
}
