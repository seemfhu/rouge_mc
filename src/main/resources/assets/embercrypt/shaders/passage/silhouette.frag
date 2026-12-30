#version 150
uniform sampler2D Skin;
in vec2 st;
void main(){
    // Exclude transparent pixels in the hat, jacket and sleeves.
    if(texture(Skin,st).a<.1)discard;
}
