#version 150
flat in int kind;
flat in vec3 state;
in vec2 uv;
out vec4 colour;
void main(){
    float r=dot(uv,uv),a=state.x;
    vec3 rgb;
    if(kind<2){
        // Broad notched petals and pointed leaves with an off-centre vein.
        vec2 p=floor(uv*9.+.5)/9.;
        float edge=abs(p.x+.09*p.y)+.66*p.y*p.y-.48-.13*p.y;
        if(edge>.04 || (kind==0&&p.y>.59+abs(p.x)*1.35))discard;
        vec3 shade=kind==0?vec3(.93,.23,.43):vec3(.35,.50,.09);
        vec3 sun=kind==0?/*petal.tint*/vec3(1.,.86,.89):vec3(.95,.85,.23);
        rgb=mix(shade,sun,.47+.32*p.y+.16*sign(p.x)+.05*cos(state.y));
        if(abs(p.x)<.06 && p.y<.42)rgb+=.12;
    }else if(kind==2){
        rgb=mix(vec3(1.,.59,.14),vec3(1.,1.,.78),1.-smoothstep(.02,.23,r));
        a*=.84*exp(-15.*r)+.36*max(0.,1.-r);
    }else if(kind==5){
        float wing=abs(uv.x);
        float arc=wing*(1.-wing)*.85+wing*.46*sin(state.y);
        a*=(1.-smoothstep(.085,.18,abs(uv.y-arc)))*(1.-smoothstep(.65,1.,wing));
        rgb=mix(vec3(.07,.14,.21),vec3(.95,.89,.76),smoothstep(-.07,.06,uv.y-arc));
    }else if(kind==6){
        float haze=sin(6.*uv.x+state.y*4.+sin(uv.y*4.));
        a*=max(0.,1.-r)*(.74+.25*haze);
        rgb=vec3(1.,.89,.81);
    }else{
        rgb=vec3(.66,.91,1.);
        a*=1.-smoothstep(.12,1.,r);
    }
    if(a<.008)discard;
    colour=vec4(rgb,a);
}
