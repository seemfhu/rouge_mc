#version 150
uniform vec3 Weather;
in vec2 uv;
in vec2 local;
in float weight;
flat in int kind;
out vec4 colour;
void main(){
    float flash=Weather.z;
    if(kind==0){
        // Mist and travelling belts of rain, depth-tested against the world.
        float t=Weather.x*.049087385;
        float bank=sin(dot(local,vec2(.29,-.13))-t*17.);
        float veil=sin(dot(local,vec2(.12,.20))-t*8.+bank);
        float fringe=smoothstep(.06,1.65,dot(uv,uv));
        float cloud=.5+.34*veil+.16*bank;
        float cover=.17+.11*cloud+.155*fringe+.037*Weather.y;
        vec3 shade=vec3(.008,.036,.092)+vec3(.014,.048,.078)*cloud;
        float curtain=smoothstep(.44,1.,cloud)*(.15+.85*fringe);
        float silk=sin(dot(local,vec2(5.31,-1.69))+t*73.+bank);
        vec3 mist=vec3(.031,.073,.098)*curtain*(.75+.25*silk);
        vec3 light=vec3(.105,.173,.229)*flash*(.57+.40*cloud);
        colour=vec4(shade*cover+light+mist,cover-.064*flash);
    }else if(kind==2){
        float r=length(uv);
        float phase=local.x;
        float rings=1.-smoothstep(.021,.18,abs(r-phase*.89));
        float crown=.44+.56*smoothstep(-.5,.7,sin(dot(uv,vec2(21.,-14.))+local.y*6.28));
        float a=weight*(rings*crown+.39*(1.-smoothstep(.04,.44,r)));
        colour=vec4(vec3(.52,.79,.95)*a,a*.68);
    }else if(kind==5){
        float fan=abs(uv.x)-uv.y*.92;
        float split=sin(27.*atan(uv.y,uv.x)+local.y);
        float spray=(1.-smoothstep(.01,.35,abs(fan)))*(.37+.33*split);
        float core=1.-smoothstep(.01,.48,length(uv));
        float a=weight*(core+spray)*(1.-smoothstep(.18,.87,uv.y));
        colour=vec4(vec3(.71,1.16,1.41)*a,.62*a);
    }else if(kind==3){
        float x=abs(uv.x);
        float core=1.-smoothstep(.015,.142,x);
        float glow=pow(1.-x,3.)*.65;
        colour=vec4(weight*(vec3(.25,.64,1.26)*glow+vec3(1.27,1.53,1.76)*core),
                    weight*(core*.55+glow*.24));
    }else{
        float x=abs(uv.x);
        float alpha=weight*(1.-smoothstep(.05,1.,x))*(1.-uv.y*.89);
        if(kind==4)alpha*=.33*smoothstep(.0,.26,uv.y);
        vec3 glow=mix(vec3(.69,.89,1.08),vec3(1.14,1.25,1.34),flash);
        colour=vec4(glow*alpha,alpha);
    }
}
