#version 150
uniform vec4 Ferry;
in vec2 p;
flat in vec2 view;
in vec4 data;
flat in int layer;
out vec4 result;
const float TAU=6.28318530718;
const vec3 ICE=/*portal.water*/vec3(.18,.89,1.);
const vec3 PEARL=vec3(.93,1.,1.);
const vec3 GOLD=/*portal.gold*/vec3(1.,.665,.224);
const vec3 BRASS=vec3(.645,.337,.121);
const vec3 JADE=vec3(.034,.21,.216);
const vec3 INK=vec3(.014,.031,.072);
float band(float d,float w,float aa){return 1.-smoothstep(w-aa,w+aa,abs(d));}
float cover(float d,float aa){return 1.-smoothstep(-aa,aa,d);}
float box(vec2 q,vec2 s){vec2 h=abs(q)-s;return max(h.x,h.y);}
float ray(vec2 q,vec2 a,vec2 b){
    vec2 v=b-a;
    return length(q-a-v*clamp(dot(q-a,v)/dot(v,v),0.,1.));
}
float hash(vec2 v){
    vec3 a=fract(v.xyx*vec3(.1031,.11369,.13787));
    return fract(dot(a+31.4,a.yzx+.37));
}
float glints(vec2 q,float t,float aa){
    float id=hash(floor(q));
    vec2 v=fract(q)-vec2(.24+.52*id,.24+.52*fract(11.*id));
    float power=.66+.34*sin(19.*t+id*TAU);
    return smoothstep(.61,.97,id)*power*cover(length(v)-.071*power,min(.18,aa));
}

// Four distinct silhouetted destinations. All are analytic layers in a
// single material, never four extra scene cameras or render targets.
vec3 vista(vec2 q,float t,float aa){
    int floorNo=int(Ferry.y+.5);
    float horizon=-.218;
    float water=cover(q.y-horizon,aa);
    float ripple=sin(88.*q.y+3.*sin(8.*q.x-14.*t)+24.*t);
    float shimmer=sin(134.*q.y-3.*q.x-49.*t+1.78*ripple);
    vec2 uv=q;
    uv.y=mix(q.y,2.*horizon-q.y+.012*shimmer,water);
    uv.x+=water*(.023*ripple+.012*shimmer);
    vec2 far=uv-.023*view;
    float x=uv.x-.122*view.x;
    float y=uv.y-horizon;
    float shape=1.;
    float lamps=0.,rim=0.;
    vec3 dusk,zenith;
    vec2 orb;
    if(floorNo==2){
        // White Dyke: two masonry arches with a lit beacon.
        dusk=vec3(1.,.65,.366);zenith=vec3(.195,.408,.63);
        orb=vec2(.249,.127);
        float pier=abs(fract((x+.026)*2.55)-.5);
        shape=max(y-.181,.139-length(vec2(.392*pier,y)));
        shape=min(shape,box(vec2(x+.174,y-.314),vec2(.059-.06*(y-.22),.17)));
        shape=min(shape,box(vec2(x+.174,y-.486),vec2(.082,.052)));
        shape=min(shape,max(abs(x+.174)+y-.624,.54-y));
        lamps=cover(box(vec2(x+.174,y-.493),vec2(.044,.028)),aa);
        rim=band(y-.193,.007,aa);
    }else if(floorNo==3){
        // Fleet: twin sails, forward pennant and the keel.
        dusk=vec3(1.,.433,.136);zenith=vec3(.183,.142,.38);
        orb=vec2(-.245,.145);
        float boat=x-.041;
        shape=max(abs(boat)-.32-.58*y,y-.112+.42*boat*boat);
        shape=min(shape,box(vec2(boat,y-.358),vec2(.011,.342)));
        float sail=max(max(y-.626,.154-y),max(boat+.036,-boat-.294+.48*(y-.154)));
        float jib=max(max(y-.536,.149-y),max(.028-boat,boat-.233+.49*(y-.149)));
        shape=min(shape,min(sail,jib));
        shape=min(shape,max(max(-boat,boat-.166),abs(y-.635)-.045+.25*boat));
        lamps=band(y-.062,.012,aa)*cover(abs(boat)-.267,aa)*step(.47,fract((boat+.06)*17.));
        rim=band(sail,.007,aa)+band(jib,.007,aa);
    }else if(floorNo==4){
        // Blue-hour court: stacked, upswept eaves and lantern windows.
        dusk=vec3(.297,.777,.902);zenith=vec3(.035,.058,.252);
        orb=vec2(.236,.17);
        float tower=x+.088;
        float section=clamp(floor(y/.16),0.,2.);
        float tile=y-.16*section;
        float w=.16-.031*section;
        shape=box(vec2(tower,y-.32),vec2(.014,.32));
        shape=min(shape,max(abs(tower)-w,y-.47));
        float eaves=abs(tower);
        float roof=tile-.125-.49*eaves*eaves;
        shape=min(shape,max(max(abs(roof)-.076+.237*eaves,eaves-w-.084),y-.496));
        lamps=band(tile-.053,.028,aa)*band(fract(19.*tower)-.5,.19,min(.32,aa*19.))
             *cover(eaves-w+.016,aa)*cover(y-.44,aa);
        rim=band(roof,.008,aa)*cover(eaves-w-.08,aa)*cover(y-.493,aa);
        float wall=abs(fract(x*6.)-.5);
        shape=min(shape,y-.07-.03*step(.26,wall));
    }else{
        // Eye of the storm: forks of blue-white lightning behind black spires.
        dusk=vec3(.447,.28,.68);zenith=vec3(.026,.026,.12);
        orb=vec2(-.29,.169);
        float tower=abs(abs(x)-.336);
        shape=max(tower-.096+.139*y,y-.55);
        shape=min(shape,y-.13+.086*cos(x*11.));
        lamps=band(y-.263,.059,aa)*band(tower,.009,aa);
        vec2 l=vec2(x,y);
        float arc=min(ray(l,vec2(.191,.86),vec2(-.052,.498)),ray(l,vec2(-.052,.498),vec2(.044,.509)));
        arc=min(arc,ray(l,vec2(.044,.509),vec2(-.124,.062)));
        arc=min(arc,ray(l,vec2(-.043,.29),vec2(.127,.182)));
        rim=(1.84*band(arc,.01,aa)+.79*exp(-16.*arc))*(.78+.22*sin(t*51.));
    }
    float sun=length(far-orb);
    vec3 c=mix(dusk,zenith,smoothstep(.033,.92,y));
    c+=vec3(1.,.833,.562)*(.43*exp(-6.*sun)+.75*cover(sun-.131,aa));
    float shore=.112+.061*sin(12.*far.x)+.026*sin(26.*far.x+.46);
    c=mix(c,mix(zenith,INK,.44),.68*cover(y-shore,aa));
    c=mix(c,INK,cover(shape,aa));
    c+=vec3(1.,.595,.146)*lamps*1.62;
    c+=(floorNo==5?vec3(.58,.815,1.):GOLD)*rim;
    vec3 surface=c*vec3(.43,.63,.77)+vec3(.017,.065,.091);
    surface+=ICE*(.046+.15*smoothstep(.5,1.,shimmer));
    surface+=GOLD*max(0.,shimmer)*.68*exp(-11.*abs(far.x-orb.x));
    return mix(c,surface,water);
}

void main(){
    float t=Ferry.x*TAU/128.;
    float k=Ferry.z;
    float aa=max(.0008,.64*max(length(dFdx(p)),length(dFdy(p))));
    float opened=smoothstep(.45,.945,k);
    if(layer==0){
        float r=length(p);
        float a=atan(p.y,p.x+.000001);
        vec2 corner=abs(p)-.848;
        float pattern=abs(corner.x)+abs(corner.y);
        vec3 c=mix(INK,JADE,.41+.24*cos(8.*a));
        c+=BRASS*(band(max(abs(p.x),abs(p.y))-.968,.009,aa)+band(pattern-.112,.011,aa));
        c+=GOLD*cover(pattern-.035,aa);
        vec2 q=p-.056*view;
        vec3 closed=vec3(.017,.025,.093)+vec3(.042,.117,.215)*(1.-smoothstep(.11,.71,r));
        float moon=max(length(q)-.235,.216-length(q-vec2(.088,.062)));
        closed+=GOLD*(.24*exp(-14.*abs(moon))+.89*cover(moon,aa));
        closed+=PEARL*.78*glints(q*10.,t,aa*10.);
        c=mix(c,closed,cover(r-.755,aa));
        if(k>.45 && r<.785){
            float breath=sin(7.*a+11.*r-29.*t);
            float foam=sin(43.*r-41.*t+.47*breath);
            vec2 wave=p*(1.+.019*foam+.021*breath);
            float radius=.749*opened;
            vec3 scene=vista(wave,t,aa);
            scene+=vec3(.46,.867,1.)*glints(p*13.,t,13.*aa)*.49;
            scene=mix(scene,vec3(.034,.29,.41),smoothstep(.52,.76,r)*.6);
            c=mix(c,scene,cover(r-radius,aa+.007));
            c+=ICE*(1.-opened)*exp(-30.*abs(r-radius));
        }
        float edge=abs(r-.714);
        c+=ICE*(.19+.73*opened)*(.86*band(edge,.01,aa)+.52*exp(-38.*edge));
        c+=GOLD*.73*band(r-.681,.005,aa);
        float sweep=smoothstep(.0,.53,k)*(1.-smoothstep(.72,1.,k));
        c+=PEARL*.39*sweep*exp(-24.*abs(r-.86*k));
        result=vec4(c,1.);
    }else if(layer==1){
        // Three arrows travel north to the threshold along the deck.
        if(k<=.01)discard;
        float along=(p.y+1.)*1.5;
        float id=floor(along);
        float pulse=.37+.63*smoothstep(-.43,1.,sin(32.*t+2.094*id));
        float power=pulse*smoothstep(.035,.44,k+.055*id);
        float d=ray(vec2(abs(p.x),fract(along)),vec2(0.,.247),vec2(.56,.71));
        float signet=band(d,.043,aa);
        float edge=band(abs(p.x)-.816,.014,aa)*band(p.y,.89,aa);
        float shadow=band(d,.127,aa);
        float mask=max(shadow*.78,edge)*power;
        result=vec4(INK*mask+power*(PEARL*signet+ICE*.39*exp(-11.*d)+GOLD*edge),mask);
    }else if(layer==2){
        result=vec4((JADE*data.y+.06*BRASS)*(.54+.43*data.z)+BRASS*smoothstep(.65,.96,data.z),1.);
    }else if(layer==3){
        // Inlaid bronze and moonstone. Dim when the links are separated.
        vec2 d=abs(p);
        float border=max(d.x,d.y);
        float corner=band(border-.838,.065,aa);
        float mark=abs(d.x*1.93+d.y-.486);
        float glyph=band(mark,.087,aa);
        if(mod(data.x,3.)<.5){
            glyph=max(glyph,band(p.x,.055,aa)*band(p.y,.71,aa));
            glyph=max(glyph,band(p.y,.043,aa)*band(p.x,.78,aa));
        }
        vec3 metal=mix(INK,JADE,.59+.24*p.y);
        metal=mix(metal,BRASS,smoothstep(.66,.86,border));
        metal+=GOLD*corner;
        metal*=data.y;
        float light=data.w*(.88+.12*sin(data.x*TAU/12.+t*18.));
        metal+=glyph*mix(GOLD*.62,PEARL*1.07,light);
        metal+=ICE*light*exp(-6.*mark)*.36;
        result=vec4(metal,1.);
    }else{
        float d=length(p);
        float alpha=cover(d-.873,min(.41,aa))*data.y*(.12+.86*opened);
        vec3 glint=mix(ICE,PEARL,band(d-.55,.17,aa));
        result=vec4(glint*alpha,alpha*.56);
    }
}
