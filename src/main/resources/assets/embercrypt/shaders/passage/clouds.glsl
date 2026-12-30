// Original pixel-art cloud curtain. Coordinates inside each painted strip are
// whole texels, including its lighting and the two staggered highlight rows.
vec3 mistInk(float shade){
    if(shade<.5) return vec3(.058,.083,.226);
    if(shade<1.5) return vec3(.105,.146,.329);
    if(shade<2.5) return vec3(.174,.221,.455);
    if(shade<3.5) return vec3(.220,.311,.578);
    if(shade<4.5) return vec3(.278,.459,.726);
    if(shade<5.5) return vec3(.382,.606,.843);
    if(shade<6.5) return vec3(.528,.745,.920);
    if(shade<7.5) return vec3(.685,.865,.972);
    return vec3(.892,.977,1.);
}

// Elliptical pillows in three overlapping ridges. Give each a bright cap
// facing the top left, a hollow at the base and a small bounced-light lip.
float mistPillow(vec2 p,vec4 ell){
    vec2 q=(p-ell.xy)/ell.zw;
    float r=dot(q,q);
    float key=q.y-.32*q.x;
    float shade=3.45+key*3.60+.82*(1.-r);
    shade+=step(.75,r)*step(.36,key)*1.33;
    shade+=step(.78,r)*step(key,-.47)*1.55;
    return r>1.?-16.:shade;
}
float mistStrip(vec2 px){
    vec2 p=vec2(mod(px.x,148.),px.y);
    float bg=max(mistPillow(p,vec4(0,1,25,16)),mistPillow(p,vec4(148,1,25,16)));
    bg=max(bg,mistPillow(p,vec4(23,9,18,16)));
    bg=max(bg,mistPillow(p,vec4(32,17,14,11)));
    bg=max(bg,mistPillow(p,vec4(49,12,22,21)));
    bg=max(bg,mistPillow(p,vec4(73,9,15,13)));
    bg=max(bg,mistPillow(p,vec4(90,0,24,16)));
    bg=max(bg,mistPillow(p,vec4(114,10,18,16)));
    bg=max(bg,mistPillow(p,vec4(133,8,9,7)));

    float mid=max(mistPillow(p,vec4(6,-2,16,13)),mistPillow(p,vec4(154,-2,16,13)));
    mid=max(mid,mistPillow(p,vec4(22,-6,9,8)));
    mid=max(mid,mistPillow(p,vec4(39,3,18,13)));
    mid=max(mid,mistPillow(p,vec4(60,-2,12,10)));
    mid=max(mid,mistPillow(p,vec4(70,-7,17,12)));
    mid=max(mid,mistPillow(p,vec4(95,-3,12,11)));
    mid=max(mid,mistPillow(p,vec4(116,0,16,12)));
    mid=max(mid,mistPillow(p,vec4(130,-6,9,7)));

    float low=max(mistPillow(p,vec4(1,-14,18,8)),mistPillow(p,vec4(149,-14,18,8)));
    low=max(low,mistPillow(p,vec4(23,-11,13,8)));
    low=max(low,mistPillow(p,vec4(43,-13,19,11)));
    low=max(low,mistPillow(p,vec4(54,-8,9,7)));
    low=max(low,mistPillow(p,vec4(76,-12,17,8)));
    low=max(low,mistPillow(p,vec4(93,-10,8,6)));
    low=max(low,mistPillow(p,vec4(115,-13,22,10)));
    low=max(low,mistPillow(p,vec4(135,-12,9,8)));

    float shade=mid< -8.?bg:mid*.88-.16;
    return low< -8.?shade:low*.68-.42;
}

// Every plane drifts on its own grid. The dither travels with the plane
// instead of crawling over the silhouette as the curtain opens.
void mistLayer(inout vec4 outColor,vec2 point,float center,float drift,float size,float haze){
    vec2 p=floor((point-vec2(drift,center))/size);
    if(p.y< -33.||p.y>43.)return;
    p.y-=floor(3.*sin(p.x*.054)+2.*sin(p.x*.107+1.2));
    float s=mistStrip(p);
    if(s< -8.)return;
    float check=mod(p.x+p.y,2.)*.21-.105;
    vec3 c=mistInk(s+check);
    outColor=vec4(mix(c,vec3(.329,.525,.788),haze),1.);
}

vec4 pixelMist(vec2 p,float cover,float clock){
    if(cover<=0.)return vec4(0.);
    float k=smoothstep(0.,.94,cover);
    float opening=(1.-k)*96.;
    vec2 px=p*132.;
    // The backing moves just behind both visible lips. Even at extremely
    // wide aspect ratios there is no gap once the two banks overlap.
    vec4 c=abs(px.y+4.)>=opening-1.?vec4(mistInk(3.),1.):vec4(0.);
    // Distant banks race ahead, then the larger shaded foreground
    // sweeps in to fill the corners. At rest only parallax continues.
    mistLayer(c,px,  1.+opening, 36.+clock*3.+opening*.21,.91,.38);
    mistLayer(c,px, 36.+opening*1.11, 87.+clock*6.+opening*.29,1.18,.23);
    mistLayer(c,px, 78.+opening*1.26, 14.+clock*9.+opening*.39,1.26,.12);
    mistLayer(c,px,-11.-opening,-28.+clock*5.-opening*.27,1.06,.1);
    mistLayer(c,px,-49.-opening*1.13, 45.+clock*11.-opening*.31,1.27,.028);
    mistLayer(c,px,-91.-opening*1.29,129.+clock*16.-opening*.46,1.47,0.);
    return c;
}
