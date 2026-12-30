#version 150
// Viewport pixel XY, orthographic NDC Z, and skin UV come from PlayerModel.
uniform vec4 Points[96];
uniform vec2 Coords[96];
uniform vec4 Crop;
out vec2 st;
const int vertex[6]=int[6](0,1,2,2,3,0);
void main(){
    int i=(gl_VertexID/6)*4+vertex[gl_VertexID%6];
    vec4 p=Points[i];
    gl_Position=vec4(2.*(p.xy-Crop.xy)/Crop.zw-1.,p.z,1.);
    st=Coords[i];
}
