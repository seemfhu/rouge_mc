#version 150
uniform vec3 Weather;
uniform vec4 Tempest;
in vec2 uv;
in vec2 local;
in float weight;
flat in int kind;
out vec4 colour;
void main(){
    float flash=Weather.z;
    if(kind==0){
        float t=Weather.x*.049087385;
        float bank=sin(dot(local,vec2(.29,-.13))-t*17.);
        float veil=sin(dot(local,vec2(.12,.20))-t*8.+bank);
        float fringe=smoothstep(.06,1.65,dot(uv,uv));
        float cloud=.5+.34*veil+.16*bank;
        float cover=.18+.10*cloud+.17*fringe+.034*Weather.y;
        vec3 shade=vec3(.007,.021,.061)+vec3(.012,.033,.056)*cloud;
        float curtain=smoothstep(.44,1.,cloud)*(.15+.85*fringe);
        vec3 mist=vec3(.021,.046,.075)*curtain;
        vec3 light=vec3(.095,.147,.214)*flash*(.57+.40*cloud);
        colour=weight*vec4(shade*cover+light+mist,cover-.064*flash);
    }else if(kind==2){
        float r=length(uv);
        float phase=local.x;
        float wave=.055+.82*phase;
        float rings=1.-smoothstep(.024,.14,abs(r-wave));
        float inner=1.-smoothstep(.023,.115,abs(r-.46*wave));
        float edge=.65+.35*sin(dot(uv,vec2(8.,-5.))+local.y*6.28);
        float a=weight*(rings*edge+.39*inner*Tempest.y);
        colour=vec4(vec3(.55,.83,1.)*a,a*.63);
    }else if(kind==6){
        // Split parabolic crest on a tiny vertical quad, independent of
        // the flat ring. Use blocky flecks so it reads at a distance.
        float arc=local.x*1.88;
        vec2 q=vec2(abs(uv.x),uv.y);
        vec2 tip=vec2(.08+.76*arc,3.2*arc*(1.-arc));
        tip.y*=uv.x<0.?.66+.31*local.y:.94-.28*local.y;
        vec2 edge=abs(q-tip);
        float fleck=1.-smoothstep(.062,.235,max(edge.x,edge.y));
        float core=(1.-smoothstep(.03,.40,length(q)))*(1.-arc);
        float a=weight*(.92*fleck+.66*core);
        colour=vec4(vec3(.72,.94,1.18)*a,.61*a);
    }else if(kind==5){
        float fan=abs(uv.x)-uv.y*.92;
        float split=sin(27.*atan(uv.y+.001,uv.x)+local.y);
        float spray=(1.-smoothstep(.01,.35,abs(fan)))*(.37+.33*split);
        float core=1.-smoothstep(.01,.48,length(uv));
        float a=weight*(core+spray)*(1.-smoothstep(.18,.87,uv.y));
        colour=vec4(vec3(.71,1.16,1.41)*a,.62*a);
    }else if(kind==3){
        float x=min(1.,abs(uv.x));
        float fog=1.-x;
        float core=1.-smoothstep(.048,.135,x);
        float rim=1.-smoothstep(.14,.215,x);
        float halo=fog*fog*fog;
        if(Tempest.w>1.5){
            core=1.-smoothstep(.012,.17,x);
            rim=0.;
            halo*=1.36;
        }else if(Tempest.w>.5){
            core=1.-smoothstep(.082,.10,x);
            rim=1.-smoothstep(.21,.226,x);
            halo=.10*step(x,.39);
        }
        vec3 c=vec3(.23,.48,1.04)*halo+vec3(.31,.48,.83)*rim+vec3(1.42,1.54,1.71)*core;
        colour=vec4(weight*c,weight*(core*.49+rim*.16+halo*.19));
    }else if(kind==7){
        float d=abs(uv.x);
        float facets=.33+.67*smoothstep(-.26,.45,sin(local.x*4.1+local.y+Weather.x*18.));
        float a=weight*facets*(1.-smoothstep(.06,.95,d));
        colour=vec4(vec3(.60,.81,1.18)*a,.17*a);
    }else{
        float alpha=weight*(1.-smoothstep(.05,1.,abs(uv.x)))*(1.-uv.y*.87);
        if(kind==4)alpha*=.32*smoothstep(.0,.26,uv.y);
        vec3 glow=mix(vec3(.64,.86,1.11),vec3(1.07,1.24,1.33),flash);
        colour=vec4(glow*alpha,alpha);
    }
}
