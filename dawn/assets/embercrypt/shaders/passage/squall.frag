#version 150
uniform vec4 Tempest;

uniform vec4 Glass;
uniform int Refract;
uniform sampler2D Behind;
in vec2 q;
in vec2 tex;
flat in vec3 drop;
out vec4 colour;
void main(){
    float slide=max(0.,drop.y);
    vec2 p=q;
    p.y*=1.-.25*sin(slide*3.14159);
    float d=length(p);
    // The smaller bead catches up to its parent just before the slide.
    if(drop.y>=0.){
        float bead=length(p-vec2(.15,1.60-2.02*smoothstep(.0,.31,slide)))+.59;
        float h=max(0.,.33-abs(d-bead));
        d=min(d,bead)-h*h*.7576;
    }
    float trail=0.;
    if(slide>.01 && q.y>.52){
        float arc=q.x+.13*sin(q.y*1.3+slide*2.);
        trail=(1.-smoothstep(.04,.23,abs(arc)))*(1.-smoothstep(slide*5.,slide*5.+2.,q.y));
    }
    if(d>1.06 && trail<.01)discard;
    vec2 normal=p/max(.01,length(p));
    float rim=smoothstep(.60,.93,d)*(1.-smoothstep(.94,1.06,d));
    float spec=1.-smoothstep(.045,.25,length(p-vec2(-.38,.48)));
    float shine=rim*max(0.,dot(normal,vec2(.42,-.907)));
    float shade=rim*max(0.,dot(normal,vec2(-.42,.907)));
    float inside=1.-smoothstep(.85,1.03,d);
    float mask=drop.z*smoothstep(.56,.74,max(abs(2.*tex.x-1.),abs(2.*tex.y-1.)));
    vec3 c=vec3(.55,.79,.98)*(.25*spec+.54*shine+.054*trail+.022*inside)
        *(1.+Glass.z*1.84);
    float alpha=.31*shade+.20*shine+.11*trail+.08*inside;
    if(Refract!=0 && inside>.01){
        vec2 bend=normal*vec2(1./Glass.w,1.)*drop.x*min(1.,d);
        vec3 wet=textureLod(Behind,tex-.84*bend,0.).rgb;
        c+=.53*inside*wet;
        alpha+=.50*inside;
    }
    colour=vec4(c*mask,alpha*mask)*Tempest.x;
}
