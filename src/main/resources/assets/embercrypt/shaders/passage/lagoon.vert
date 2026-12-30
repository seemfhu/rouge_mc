#version 150
// One quad per currently renderable chunk, relative to the court.
uniform mat4 Camera;
uniform vec3 Base;
uniform vec4 Tiles[96];
out vec2 water;
const vec2 corners[6]=vec2[6](vec2(0,0),vec2(0,1),vec2(1,1),vec2(1,1),vec2(1,0),vec2(0,0));
void main(){
    vec4 tile=Tiles[gl_VertexID/6];
    water=tile.xy+tile.zw*corners[gl_VertexID%6];
    gl_Position=Camera*vec4(Base+vec3(water.x,0.,water.y),1.);
}
