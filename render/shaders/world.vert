#version 150
// Only three invocations. Interpolate a ray for the orthographic camera.
uniform mat4 Camera;
uniform vec3 Base;
out vec3 nearPoint;
out vec3 direction;
void main(){
    vec2 corner=vec2((gl_VertexID<<1)&2,gl_VertexID&2)*2.-1.;
    gl_Position=vec4(corner,0.,1.);
    mat4 unproject=inverse(Camera);
    vec4 a=unproject*vec4(corner,-1.,1.);
    vec4 b=unproject*vec4(corner,1.,1.);
    nearPoint=a.xyz/a.w-Base;
    direction=b.xyz/b.w-a.xyz/a.w;
}
