#version 150
uniform mat4 MVP;
uniform vec3 Camera;
in vec3 Position;
in vec4 Colour;
in float Kind;
out vec3 world;
out vec4 tint;
flat out int mode;
void main(){
    world = Position-vec3(.5,80.,.5);
    mode = int(Kind+.5);
    tint = Colour;
    gl_Position = MVP*vec4(Position-Camera,1.);
}
