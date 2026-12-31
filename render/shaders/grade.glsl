// Shared moonlight grade for terrain layers only. Lift deep blues, hold
// amber highlights and roll off over-range light without clipping a channel.
vec3 moonGrade(vec3 light) {
    float peak=max(light.r,max(light.g,light.b));
    vec3 tint=mix(vec3(.865,.97,1.06),vec3(1.02,.997,.975),smoothstep(.06,.94,peak));
    float warm=smoothstep(.035,.39,light.r-light.b);
    tint+=warm*vec3(.065,.014,-.045);
    return light*tint/(1.+.82*max(0.,peak-.89));
}
