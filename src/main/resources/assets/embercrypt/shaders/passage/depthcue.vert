#version 150
uniform mat4 Camera;
uniform vec3 Base;
uniform vec3 Feet;
uniform int Kind;
uniform vec4 Tiles[96];
uniform int LightCount;
uniform vec4 Sources[8];
out vec3 local;
flat out vec3 normal;
flat out int mask;
const vec2 corners[6]=vec2[6](vec2(0,0),vec2(0,1),vec2(1,1),vec2(1,1),vec2(1,0),vec2(0,0));
void main(){
    vec2 q=corners[gl_VertexID%6];
    vec3 pos;
    mask=0;
    normal=vec3(0.,1.,0.);
    if(Kind!=1){
        vec4 r=Tiles[gl_VertexID/6];
        vec3 extent=vec3(r.w,0.,1.);
        if(Kind==3){
            normal=r.w>0.?vec3(1.,0.,0.):vec3(0.,0.,1.);
            extent=vec3(max(-r.w,0.),1.,max(r.w,0.));
            local=r.xyz+extent*q.xyx;
            // Water is still transparent at this stage. Stop at its surface.
            local.y=max(-1./9.+.00075,local.y);
        }else local=r.xyz+extent*q.xxy;
        pos=local;
        // Cull whole strips before evaluating any spell in the fragment stage.
        for(int i=0;i<LightCount;++i){
            vec3 v=Sources[i].xyz-r.xyz;
            vec3 d=v-clamp(v,vec3(0.),extent);
            if(dot(v,normal)>-.20 && dot(d,d)<Sources[i].w*Sources[i].w)
                mask|=(1<<i);
        }
    }else{
        // A small world-space locator, clipped against the actual terrain
        // using GREATER. Shift along the sight line, never in screen space.
        local=vec3((q.x-.5)*1.44,q.y*2.32-.22,0.);
        vec3 right=vec3(.70710678,0.,-.70710678);
        vec3 toEye=vec3(.55720775,.61566147,.55720775);
        pos=Feet+right*local.x+vec3(0.,local.y,0.)+toEye*.54;
    }
    gl_Position=Camera*vec4(Base+pos,1.);
    // Bias depth only. A normal offset would also shift the silhouette and
    // leave a line of light floating over the adjacent water or sky.
    if(Kind!=1)gl_Position.z-=.00001*gl_Position.w;
}
