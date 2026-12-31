#version 150
uniform vec4 Tempest;  // precipitation, ground film, cloud opening, lightning style
uniform vec4 SkyBreak; // fifth floor, lightning, dark banks, brightness
uniform vec4 Court;    // storm radius, cloud front progress

// Local coordinates belong to the same node-6 atlas on all three passes.
// Keep the south quay and the unbroken central octagon visible in darkness.
float oceanMask(vec2 pos){
    vec2 d=abs(pos-.5);
    float width=Court.x>.0?Court.x:1.;
    float r=max(max(d.x,d.y),.625*(d.x+d.y));
    float dock=(1.-smoothstep(3.5,8.5,d.x))*smoothstep(19.,24.,pos.y)*(1.-smoothstep(46.,52.,pos.y));
    float far=smoothstep(13.*width,25.8*width,r);
    return far*mix(.42,1.,smoothstep(21.,26.,r))*(1.-.91*dock);
}
// Light reaches the north-west quay first, before the receding cloud edge
// crosses the fighting floor. The mask is pinned to the world, not the screen.
float opening(vec2 p){
    float front=.47+clamp(dot(p,vec2(.009,.006)),-.29,.29);
    float f=Court.y>0.?Court.y:Tempest.z;
    return .37*Tempest.z+.63*smoothstep(front-.19,front+.22,f);
}

// Shared moonlight grade for terrain layers only. Lift deep blues, hold
// amber highlights and roll off over-range light without clipping a channel.
vec3 moonGrade(vec3 light) {
    float peak=max(light.r,max(light.g,light.b));
    vec3 tint=mix(vec3(.865,.97,1.06),vec3(1.02,.997,.975),smoothstep(.06,.94,peak));
    float warm=smoothstep(.035,.39,light.r-light.b);
    tint+=warm*vec3(.065,.014,-.045);
    return light*tint/(1.+.82*max(0.,peak-.89));
}

uniform int Kind;
uniform vec4 Style; // A moon, B sunset, C storm, D twilight
uniform vec3 Feet;
uniform vec2 Moon;
uniform vec4 Walker; // lateral axis, signed limb swing, player height
uniform float Strength;
uniform sampler2D Shade;
uniform sampler2D Irradiance;
uniform int Quality;
uniform float Time;
uniform int LightCount;
uniform vec4 Sources[8];
uniform vec4 Radiance[8];
flat in vec3 normal;
flat in int mask;
in vec3 local;
out vec4 colour;

// Reuse all baked channels. Keep navigation marks, walker shadows and
// spell radiance independent of the chosen environment palette.
vec3 surfacePalette(vec3 a,vec3 b,vec3 c,vec3 d){
    return a*Style.x+b*Style.y+c*Style.z+d*Style.w;
}
vec3 shadowInk(){
    return surfacePalette(vec3(.015,.048,.13),vec3(.108,.071,.149),
                          vec3(.045,.015,.082),vec3(.034,.062,.143));
}
// Intersect two refracted wave fronts to form narrow, moving caustics.
// Every phase repeats at the existing 128 second clock boundary.
float glints(vec2 p){
    float t=Time*.049087385;
    float swell=sin(dot(p,vec2(.97,2.23))+t*13.);
    float a=sin(dot(p,vec2(3.6,2.7))+swell*1.25-t*21.);
    float b=sin(dot(p,vec2(-2.8,4.3))+t*18.-.93*a);
    float net=1.-smoothstep(.02,.27,min(abs(a+.46*b),abs(b-.43*swell)));
    if(Quality==2){
        float crest=sin(dot(p,vec2(-2.4,7.5))+t*29.+a+swell);
        net+=.4*(1.-smoothstep(.01,.29,abs(crest+b*.62)));
    }
    return .17+net*(.72+.28*swell);
}
vec3 light(out float shore,out vec3 reflected){ reflected=vec3(0.);
    vec3 value=vec3(0.);
    shore=0.;
    if(Quality>0){
        vec2 uv=clamp((local.xz+normal.xz*.16+64.)/256.,vec2(.5/1024.),vec2(511.5/1024.));
        vec4 baked=texture(Irradiance,uv);
        float wallGain=1.-.41*smoothstep(.95,4.,local.y);
        float peak=max(baked.r,max(baked.g,baked.b));
        float amber=clamp(3.*(baked.r-baked.b),0.,1.);
        // A single lighting grade for masonry and wet floors. Separate
        // soft ambient bounce from the amber and blue lantern cores.
        // Glow follows the receiving surface. A wide pool remains tinted;
        // reserve the hot core for the actual lamp on top.
        float cool=smoothstep(.03,.44,baked.b-baked.r);
        vec3 gold=surfacePalette(vec3(.98,.93,1.02),vec3(.91,.9,.80),
                                 vec3(1.24,.47,.28),vec3(1.24,.89,.76));
        vec3 blue=surfacePalette(vec3(.61,.97,1.22),vec3(.71,.81,.76),
                                 vec3(.71,.50,.93),vec3(.61,1.,1.08));
        value=baked.rgb*mix(gold,blue,cool)*(.25+.27*peak+.245*amber)
             *(Kind==3?wallGain*.91:1.)*(1.-.24*cool);
        if(baked.a>.003 && local.y<2.8){
            shore=baked.a*(1.-smoothstep(.3,2.8,local.y));
            vec2 p=local.xz+normal.xz*local.y*1.3;
            float web=glints(p)*(.74+.26*sin(dot(p,vec2(.67,-1.18))));
            if(Kind==3)web*=1.-smoothstep(.31,1.56,local.y);
            vec3 net=surfacePalette(vec3(.091,.253,.41),vec3(.139,.315,.28),
                                    vec3(.099,.107,.27),vec3(.036,.301,.323));
            value+=net*shore*web*(Kind==3?.54:.41);
            if(Kind==3){
                // The waterline and the wet part of a wall follow the
                // section, not the camera. Keep the glancing crest narrow.
                float lip=1.-smoothstep(.014,.075,abs(local.y+.046-.043*web));
                value+=net*.79*shore*lip*(.53+web*.47);
            }
        }
    }
    if(SkyBreak.x>.5) {
        float off=oceanMask(local.xz);
        value*=1.-SkyBreak.z*off*(1.-SkyBreak.y);
        value+=vec3(.087,.133,.221)*SkyBreak.y*(.46+off);
    }
    if((mask&255)!=0){
        vec3 energy=vec3(0.);
        for(int i=0;i<LightCount;++i){
            if((mask&(1<<i))==0)continue;
            vec3 delta=Sources[i].xyz-local;
            float radius=Sources[i].w;
            float fall=max(0.,1.-dot(delta,delta)/(radius*radius));
            // Broad spill with a brighter core, smoothly bounded during volleys.
            energy+=Radiance[i].rgb*(Radiance[i].a*fall*fall*(.45+.90*fall));
    if(Quality>0 && Kind!=3 && delta.y>=0.){
        vec2 h=delta.xz+vec2(.905055*delta.y);
        float across=h.x-h.y, along=h.x+h.y;
        float lens=max(0.,1.-across*across*1.8-along*along*.27);
        reflected+=Radiance[i].rgb*(Radiance[i].a*lens*lens*fall);
    }

        }
        value+=energy*.92/(1.+energy);
    }
    return value;
}
// Project a box between two joint centres. The two box axes and the
// perpendicular to the stroke give the complete six-sided silhouette.
float part(vec2 p,vec2 lo,vec2 hi,vec2 radius){
    vec2 axis=hi-lo;
    vec2 q=p-.5*(lo+hi);
    vec2 side=abs(q)-radius-.5*abs(axis);
    vec2 n=vec2(axis.y,-axis.x)*inversesqrt(max(dot(axis,axis),.000001));
    return max(max(side.x,side.y),abs(dot(q,n))-dot(radius,abs(n)));
}
float playerCast(vec2 offset,float height,vec2 rayDir){
    // A jump moves the whole projection along the same rays as the baked
    // architecture. Each step/bridge tests only the body above its plane.
    vec2 v=offset-rayDir*height;
    if(any(greaterThan(abs(v-.5*rayDir*Walker.w),.5*abs(rayDir)*Walker.w+1.)))return 0.;
    mat2 basis=mat2(Walker.x,-Walker.y,Walker.y,Walker.x);
    vec2 p=basis*v,ray=basis*rayDir;
    float h=Walker.w;
    float cut=max(0.,-height);
    float hips=h*.39,neck=h*.75,shoulders=h*.71,wrist=h*.37;
    float gap=abs(Walker.z)*abs(Walker.z);
    float boot=gap*h*.095;
    float d=part(p,max(cut,neck)*ray,h*ray,vec2(.237));
    if(cut<neck)d=min(d,part(p,max(cut,hips)*ray,neck*ray,vec2(.235,.124)));
    for(int i=-1;i<=1;i+=2){
        float s=float(i);
        if(cut<hips){
            float y=max(boot,cut);
            float kick=s*Walker.z*.43*(hips-y)/(hips-boot);
            vec2 leg=p-vec2(.119*s,0.);
            d=min(d,part(leg,y*ray+vec2(0.,kick),hips*ray,vec2(.113,.13)));
        }
        if(cut<shoulders){
            float y=max(cut,wrist);
            float swing=-s*Walker.z*.31*(shoulders-y)/(shoulders-wrist);
            vec2 arm=p-vec2(.346*s,0.);
            d=min(d,part(arm,y*ray+vec2(0.,swing),shoulders*ray,vec2(.118)));
        }
    }
    float softness=.037+.015*length(offset)+.044*max(0.,height);
    return (1.-smoothstep(-softness,softness,d))*(1.-smoothstep(1.6,4.5,height));
}
// Static scene premultiplied shadow and additive light share one draw. Leave contrast
// under the player's feet and keep the two navigation colours legible.
void compose(vec3 ink,float opacity,vec3 glow){
    float peak=max(glow.r,max(glow.g,glow.b));
    // Compress overlapping hot lamps and spell light together to keep the
    // hue and the original stone grain in the highlight.
    float roll=1./(1.+.95*max(0.,peak-.44));
    glow=moonGrade(glow*roll);
    float alpha=min(.96,opacity+(1.-opacity)*peak*roll*.76);
    if(alpha<.001)discard;
    colour=vec4(ink*opacity+glow,alpha)*Strength;
}
void main(){
    float shore;
    vec3 reflected; vec3 glow=light(shore,reflected);
    if(Kind==3){
        // A westward key leaves the east-facing walls a cool shade. Retain
        // the reflected light along the waterline and the warm lamp pools.
        float shade=normal.x*.27+normal.z*.085+.17*(1.-smoothstep(.08,1.9,local.y));
        glow+=vec3(.014,.029,.056)*normal.z+vec3(.009,.041,.066)*shore;
        compose(shadowInk(),shade*dot(Style,vec4(1.,.77,1.13,.92)),glow);
        return;
    }
    // Filter within one receiver. Raised and lower bridge tiles never bleed.
    vec2 point=floor(local.xz)+clamp(fract(local.xz),vec2(.0625),vec2(.9375));
    vec4 shade=texture(Shade,.5+point/128.);
    float umbra=smoothstep(.067,.933,shade.r);
    float shadow=clamp(mix(shade.r,umbra,.25)*.64+shade.g*.48,0.,.84);
    vec2 offset=local.xz-Feet.xz;
    float d=length(offset);
    float height=Feet.y-local.y;
    if(Quality>0){
        // Existing occluders have already blocked the direct moonlight.
        // Unshadowed lamps and local spell flashes still fill the silhouette.
        float direct=1.-umbra;
        if((mask&256)!=0 && direct>0.){
            float coverage=playerCast(offset,height,Moon);
            float spill=smoothstep(.12,.86,max(glow.r,max(glow.g,glow.b)));
            shadow+=direct*coverage*(1.-shadow)*(.59-.37*spill);
            direct*=1.-coverage;
        }
        // Irradiance atlas, 4 texels per block. Constrain material
        // lookups to the same receiver on either side of a slab edge.
        vec2 st=.25+(floor(local.xz)+clamp(fract(local.xz),vec2(.125),vec2(.875)))/256.;
        vec4 mat=texture(Irradiance,st+vec2(0.,.5));
        float rough=mat.r;
        float ao=mat.b;
        // Keep shore moisture even at sunset. The storm covers more of
        // the existing wet receivers without changing their silhouettes.
        float wet=mat.g*mix(dot(Style,vec4(1.09,.58,1.20,.93)),1.,shore);
        // Vary the film across large slabs without outlining an entire square.
        vec2 r=local.xz;
        float grain=sin(r.x*8.7+3.2*sin(r.y*3.4))+sin(dot(r,vec2(-7.,13.)));
        wet=clamp(wet+.052*grain*min(1.,wet*7.),0.,1.);
        float flood=0.;
        float day=0.;
        if(SkyBreak.x>.5){
            day=opening(r);
            // Puddles join up between slabs along low spots in the existing bake.
            float low=.50+.20*sin(dot(r,vec2(.45,.25)))+.16*sin(dot(r,vec2(.217,-.48)))
                         +.17*mat.g+.05*grain;
            flood=smoothstep(.71,1.11,low*.70+Tempest.y);
            float fire=max(0.,glow.r-max(glow.b,glow.g)*1.37);
            flood*=1.-.89*smoothstep(.08,.54,fire);
            wet=mix(wet*.65,1.,flood);
            rough*=1.-.76*flood;
            shadow*=1.-day*.32;
            glow+=vec3(.145,.096,.045)*direct*day;
            glow+=vec3(.064,.088,.115)*flood*(.6+.4*sin(r.x*1.65+r.y*2.45+Time*1.276272));
        }
        vec2 uv=fract(local.xz);
        float seam=1.-smoothstep(.005,.061,min(uv.y,1.-uv.x));
        float bevel=1.-smoothstep(.009,.051,min(uv.x,1.-uv.y));
        float sheen=(1.-rough)*(.29+.71*wet);
        float pool=smoothstep(.36,.95,wet);
        float film=1.-smoothstep(.38,.5,shade.b);
        float sky=direct*(1.-shade.g)*(1.-ao*.78);
        shadow+=(1.-shadow)*clamp(.068+.39*ao+.13*wet+.078*seam,0.,.75);
        vec3 horizon=surfacePalette(vec3(.019,.063,.14),vec3(.143,.077,.025),
                                     vec3(.036,.024,.073),vec3(.056,.052,.086));
        glow+=horizon*sky*(.82+.68*sheen+bevel*.75);
        float puddle=film*min(.88,sheen*(.16+.56*pool+.18*shore)+.12*pool);
        puddle=max(puddle,film*flood*.71);
        if(puddle>.017){
            vec2 refl=st;
            if(flood>.018&&Quality==2){
                float phase=Time*.049087385;
                float shift=.064*sin(2.31*r.x+3.47*r.y+phase*53.)+.042*sin(6.23*r.y-phase*79.);
                refl+=vec2(shift,.69*shift)*flood/256.;
            }
            vec4 mirror=texture(Irradiance,refl+vec2(.5,0.));
            vec3 soft=texture(Irradiance,st+vec2(.5)).rgb;
            float frost=clamp(.28+rough*.91-.64*pool,.06,1.);
            vec3 bounced=mix(mirror.rgb,soft,frost);
            float lamp=smoothstep(.72,.98,mirror.a);
            float openSky=1.-smoothstep(.21,.46,mirror.a);
            float walker=0.;
            float streak=1.;
            if(Quality==2){
                float s=dot(local.xz,vec2(11.2,9.7));
                streak=.94+.06*sin(s+.54*sin(2.13*s+Time*.9817477));
                if(Walker.w>0. && d<4.0 && openSky>.0 && height>-.08)
                    walker=playerCast(offset,height,vec2(.905055))*openSky;
            }
            float weight=puddle*(.62+.38*direct);
            shadow+=(1.-shadow)*weight*(.69+.18*walker);
            glow*=1.-.63*weight;
            vec3 silver=surfacePalette(vec3(.67,.89,1.19),vec3(1.12,1.,.78),
                                       vec3(.81,.66,1.02),vec3(.81,.96,1.09));
            bounced*=mix(silver,vec3(1.22),lamp);
            bounced+=horizon*openSky*direct;
            if(SkyBreak.x>.5){
                bounced+=vec3(.10,.18,.30)*openSky*flood;
                bounced+=vec3(.28,.40,.54)*SkyBreak.y;
                bounced=mix(bounced,vec3(.50,.66,.73)+.29*bounced,.55*day*openSky);
                float gleam=sin(dot(r,vec2(.66,-.51))+sin(r.x*.88+Time*.9817477)*.17);
                bounced+=vec3(1.,.79,.44)*smoothstep(.91,.999,gleam)*day*.46;
            }
            glow+=weight*streak*(1.-walker)*(
                bounced+.84*reflected/(1.+reflected));
        }
    }
    // Keep the foot contact in place on a jump, soften it as the gap grows.
    float contact=(1.-smoothstep(.18,.60+.08*max(0.,height),d))
                    *(1.-smoothstep(.04,1.95,abs(height)))*.52;
    float opacity=1.-(1.-shadow)*(1.-contact);
    vec3 ink=Quality>0?shadowInk():vec3(.022,.041,.094);
    // Only near the player: amber continuous at a solid obstruction.
    // A cyan broken line marks a covered but walkable threshold.
    float nearFeet=1.-smoothstep(2.05,3.65,d);
    float tick=1.-smoothstep(.54,.69,fract(3.*(local.x+local.z)));
    float wall=smoothstep(.58,.94,shade.b);
    float roof=smoothstep(.50,.94,shade.a)*tick;
    float edge=Kind==0?max(wall,roof)*nearFeet:0.;
    if(SkyBreak.x>.5){
        ink=mix(ink,vec3(.039,.090,.145),Tempest.z);
        opacity*=1.-.15*Tempest.z;
    }
    vec3 accent=wall>=roof?vec3(1.,.68,.21):vec3(.29,.95,.92);
    ink=mix(ink,accent,edge);
    opacity=mix(opacity,.92,edge);
    compose(ink,opacity,glow*(1.-edge)*(1.-contact)*(1.-shade.g*.48));
}
