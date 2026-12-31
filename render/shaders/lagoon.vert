#version 150
// Each 16-wide chunk strip stores x, z, vertical mesh offset and clipped depth.
// The reflection lookup stays anchored to local x/z throughout a rise or fall.
uniform mat4 Camera;
uniform vec3 Base;
uniform float DepthBias;
uniform vec4 Tiles[96];
uniform int LightCount;
uniform vec4 Sources[3];
out vec2 water;
flat out int nearby;
flat out int hitMask;
uniform int HitCount;
uniform vec4 Impacts[8];
const vec2 corners[6]=vec2[6](vec2(0,0),vec2(0,1),vec2(1,1),vec2(1,1),vec2(1,0),vec2(0,0));
void main(){
    vec4 tile=Tiles[gl_VertexID/6];
    vec2 extent=vec2(16.,tile.w);
    water=tile.xy+extent*corners[gl_VertexID%6];
    hitMask=0;
    for(int i=0;i<HitCount;i++){
        vec2 p=Impacts[i].xy;
        vec2 diff=p-clamp(p,tile.xy,tile.xy+extent);
        if(dot(diff,diff)<1.45)hitMask|=1<<i;
    }
    nearby=0;
    for(int i=0;i<LightCount;i++){
        vec2 point=Sources[i].xz;
        vec2 delta=point-clamp(point,tile.xy,tile.xy+extent);
        float h=Sources[i].y+.111111-tile.z;
        if(dot(delta,delta)+h*h<Sources[i].w*Sources[i].w)nearby|=1<<i;
    }
    gl_Position=Camera*vec4(Base+vec3(water.x,tile.z,water.y),1.);
    gl_Position.z-=DepthBias*gl_Position.w;
}
