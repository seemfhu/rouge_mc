#version 150
in vec2 delta;
out vec4 colour;
uniform vec3 Heading; // unit XZ and cos(half-angle)
uniform vec3 Size;    // radius, width, time remaining fraction
uniform vec3 Light;   // foot inside, imminent, charge
uniform int Shape;
uniform int Style;

// Signed interior distances reproduce Battle.Cast.contains for all five shapes.
// The shrinking bright line is secondary. The outer boundary never moves.
void main() {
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
