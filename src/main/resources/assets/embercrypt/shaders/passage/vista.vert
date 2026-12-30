#version 150
uniform vec3 Focus; // local camera plane, periodic phase
uniform vec3 View;  // half extent, tier
uniform int Detail;
uniform int Columns;
uniform int CellCount;
out vec2 p;
flat out vec3 rightAxis;
flat out vec3 upAxis;
flat out vec3 toEye;
flat out vec3 ornament; // depth, ring tilt, accent seed

vec3 jitter(vec2 cell){
    vec3 v=fract(cell.xyx*vec3(.1031,.11369,.13787));
    v+=dot(v,v.yzx+19.19);
    return fract((v.xxy+v.yzz)*v.zyx);
}
const vec2 corners[6]=vec2[6](vec2(-1,-1),vec2(-1,1),vec2(1,1),vec2(1,1),vec2(1,-1),vec2(-1,-1));
void main(){
    if(gl_VertexID<3){
        vec2 pos=vec2(gl_VertexID==1?3.:-1.,gl_VertexID==2?3.:-1.);
        p=pos*View.xy;
        rightAxis=upAxis=toEye=ornament=vec3(0.);
        gl_Position=vec4(pos,1.,1.);
        return;
    }
    int id=gl_VertexID-3;
    int n=id/6;
    bool farAway=Detail>1&&n<CellCount;
    n=n%CellCount;
    vec2 camera=Focus.xy*(farAway?.37:.71)+vec2(4.,-3.8);
    vec2 cell=floor((camera-View.xy-12.)/17.)+vec2(n%Columns,n/Columns);
    vec3 seed=jitter(cell+vec2(64.17+View.z,26.5)+(farAway?35.:0.));
    float tick=Focus.z;
    float phase=seed.x*6.283185;
    float wave=sin(tick*9.+phase);
    float yaw=phase+(seed.z>.5?4.:-3.)*tick;
    float tilt=.48+.20*cos(tick*5.+phase);
    float scale=farAway?.31+.39*seed.z:1.08+1.28*seed.z;
    vec2 center=cell*17.+(seed.xy-.5)*6.2+vec2(0.,.47*wave)-camera;
    p=corners[id%6]*(farAway?1.86:2.81);
    // Orthographic basis in the rotating cube's local coordinates.
    rightAxis=vec3(sin(yaw),0.,-cos(yaw));
    toEye=vec3(cos(yaw)*cos(tilt),sin(tilt),sin(yaw)*cos(tilt));
    upAxis=cross(toEye,rightAxis);
    ornament=vec3(farAway?.51:1.,(seed.y-.5)*.78+.06*wave,seed.y);
    gl_Position=vec4((center+p*scale)/View.xy,1.,1.);
}
