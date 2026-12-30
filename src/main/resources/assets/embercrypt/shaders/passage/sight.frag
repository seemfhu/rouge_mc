#version 150
in vec2 delta;
out vec4 colour;
uniform vec3 Heading; // unit XZ and cos(half-angle)
uniform vec3 Size;    // radius, width, time remaining fraction
uniform vec3 Light;   // foot inside, imminent, charge
uniform int Shape;
uniform int Style;

// Measured in blocks. The floor square is clipped by the same terrain
// as the hazard. Only the dashed sole and tether leave the floor.
void marker() {
    vec2 a=abs(delta);
    float edge=abs(max(a.x,a.y)-.515);
    vec3 ink=vec3(.24,1.,.94);
    if(Shape==7){
        edge=max(a.x-.002,abs(fract(delta.y*5.)-.5)*.2-.032);
        ink=vec3(.92,1.,1.);
    } else if(Shape==6){
        float side=a.x>a.y?delta.y:delta.x;
        edge=max(edge,abs(fract(side*5.)-.5)*.2-.032);
        ink=vec3(.94,.98,1.);
    } else if(Style>=3){
        edge=Style==3?abs(max(a.x,a.y)-.26):max(abs(a.x-a.y)*.707107,max(a.x,a.y)-.22);
        if(Style==4) ink=vec3(1.,.29,.28);
    } else {
        if(Style>0){
            ink=Style==1?vec3(1.,.31,.11):vec3(1.,.92,.32);
            vec2 b=abs(vec2(delta.x-delta.y,delta.x+delta.y))*.707107;
            edge=min(edge,max(abs(b.x-.82-.73*b.y)-.018,b.y-.145));
        }
        if(Heading.z>.5){
            float along=dot(delta,Heading.xy);
            float across=abs(dot(delta,vec2(-Heading.y,Heading.x)));
            float arrow=max(abs(along-1.09+across)-.025,across-.198);
            if(arrow<edge){edge=arrow;ink=vec3(.65,1.,.45);}
        }
    }
    float aa=clamp(fwidth(edge),.008,.053);
    float stroke=Shape==7?.018:.032;
    float core=1.-smoothstep(stroke-aa*.5,stroke+aa*.55,edge);
    float keyline=1.-smoothstep(stroke+.019,stroke+.038+aa,edge);
    if(keyline<=.0) discard;
    colour=vec4(mix(vec3(.026,.066,.125),ink,core),.86*keyline+.14*core);
}

// Signed interior distances reproduce Battle.Cast.contains for all five shapes.
// The shrinking bright line is secondary. The outer boundary never moves.
void main() {
    if(Shape>=5){marker();return;}
    float radius=Size.x, width=Size.y;
    float along=dot(delta, Heading.xy);
    float across=abs(dot(delta, vec2(-Heading.y,Heading.x)));
    float dist=length(delta);
    float edge=radius-dist;
    if(Shape==1) edge=min(edge,dist-width);
    if(Shape==2) edge=min(min(along,radius-along),width-across);
    if(Shape==4) edge=max(min(radius-abs(along),width-across),min(width-abs(along),radius-across));
    if(Shape==3) edge=min(edge,along-dist*Heading.z);
    float aa=clamp(fwidth(edge),.008,.12);
    if(edge<0.0) discard;
    float rim=1.-smoothstep(.035,.055+aa,edge);
    float band=1.-smoothstep(.018,.040+aa,abs(edge-.155));
    vec3 base=vec3(1.,.21,.15);
    vec3 trim=vec3(1.,.61,.37);
    float signal=0.;
    if(Shape==2) {
        // Chevron tips point in the direction of travel.
        base=vec3(1.,.46,.069);
        float tooth=abs(fract((along+.73*across)*.625-Light.z*1.8)-.5);
        signal=(1.-smoothstep(.02,.085,tooth))*(1.-smoothstep(.35,.72,across/width));
    } else if(Shape<2) {
        float progress=Light.z*(radius-(Shape==1?width:0.));
        signal=1.-smoothstep(.012,.055+aa,abs(radius-dist-progress));
    }
    if(Style==1) {
        base=vec3(.79,.21,.99);
        trim=vec3(1.,.58,.96);
    }
    if(Style==2) {
        base=vec3(.08,.56,1.);
        trim=vec3(.42,.94,1.);
        signal=1.-smoothstep(.01,.08,abs(fract(.51*along-Light.z*2.6+.12*sin(across*5.))-.5));
    }
    if(Style==3) {
        base=vec3(1.,.19,.07);
        trim=vec3(1.,.71,.19);
        rim=max(rim,.95*band);
    }
    float ink=max(rim,.58*signal);
    vec3 mark=mix(base,trim,ink);
    mark=mix(mark,vec3(1.,.96,.77),Light.y*rim);
    float alpha=.19+.16*Light.z+.073*Light.x+.07*Light.y;
    colour=vec4(mark,mix(alpha,.97,ink));
}
