#version 150
// Gates are compacted on the render thread. Two triangles stand on the
// near face, two lie on the sill. All positions are camera-relative.
uniform mat4 Camera;
uniform vec4 Gates[64]; // xyz, signed half-width | height, family, opening, seconds
out vec2 uv;
flat out vec4 state;
flat out float extent;
flat out int ground;
const vec2 CRYSTAL[4]=vec2[4](vec2(0,1),vec2(1,0),vec2(0,-1),vec2(-1,0));
const vec2 Q[6]=vec2[6](vec2(-1,0),vec2(1,0),vec2(1,1),vec2(-1,0),vec2(1,1),vec2(-1,1));
void main(){
    // Boss faces add eight independently suspended, faceted stones.
    int stride=Gates[1].y>1.5?108:12;
    int id=gl_VertexID%stride;
    int at=(gl_VertexID/stride)*2;
    vec4 anchor=Gates[at];
    state=Gates[at+1];
    extent=abs(anchor.w);
    ground=id/6;
    vec3 axis=anchor.w>0.?vec3(1,0,0):vec3(0,0,-1);
    vec3 outward=abs(axis.zyx);
    if(id>=12){
        int shard=(id-12)/12;
        int tri=(id/3)%4;
        int corner=id%3;
        float signX=(shard%2==0)?1.:-1.;
        float rise=state.z;
        float phase=float(shard)*2.34+state.w*(6.283185307/128.)*37.;
        float wave=sin(phase);
        float side=extent*(.57+.16*cos(float(shard)*2.1))+.067*wave;
        float lev=.55+float(shard/2)*.94+.104*wave;
        float scale=(.85+.16*cos(phase))*(1.-smoothstep(.21,.85,rise));
        vec2 unit=corner==0?vec2(0.):CRYSTAL[(tri+corner-1)%4];
        vec2 d=unit*vec2(.344,.57)*scale;
        float angle=.19*wave+signX*(.21+rise*1.21);
        d=mat2(cos(angle),sin(angle),-sin(angle),cos(angle))*d;
        float jump=smoothstep(0.,.73,rise);
        float protrusion=(corner==0?.409:.08)*scale;
        vec3 pos=anchor.xyz+axis*(d.x+signX*(side+jump*.82))+
                 vec3(0,lev+d.y+jump*(.65+wave*.41),0)+outward*(.57+protrusion);
        uv=vec2(corner==1?1.:0.,corner==2?1.:0.);
        ground=tri+2;
        gl_Position=Camera*vec4(pos,1);
        return;
    }
    uv=Q[id%6];
    uv.x*=extent;
    vec3 pos=anchor.xyz+axis*uv.x;
    if(ground==0){
        uv.y*=state.x;
        pos+=vec3(0,uv.y,0)+.505*outward;
    }else{
        uv.y=(uv.y-.5)*3.;
        pos+=vec3(0,.012,0)+uv.y*outward;
    }
    gl_Position=Camera*vec4(pos,1);
}
