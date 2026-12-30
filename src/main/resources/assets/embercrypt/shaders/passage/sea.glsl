// The crossing, rendered entirely in the fragment shader. All distances below
// use the same 320-row pixel grid, including the tilt of the sails and wake.
float ecSalt(vec2 xy) {
    vec3 a=fract(xy.xyx*vec3(.173,.127,.137));
    a+=dot(a,a.zxy+31.71);
    return fract((a.x+a.z)*a.y);
}
float ecCoast(float t) {
    vec2 i=vec2(floor(t),9.);
    return mix(ecSalt(i),ecSalt(i+vec2(1.,0.)),fract(t));
}
float ecRay(float d,float w) { return w/(w+d*d); }
float ecStar(vec2 p,float size) {
    p=abs(p);
    return 1.-step(size,max(p.x,p.y)+3.*min(p.x,p.y));
}

const vec3 ecGold=vec3(1.,.655,.233);
const vec3 ecIvory=vec3(1.,.954,.699);
const vec3 ecInk=vec3(.032,.044,.129);
const vec3 ecWood=vec3(.217,.121,.207);

vec3 ecSky(vec2 p,float t) {
    float h=p.y+18.;
    vec3 col=mix(vec3(.042,.057,.207),vec3(.111,.321,.576),exp(-.014*h));
    col+=vec3(.251,.421,.284)*exp(-.036*h);
    float ribbon=51.+25.*sin(.015*p.x+.12*t)+9.*sin(.046*p.x+.41);
    float rise=h-ribbon;
    float silk=ecCoast(.17*p.x+.19*t);
    float strength=.52+.37*sin(.026*p.x-.36*t)+.11*silk;
    float veil=smoothstep(-4.,8.,rise+silk*3.)*exp(-max(0.,rise)*.037);
    col+=mix(vec3(.011,.531,.401),vec3(.36,.113,.479),smoothstep(0.,54.,rise))
       *(strength*veil*(.74+.41*silk));
    vec2 cell=floor(p/17.);
    float r=ecSalt(cell);
    vec2 star=mod(p,17.)-floor(vec2(r,fract(139.*r))*12.)-2.;
    float flick=.67+.33*sin(427.*r+t*2.);
    col+=vec3(.68,.9,1.)*(step(.29,r)*ecStar(star,1.+3.*step(.93,r))+.3*step(.86,r)*ecRay(dot(star,star),15.))
        *flick*smoothstep(10.,70.,h);

    vec2 moon=p-vec2(107.,86.);
    float radius=length(moon);
    col+=vec3(.117,.277,.301)*ecRay(radius,2400.);
    col+=vec3(.392,.483,.434)*ecRay(radius-30.,31.);
    if(radius<31.) {
        col=mix(vec3(.211,.358,.616),vec3(.475,.883,.94),smoothstep(3.,36.,radius));
        if(length(moon-vec2(10.,7.))>28.)col=ecIvory+vec3(0.,.024,.164);
    }
    if(radius>30.&&radius<32.)col=vec3(.916,1.,1.);
    if(radius>44.&&radius<45.)col+=vec3(.15,.18,.14);
    col+=ecStar(moon-vec2(36.,26.),7.)*ecIvory;

    // Thin wind-swept cloud strips. Three coastlines fade into the distance.
    float row=floor(p.y*.32);
    float wind=ecSalt(vec2(row,7.));
    float frost=ecCoast(p.x*.011+floor(row/5.)*.49+wind*.18-.029*t)+wind*.22;
    if(frost>.87) col=mix(col,vec3(.673,.753,.965),
        .31*smoothstep(0.,.21,frost-.87)*(1.-smoothstep(84.,140.,h)));
    if(h<60.) {
        float bank=6.+ecCoast(.019*p.x+3.)*23.+ecCoast(.105*p.x)*4.;
        if(h<bank)col=mix(vec3(.404,.682,.837),vec3(.286,.386,.677),h*.028);
        if(abs(h-bank)<1.)col+=vec3(.118,.157,.173);
        float crag=ecCoast(.038*p.x+55.)*20.+ecCoast(.13*p.x+1.)*6.;
        if(h<crag)col=mix(vec3(.358,.597,.802),vec3(.154,.214,.475),h*.042);
        float cliff=smoothstep(83.,262.,abs(p.x))*(ecCoast(.013*p.x+11.)*42.+ecCoast(.061*p.x)*11.);
        if(h<cliff)col=vec3(.071,.118,.288)+.04*floor((cliff-h)/12.);
        // Pinpricks on the coastal road.
        if(h<cliff-1.&&h>cliff-8.&&ecSalt(p)>.977)col=ecGold;
    }
    return col;
}

// A watch tower between the two stacks. The sun line points to the landing.
vec3 ecBeacon(vec2 p,float power,vec3 col) {
    float w=abs(p.x);
    if(w<41.&&p.y<44.) {
        float shelf=4.+8.*max(0.,1.-w*.030)+4.*ecCoast(.15*p.x);
        vec3 rock=vec3(.069,.091,.227);
        if(p.y<shelf)col=rock+vec3(.048,.071,.096)*step(p.y,shelf-2.);
        float k=abs(w-15.);
        float taper=34.+min(0.,(1.-k)*3.);
        if(k<=3.&&p.y<taper)col=rock;
        if(k==2.&&p.y<taper)col+=vec3(.283,.274,.185)*step(w,15.);
        if(k<5.&&abs(p.y-23.)<1.5)col=rock;
        if(k<1.&&p.y>=17.&&p.y<=20.)col=ecGold;
        if(w<12.&&p.y<14.+floor((12.-w)*.4))col=ecWood;
        if(w<8.&&p.y==19.)col=ecGold;
    }
    vec2 q=vec2(p.x,p.y-20.);
    float glow=ecRay(q.x,26.)*.46+ecRay(length(q),400.);
    col+=glow*vec3(1.,.559,.13)*(.44+power);
    if(q.y>=0.) {
        col+=ecRay(q.x,1.2)*ecIvory*(.72+.75*power);
        if(abs(q.x)==4.)col+=.53*ecGold*power;
    }
    return col+ecStar(q,13.+power*9.)*ecIvory;
}

vec3 ecWater(vec2 p,float t,float power) {
    float d=-p.y-18.;
    float scale=1.+d*.021;
    vec2 cell=vec2(floor(p.x/scale),floor(d*.68));
    float rush=ecSalt(vec2(cell.y,41.));
    float a=ecCoast(.24*cell.x+71.*rush+t*.81);
    float b=ecCoast(.11*cell.x+29.*rush-t*.97);
    float peak=.6*a+.4*b;
    vec3 col=mix(vec3(.068,.405,.64),vec3(.015,.051,.183),smoothstep(-11.,149.,d));
    col+=vec3(.009,.039,.042)*floor((peak-.5)*7.);
    float glint=step(.67,peak);
    float silver=ecRay(p.x-107.,390.+d*21.);
    float path=ecRay(p.x-33.,45.+d*12.);
    col+=vec3(.15,.293,.288)*(silver+glint);
    col+=vec3(.581,.86,1.)*glint*step(.57,silver);
    col+=glint*step(.79,peak)*vec3(.24,.42,.4);
    col=mix(col,ecGold,path*(.27+.24*power+step(.58,peak)*.52));
    col+=ecIvory*step(.68,path)*step(.635,peak);
    if(d<2.)col+=vec3(.163,.277,.334);
    return col;
}

bool ecRope(vec2 p,vec2 a,vec2 b) {
    vec2 ab=b-a;
    float f=clamp(dot(p-a,ab)/dot(ab,ab),0.,1.);
    vec2 q=p-a-ab*f;
    return dot(q,q)<.38;
}

// Wind bulges the cloth, moving the pennants faster than the spars.
vec3 ecMast(vec2 p,float height,float width,float t,bool chief,vec3 col) {
    if(abs(p.x)>width+12.||p.y<13.||p.y>height+6.)return col;
    if(abs(p.x)<1.3&&p.y<=height)col=p.x==1.?ecGold:ecWood;
    if(p.y>height-12.&&p.x<=0.&&p.x>=-width-4.) {
        float flag=p.y-height+4.+sin(.24*p.x+t*4.)*1.6;
        if(abs(flag)<4.5+p.x*.059&&p.x+width+1.+abs(flag)>0.)
            col=mix(vec3(.718,.116,.193),vec3(1.,.562,.181),step(1.4,flag));
    }
    if(abs(p.y-height+10.)<2.&&abs(p.x)<4.)col=ecGold;
    float split=height*.61;
    bool high=p.y>split;
    float top=high?height-16.:split-1.;
    float q=high?width*.69:width;
    if(abs(p.y-top)<1.3&&abs(p.x)<q+3.)col=ecWood;
    float f=(top-p.y)/(top-(high?split+5.:29.));
    float arc=4.*f*(1.-f);
    float u=(p.x-arc*(5.+1.6*sin(t*1.7)))/(q*(.92+f*.08));
    float edge=abs(u);
    float hem=f+.12*(1.-edge*edge);
    if(f>.032&&hem<=1.&&edge<1.) {
        float light=.54+.31*arc+.19*u-.23*edge;
        light+=step(.59,fract((u+1.)*3.))*.044;
        col=mix(vec3(.171,.207,.395),vec3(.939,.888,.702),floor(light*7.)/7.);
        if(!chief)col*=vec3(.76,.83,.94);
        if(edge>.9||hem>.92)col=ecWood;
        if(u>.934||f<.08||hem>.972)col=ecGold;
        if(chief&&!high) {
            vec2 emblem=vec2(19.*u,(f-.46)*33.);
            float star=abs(emblem.x)+abs(emblem.y)*.71;
            if(star<10.)col=vec3(.116,.196,.388);
            if(star<6.5)col=ecGold;
            if(star<3.)col=ecIvory;
            if(abs(emblem.x)>11.&&abs(emblem.y)<1.)col=ecIvory;
        }
    }
    return col;
}
vec3 ecBrig(vec2 p,float t,vec3 col) {
    if(p.x< -99.||p.x>108.||p.y<0.||p.y>156.)return col;
    if(ecRope(p,vec2(-84.,20.),vec2(-1.,132.))||ecRope(p,vec2(-2.,132.),vec2(90.,32.))
        ||ecRope(p,vec2(48.,87.),vec2(102.,33.))||ecRope(p,vec2(-88.,24.),vec2(-53.,89.))
        ||ecRope(p,vec2(0.,130.),vec2(45.,17.))||ecRope(p,vec2(0.,130.),vec2(-45.,17.)))col=ecInk;
    col=ecMast(p-vec2(-53.,0.),97.,19.,t+.9,false,col);
    col=ecMast(p-vec2(48.,0.),96.,17.,t-.6,false,col);
    col=ecMast(p,146.,27.,t,true,col);
    // Forestay, bowsprit, lamps and stern rail.
    if(p.x>70.&&p.x+p.y<129.&&p.y>34.&&p.y>49.-(p.x-70.)*.61)
        col=mix(vec3(.704,.526,.372),ecIvory,(p.x-70.)*.037);
    if(p.x>46.&&p.x<104.&&abs(p.y-14.-.19*p.x)<1.5)col=ecWood;
    if(p.x< -40.&&p.x> -81.&&p.y<33.) {
        col=ecInk;
        if(p.y<30.&&p.y>=25.&&mod(p.x,7.)<4.)col=ecGold;
        if(p.y==32.)col=ecGold;
    }
    float rim=17.+floor(p.x*p.x*.0015)+step(26.,abs(p.x))*2.;
    if(abs(p.x)<49.&&p.y>=rim&&p.y<=rim+4.&&(p.y==rim+4.||mod(p.x,8.)==0.))col=ecInk;
    if(p.x> -66.-p.y*.81&&p.x<56.+p.y*1.06&&p.y<rim) {
        col=mix(ecInk,ecWood,.58+.3*step(1.,mod(p.y,4.)));
        if(p.y==rim-1.||p.y==rim-6.)col=ecGold;
        if(p.y==rim-3.)col=ecInk;
        if(p.y>=7.&&p.y<11.&&mod(p.x+3.,12.)<5.)col=ecIvory;
        if(p.y<4.)col=ecInk;
    }
    vec2 lamp=vec2(abs(p.x+5.)-76.,p.y-31.);
    col+=vec3(1.,.48,.15)*ecRay(length(lamp),18.);
    return col+ecIvory*ecStar(lamp,4.);
}

vec3 nightSea(vec2 point,float age) {
    vec2 p=floor(point*320.);
    float t=age;
    float glow=smoothstep(2.87,3.68,t);
    vec3 col;
    if(p.y>=-18.) {
        col=ecSky(p,t);
        col=ecBeacon(p-vec2(33.,-18.),glow,col);
    } else col=ecWater(p,t,glow);

    vec2 s=p-vec2(-89.+t*8.7,-63.+1.55*sin(t*2.25));
    s=floor(s+vec2(-s.y,s.x)*(.019*sin(t*1.92)));
    if(s.y<0.&&abs(s.x)<102.) {
        float chop=ecCoast(s.y*.81+t*2.);
        float extent=74.+chop*23.+s.y*.28;
        if(abs(s.x)<extent)col*=vec3(.53,.39,.62)+chop*.20;
        if(abs(s.x)<extent&&s.y> -25.&&chop>.78)col+=vec3(.49,.296,.091);
    }
    col=ecBrig(s,t,col);
    if(abs(s.y)<9.&&abs(s.x)<133.) {
        float chop=ecCoast(s.x*.13+t*4.1);
        float surf=abs(s.y+2.+3.*chop-.05*max(0.,-s.x-69.));
        if(surf<3.4*chop&&s.x<70.)col=mix(vec3(.103,.656,.805),vec3(.77,1.,1.),step(surf,1.1));
    }
    return clamp(col*max(.59,1.-.24*dot(point,point)),0.,1.);
}
