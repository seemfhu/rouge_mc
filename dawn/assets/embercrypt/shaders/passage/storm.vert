#version 150
uniform mat4 Camera;
uniform vec3 Base;     // StormCourt node 6 relative to the camera
uniform vec3 Weather;  // wrapped seconds, gust, flash
uniform vec4 Tempest;  // rain, pooled water, clearing, lightning profile
uniform float StrikeClock; // accelerated on later Boss stages
uniform vec3 Grid;
uniform int Columns;
uniform int Rows;
uniform int Layer;
out vec2 uv;
out vec2 local;
out float weight;
flat out int kind;
const vec2 Q[6]=vec2[6](vec2(-1,0),vec2(-1,1),vec2(1,1),vec2(-1,0),vec2(1,1),vec2(1,0));
// Shared with Squall and Lagoon. All eight anchor points are offshore.
const vec2 SEA[8]=vec2[8](vec2(11.,39.),vec2(26.,8.),vec2(9.,26.),vec2(-25.,-5.),
                          vec2(26.,-6.),vec2(-9.,26.),vec2(22.,19.),vec2(18.,-24.));
const float K=.70710678;
vec3 hash3(vec2 p){
    vec3 a=fract(p.xyx*vec3(.1031,.11369,.13787));
    a+=dot(a,a.yzx+19.19);
    return fract((a.xxy+a.yzz)*a.zyx);
}
vec2 world(vec2 p){return vec2(p.x+p.y,p.y-p.x)*K;}
vec4 projectPoint(vec2 xz,float h){return Camera*vec4(Base+vec3(xz.x,h,xz.y),1.);}
float readable(vec2 pos){return .29+.71*smoothstep(.018,.31,dot(pos,pos));}

// Offset the knots both across and into the view. Coarse, snapped bends
// give the channel a voxel silhouette. The optional soft profile is curved.
vec3 trunk(float n,float slot) {
    vec2 r=hash3(vec2(n,slot+8.)).xy-.5;
    vec2 p=vec2(1.32*sin(.65*n+slot)+.78*sin(.37*n+2.*slot),.24*cos(n*.67+slot));
    if(Tempest.w>1.5)p+=.33*r;
    else p=floor(4.*(p+vec2(2.54,.86)*r)+.5)*.25;
    // Far foreground strikes still need to exit the top of a zoomed-out view.
    float tip=max(n-12.,0.);
    return vec3(p*min(n,1.)*(1.+.37*tip),n*2.05+2.8*tip*tip);
}
vec3 forkPoint(float branch,float n,float slot){
    float side=mod(branch+slot,2.)<1.?1.:-1.;
    vec2 salt=hash3(vec2(n,slot+branch)).xy-.5;
    vec3 root=trunk(4.+3.*branch,slot);
    vec2 stepXZ=vec2(side*(.49*n+.37*sin(n*.92)),.13*n);
    if(Tempest.w<1.5)stepXZ+=salt*vec2(.94,.34);
    return root+vec3(min(n,1.)*stepXZ,-.58*n);
}
// Exactly 97 quads: 16 main segments, 40 branches, 24 forks, 16 glints,
// one impact crown. Keep the original draw count, sound clock and depth test.
void bolt(int id){
    if(Tempest.z>.001||Weather.z<=.0)return;
    float clock=StrikeClock==0.?Weather.x:StrikeClock;
    float slot=mod(floor(clock/16.),8.);
    float age=mod(clock,16.)-3.25-1.28*sin(slot*2.35619449);
    float life=(1.-smoothstep(.07,.78,age))*(.70+.30*exp(-38.*abs(age-.15)));
    vec2 hit=SEA[int(slot)];
    if(id==96){
        vec2 xz=hit+world(vec2(uv.x*1.66,0.));
        gl_Position=projectPoint(xz,uv.y*2.25-.08);
        local=vec2(age,slot);
        weight=Tempest.x*smoothstep(-.015,.04,age)*(1.-smoothstep(.10,.46,age));
        kind=5;
        return;
    }
    if(id>=80){
        // Only the nearest part of the angular channel reflects as a shape.
        // The long diffuse reflection already runs on the Lagoon water mesh.
        float n=float(id-80)+uv.y;
        vec3 p=trunk(floor(n*.25),slot);
        vec3 next=trunk(floor(n*.25)+1.,slot);
        p=mix(p,next,fract(n*.25));
        p.x+=.22*sin(Weather.x*18.+n*1.27+slot);
        vec2 xz=hit+world(vec2(p.x+uv.x*.53,p.y+p.z*1.28));
        gl_Position=projectPoint(xz,-.092);
        weight=Tempest.x*life*smoothstep(-.015,.04,age)*(.67-.037*n);
        local=vec2(n,slot);
        kind=7;
        return;
    }
    float width=.95;
    vec3 p;
    if(id<16){
        p=trunk(float(id)+uv.y,slot);
    }else if(id<56){
        float branch=float((id-16)/10);
        float n=float((id-16)%10)+uv.y;
        p=forkPoint(branch,n,slot);
        life*=.83*(1.-smoothstep(6.,10.,n));
        width=.54-.031*n;
    }else{
        float branch=float((id-56)/6);
        float n=float((id-56)%6)+uv.y;
        vec3 root=forkPoint(branch,4.,slot);
        float side=mod(branch+slot,2.)<1.?-1.:1.;
        float bend=hash3(vec2(n,branch+19.)).x-.5;
        p=root+vec3(side*(.23*n+bend*min(n,1.)*.54),-.09*n,-.51*n);
        life*=.64*(1.-smoothstep(2.,6.,n));
        width=.29-.03*n;
    }
    float flicker=smoothstep(-.13,.01,age+.13*p.z/33.);
    gl_Position=projectPoint(hit+world(p.xy+vec2(width*uv.x,0.)),p.z-.09);
    local=vec2(p.x,p.z);
    weight=Tempest.x*life*flicker*readable(gl_Position.xy);
    kind=3;
}
void main(){
    uv=vec2(0.);
    local=vec2(0.);
    weight=0.;
    kind=Layer;
    gl_Position=vec4(2.,2.,2.,1.);
    if(Tempest.x<=.001||Tempest.z>=.999)return;
    vec2 focus=vec2(Grid.x-Grid.y,Grid.x+Grid.y)*K;
    if(Layer==0){
        uv=vec2(gl_VertexID==1?3.:-1.,gl_VertexID==2?3.:-1.);
        local=focus+uv*vec2(float(Columns)*.5,-float(Rows)*.5)*Grid.z;
        gl_Position=vec4(uv,1.,1.);
        weight=Tempest.x;
        return;
    }
    int id=gl_VertexID/6;
    uv=Q[gl_VertexID%6];
    if(Layer==3){bolt(id);return;}
    // Absolute cells make the field stable under camera pans. An integral
    // number of cycles in 128 s avoids a discontinuity when the clock wraps.
    vec2 cell=floor((focus+vec2(.4,5.))/Grid.z)
            +vec2(id%Columns-Columns/2,id/Columns-Rows/2);
    vec3 key=hash3(cell+17.27);
    float cycles=126.+floor(68.*key.x);
    float now=Weather.x*(cycles/128.)+key.y;
    float age=fract(now);
    vec3 salt=hash3(cell+mod(floor(now),cycles)*7.33);
    float rain=Tempest.x*smoothstep(.0,.12,.34+.78*Tempest.x-key.z);
    if(rain<.001)return;
    vec2 p=(cell+salt.xy)*Grid.z;
    vec2 landing=world(p);
    vec2 d=abs(landing-.5);
    bool court=max(d.x,d.y)<22.12 && d.x+d.y<35.20;
    bool quay=d.x<3.05 && landing.y>21.9 && landing.y<42.;
    bool entry=max(d.x,abs(landing.y-41.5))<8.24;
    bool onStone=court||quay||entry;
    float bottom=onStone?1.018:-.099;
    float fall=.68+.043*salt.z;
    float phase=(age-fall)/(1.-fall);
    if(phase>=0.){
        // One drop, one impact. Layer 1 switches from the streak to a small
        // vertical splash. Layer 2 adds a horizontal ring on the same cell.
        if(!onStone)return; // Foam and ocean rings are provided by Lagoon.
        local=vec2(phase,key.y);
        if(Layer==1){
            if(phase>.53)return;
            kind=6;
            float r=.11+.13*salt.z;
            vec2 xz=landing+world(vec2(uv.x*r,0.));
            gl_Position=projectPoint(xz,bottom+uv.y*r*1.15);
            weight=rain*(1.-smoothstep(.05,.53,phase))*(.48+.24*salt.z);
        }else{
            vec2 q=vec2(uv.x,uv.y*2.-1.);
            vec2 xz=landing+world(q)*(.17+.13*salt.z+.16*Tempest.y);
            gl_Position=projectPoint(xz,bottom);
            uv=q;
            weight=rain*(.33+.43*Tempest.y)*(1.-phase);
        }
        weight*=readable(gl_Position.xy);
        return;
    }
    float wind=Weather.y;
    float width=.015+.025*salt.z;
    float trail=.32+.59*salt.z+.19*wind;
    float h=9.6*(1.-age/fall);
    if(Layer==2){
        // Rare soft highlights from high drops, never uniform screen lines.
        if(key.x>.056||h<2.)return;
        kind=4;
        rain*=smoothstep(2.,4.5,h);
        width*=2.64;
        trail*=1.28;
    }
    h+=uv.y*min(trail,3.*h);
    p+=vec2(uv.x*width,0.)+h*vec2(-.012-.069*wind+.023*(salt.x-.5),.035);
    gl_Position=projectPoint(world(p),bottom+h);
    weight=rain*smoothstep(.0,.09,age)*(.29+.37*salt.z)*readable(gl_Position.xy);
}
