#version 150
in vec3 world;
in vec4 tint;
flat in int mode;
out vec4 pixel;
uniform sampler2D Bake;
uniform vec4 Show;
uniform vec4 Player;
const vec3 amber=vec3(1.,.55,.13);
const vec3 teal=vec3(.23,.92,1.);
float rnd(vec2 a){
    vec3 v=fract(a.xyx*vec3(.1023,.1097,.1179));
    v+=dot(v,v.yzx+21.53);
    return fract((v.x+v.y)*v.z);
}
float glow(float f){return 1./(1.+f*f);}
float stripe(float x,float w){return 1.-smoothstep(w,w+max(.03,fwidth(x)),abs(x));}
float wakes(vec2 q,float t) {
    vec2 key=floor(q), d=fract(q)-.5;
    float f=rnd(key), a=fract(t*1.24+f*8.);
    float gap=length(d+vec2(f-.5,fract(f*7.)-.5)*.19)-a*.36;
    return (1.-smoothstep(0.,.037,abs(gap)))*(1.-a)*(1.-a)*step(.34,f);
}
void main(){
    if(mode==0){pixel=tint;return;}
    if(mode==3){
        // Interpolated distance from beam axis and normalised drop from lamp.
        float m=abs(tint.r),fall=tint.g;
        float beam=(1.-smoothstep(.12,1.,m))*(.9-.67*fall);
        float fleck=.85+.15*sin(world.x*3.+world.z*.62+Show.x*2.);
        pixel=vec4(1.,.54,.17,beam*tint.a*fleck);return;
    }
    if(mode==4){
        float g=max(0.,1.-dot(tint.xy,tint.xy));
        pixel=vec4(mix(amber,teal,tint.b),g*g*g*tint.a);return;
    }
    vec2 p=world.xz;
    float t=Show.x,beat=Show.y,power=Show.z;
    bool water=mode==1;
    float r=length(p);
    vec2 block=floor(p+.5);
    if(!water && dot(block,block)>2352. && !(abs(block.x)<=4. && block.y>=49. && block.y<=71.)) discard;
    float ripple=Show.w>.5?wakes(p*.53,t):0.;
    float w=sin(p.y*4.4+sin(p.x*1.85+t)+t*2.3)*.51+sin(p.y*10.-p.x*1.7-t*2.1)*.29;
    vec2 offset=(water?1.0:.24)*vec2(w*.7,w*1.75+ripple*1.2);
    // One world-space lookup for shadows, broken scenery and lamp reflections.
    vec4 baked=texture(Bake,clamp((p+offset)/160.+.5,vec2(.001),vec2(.999)));
    float veil=1.-smoothstep(72.,80.,max(abs(p.x),abs(p.y)));
    vec3 reflected=(amber*(baked.a*.94+baked.r*.49)+vec3(.19,.33,.44)*baked.b)*power;
    reflected*=veil*(.79+.29*w);
    vec2 lit=vec2(abs(p.x)-20.-6.*sin(.44*beat),p.y+7.-5.*cos(.48*beat));
    float spot=glow(dot(lit,lit)*.011);
    if(water){
        vec3 c=mix(vec3(.008,.024,.064),vec3(.036,.135,.21),glow((r-54.)*.059));
        c+=vec3(.075,.15,.22)*max(.0,w-.32)+reflected;
        c+=vec3(.18,.31,.41)*ripple;
        float foam=glow((r-49.4+w*.13)*2.)*(.22+.33*abs(w));
        c+=vec3(.17,.36,.47)*foam;
        c+=vec3(.012,.021,.035)*(1.+sin(.21*p.x+.29*p.y+t*.42))*veil;
        pixel=vec4(c,1.);return;
    }
    float variation=rnd(block);
    float pulse=pow(.5+.5*cos(beat*6.283185),4.);
    float grooves=sin(r*7.1)*.006;
    vec2 grid=abs(fract(p+.5)-.5);
    float seam=1.-smoothstep(.46,.5,max(grid.x,grid.y));
    vec3 c=(vec3(.047,.113,.182)+vec3(.04,.057,.089)*variation+grooves)*(.55+.45*baked.g);
    c+=vec3(.017,.062,.093)*glow(p.x*.09);
    c+=reflected*.79+vec3(.18,.27,.38)*ripple;
    c+=amber*power*spot*(.22+.08*w);
    float arc=r-fract(beat*.25)*48.;
    c+=amber*power*.061*glow(arc*1.55)*smoothstep(7.,17.,r);
    if(r<6.5)c=vec3(.53,.23,.082)*(.7+.34*power+.22*variation)+reflected*.42;
    if(r<.65)c=vec3(.05,.045,.052);
    c*=.76+.24*seam;
    float rings=stripe(r-6.42,.08)+stripe(r-1.,.055)+stripe(r-44.,.064)+stripe(r-45.75,.083);
    c+=amber*rings*(.27+.44*power);
    c+=amber*(stripe(r-47.3,.18)+.42*glow((r-47.3)*1.94))*(.24+.66*power+power*.24*pulse);
    c+=vec3(.066,.12,.134)*stripe(mod(r+4.,8.)-4.,.022);
    if(p.y>48.5)c+=amber*(stripe(abs(p.x)-3.52,.09)*.92+.08*glow(abs(p.x)-3.4));
    float foot=distance(p,Player.xy-.5);
    vec2 shade=p-(Player.xy-.5)-vec2(0.,.57);
    shade.x+=shade.y*clamp(p.x/43.,-.7,.7);
    c*=1.-.68*glow(5.*shade.x)*glow(1.75*shade.y);
    c+=teal*(.43*glow(foot*1.15)+stripe(foot-1.04,.062));
    c+=teal*(stripe(distance(p,Player.zw)-.66,.035)*.7);
    pixel=vec4(c,.84);
}
