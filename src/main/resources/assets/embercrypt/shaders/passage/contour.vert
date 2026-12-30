#version 150
uniform vec4 Rect;
uniform vec4 View;
out vec2 pixel;
const vec2 corners[6]=vec2[6](vec2(0,0),vec2(0,1),vec2(1,1),vec2(1,1),vec2(1,0),vec2(0,0));
void main(){
    vec2 q=corners[gl_VertexID%6];
    gl_Position=vec4(2.*(Rect.xy+q*Rect.zw)/View.xy-1.,0.,1.);
    pixel=q*View.zw;
}
