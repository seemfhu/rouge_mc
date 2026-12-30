#version 150
// Each entry covers a contiguous strip of walkable floor at exactly one height.
// Keep every coordinate relative to the cast, including in late expeditions.
uniform mat4 Camera;
uniform vec3 Base;
uniform vec4 Tiles[96];
out vec2 delta;
const vec2 quad[6] = vec2[6](
    vec2(0,0), vec2(0,1), vec2(1,1),
    vec2(1,1), vec2(1,0), vec2(0,0)
);
void main() {
    vec4 tile = Tiles[gl_VertexID/6];
    delta = tile.xz + quad[gl_VertexID%6] * vec2(tile.w,1.0);
    gl_Position = Camera * vec4(Base + vec3(delta.x,tile.y,delta.y),1.0);
}
