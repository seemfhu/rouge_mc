#version 150
uniform mat4 Camera;
uniform vec3 Base; // centre of the south-facing gate, relative to camera
uniform vec4 Ferry; // game seconds, next floor 2..5, unfolding, height above deck block
out vec2 p;
flat out vec2 view;
out vec4 data;
flat out int layer;
const float TAU=6.28318530718;
const vec2 Q[6]=vec2[6](vec2(0,0),vec2(1,0),vec2(1,1),
                       vec2(0,0),vec2(1,1),vec2(0,1));
vec2 polar(float a){return vec2(cos(a),sin(a));}
void main(){
    int id=gl_VertexID/6;
    vec2 uv=Q[gl_VertexID%6];
    float t=Ferry.x*TAU/128.;
    float k=Ferry.z;
    view=clamp((Camera*vec4(Base,1.)).xy,vec2(-1.),vec2(1.));
    vec3 pos;
    p=2.*uv-1.;
    data=vec4(0.);
    if(id==0){
        // A fitted dark bronze backplate over the original 5 x 5 mosaic.
        layer=0;
        pos=vec3(p*2.51,0.);
    }else if(id==1){
        // Lead-in rune on the actual deck. Fleets have a higher lintel.
        layer=1;
        pos=vec3(p.x*1.54,1.024-Ferry.w,.05+uv.y*4.64);
    }else if(id<98){
        // 12 segmented ingots. Each uses six side quads then two front
        // facets, extruded toward the viewer so it casts a real profile.
        int i=id-2;
        bool face=i>=72;
        int link=face?(i-72)/2:i/6;
        int part=face?(i-72)%2:i%6;
        float n=float(link);
        float a=n*TAU/12.;
        float pulse=sin(17.*t+7.*a);
        float salt=fract(n*.618034+.31);
        float seat=smoothstep(.035+.21*salt,.62+.11*salt,k);
        float drift=1.-seat;
        float angle=a+drift*(.058*sin(12.*t+3.*a)+.11*(salt-.5));
        float radius=2.07+drift*(.32*(salt-.36)+.11*pulse);
        float arc=.481-drift*(.074+.16*salt);
        float az=uv.x;
        float w=uv.y;
        float z=1.;
        if(face)az=.5*(az+float(part));
        else if(part<4){
            az=.5*(az+float(part%2));
            w=float(part/2);
            z=uv.y;
        }else{
            az=float(part-4);
            z=uv.x;
        }
        float theta=angle+(az-.5)*arc;
        vec2 ray=polar(theta);
        float broad=mod(n,3.)<1.?.62:.48;
        float depth=.25+.07*salt+drift*(.19+.1*pulse);
        vec2 xy=ray*(radius+broad*(w-.5));
        pos=vec3(xy,.016+depth*z);
        layer=face?3:2;
        vec2 normal=part<4 ? ray*(w*2.-1.) : vec2(-ray.y,ray.x)*(az*2.-1.);
        float light=clamp(.53+dot(normal,vec2(.25,.32)),.14,.96);
        p=vec2(az,w)*2.-1.;
        data=vec4(n,face?.76+.24*ray.y:light,z,seat);
    }else{
        // Droplets rise in front of the aperture, and follow the world
        // camera with their own small depth offsets. No particle entities.
        layer=4;
        float n=float(id-98);
        float salt=fract(n*.618034+.183);
        float h=fract(Ferry.x/128.*(26.+floor(67.*salt))+n*.382);
        float life=smoothstep(.0,.14,h)*(1.-smoothstep(.72,1.,h));
        float u=fract(n*.4567+.118)*2.-1.;
        float x=sign(u)*(.49+1.74*abs(u))+.12*sin(t*30.+n);
        float size=(.024+.029*salt)*(.58+.53*life);
        pos=vec3(x,-2.44+4.97*h,.64+.15*cos(9.*t+n));
        pos.xy+=p*size*vec2(1.,1.76);
        data=vec4(salt,life,h,0.);
    }
    gl_Position=Camera*vec4(Base+pos,1.);
}
