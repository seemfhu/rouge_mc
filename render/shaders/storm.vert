#version 150
uniform mat4 Camera;
uniform vec3 Base;
uniform vec3 Weather; // seconds, wind, flash
uniform vec3 Grid;
uniform int Columns;
uniform int Rows;
uniform int Layer;
out vec2 uv;
out vec2 local;
out float weight;
flat out int kind;
const vec2 Q[6]=vec2[6](vec2(-1,0),vec2(-1,1),vec2(1,1),vec2(-1,0),vec2(1,1),vec2(1,0));
const vec2 SEA[8]=vec2[8](vec2(11.,39.),vec2(26.,8.),vec2(9.,26.),vec2(-25.,-5.),
                          vec2(26.,-6.),vec2(-9.,26.),vec2(22.,19.),vec2(18.,-24.));
const float K=.70710678;
vec3 hash3(vec2 p){
    vec3 a=fract(p.xyx*vec3(.1031,.11369,.13787));
    a+=dot(a,a.yzx+19.19);
    return fract((a.xxy+a.yzz)*a.zyx);
}
vec2 world(vec2 p){return vec2(p.x+p.y,p.y-p.x)*K;}
// A connected jagged polyline, parameterised upwards from the water.
// Branches share their root vertex with the trunk. No gameplay lightning.
vec2 trunk(float n,float slot){
    float bend=sin(n*.46+slot)*.65+sin(n*.19+2.*slot)*1.14;
    float spark=hash3(vec2(n,slot+8.)).x-.5;
    return vec2((bend+spark*1.09)*min(1.,n*.33),n*.69);
}
void bolt(int id,float slot){
    float age=mod(Weather.x,16.)-3.25-1.28*sin(slot*2.35619449);
    float life=(1.-smoothstep(.08,.78,age))*(.68+.32*exp(-54.*abs(age-.15)));
    if(id==96){
        // Airborne salt spray directly above the point of contact.
        vec2 hit=SEA[int(slot)];
        vec2 xz=hit+vec2(1.,-1.)*K*uv.x*1.55;
        gl_Position=Camera*vec4(Base+vec3(xz.x,uv.y*2.15-.08,xz.y),1.);
        local=vec2(age,slot);
        weight=smoothstep(-.015,.04,age)*(1.-smoothstep(.10,.46,age));
        kind=5;
        return;
    }
    float branch=id<48?0.:float(1+(id-48)/12);
    float n=(id<48?float(id):float((id-48)%12))+uv.y;
    vec2 point;
    if(branch<.5){
        point=trunk(n,slot);
    }else{
        float root=1.+branch*6.;
        float side=mod(branch+slot,2.)<1.?1.:-1.;
        point=trunk(root,slot)+vec2(side*(n*.35+.43*sin(n*.77)),n*-.315);
        point+=min(n,1.)*(hash3(vec2(n,slot+branch)).yz-.5)*vec2(.72,.56);
        life*=.86*(1.-smoothstep(3.,12.,n));
    }
    float flicker=smoothstep(-.13,.01,age+.13*point.y/33.);
    float width=branch<.5?.78:.36;
    vec2 hit=SEA[int(slot)];
    vec2 xz=hit+vec2(1.,-1.)*K*(point.x+width*uv.x);
    gl_Position=Camera*vec4(Base+vec3(xz.x,point.y-.09,xz.y),1.);
    local=point;
    weight=life*flicker*(.27+.73*smoothstep(.02,.21,dot(gl_Position.xy,gl_Position.xy)));
    kind=3;
}
void main(){
    float slot=mod(floor(Weather.x/16.),8.);
    vec2 focus=vec2(Grid.x-Grid.y,Grid.x+Grid.y)*K;
    local=vec2(0.);
    weight=0.;
    kind=Layer;
    if(Layer==0){
        uv=vec2(gl_VertexID==1?3.:-1.,gl_VertexID==2?3.:-1.);
        local=focus+uv*vec2(float(Columns)*.5,-float(Rows)*.5)*Grid.z;
        gl_Position=vec4(uv,1.,1.);
        return;
    }
    int id=gl_VertexID/6;
    uv=Q[gl_VertexID%6];
    if(Layer==3){bolt(id,slot);return;}
    vec2 cell=floor((focus+vec2(3.,4.))/Grid.z)
            +vec2(id%Columns-Columns/2,id/Columns-Rows/2);
    vec3 key=hash3(cell+17.27);
    float cycles=178.+floor(109.*key.x);
    float now=Weather.x*(cycles/128.)+key.y;
    float age=fract(now);
    vec3 salt=hash3(cell+mod(floor(now),cycles)*7.33);
    vec2 p=(cell+salt.xy)*Grid.z;
    float wind=Weather.y;
    float speed=.27+.35*wind+.12*key.z;
    float lengthY=(.56+1.44*salt.z)*(.82+.48*wind);
    float h=10.*(1.-age)+uv.y*lengthY;
    float width=.019+.024*salt.z;
    if(Layer==2 && key.x<.10){
        // Fast, broad, soft foreground streaks, sparse even on HIGH.
        kind=4;
        width=.069+.09*key.y;
        h=4.+9.*(1.-age)+uv.y*lengthY*1.53;
        p+=vec2(2.7,-.8);
    }else if(Layer==2){
        // 1.0 is the court top plane. Keep splash crowns inside the
        // octagonal slabs. The ocean surface handles its own impacts.
        vec2 landing=world(p+vec2(-1.111*speed,.072));
        vec2 d=abs(landing-.5);
        bool court=max(d.x,d.y)<22.18 && d.x+d.y<35.45;
        bool quay=d.x<3.1 && landing.y>21.9 && landing.y<49.;
        if(age<.80 || !(court||quay)){
            gl_Position=vec4(2.,2.,2.,1.);
            return;
        }
        float phase=(age-.80)*5.;
        vec2 q=vec2(uv.x,uv.y*2.-1.);
        vec2 xz=landing+world(q)*(.17+.13*salt.z);
        gl_Position=Camera*vec4(Base+vec3(xz.x,1.012,xz.y),1.);
        uv=q;
        local=vec2(phase,key.y);
        weight=(.38+.34*wind)*(1.-phase)*(.46+.54*smoothstep(.02,.30,dot(gl_Position.xy,gl_Position.xy)));
        return;
    }
    p.x+=uv.x*width-h*speed;
    p.y+=h*.065;
    vec2 xz=world(p);
    float fade=smoothstep(0.,.12,age)*(1.-smoothstep(.89,1.,age));
    weight=fade*(.28+.34*salt.z)*(.72+.48*wind);
    gl_Position=Camera*vec4(Base+vec3(xz.x,h-.111111,xz.y),1.);
    weight*=.28+.72*smoothstep(.018,.32,dot(gl_Position.xy,gl_Position.xy));
}
