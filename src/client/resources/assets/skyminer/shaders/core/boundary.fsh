#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

flat in float isVoid;
out vec4 fragColor;

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    vec3 rgb = isVoid > 0.5 ? texelFetch(Sampler1, pixel, 0).rgb : texelFetch(Sampler0, pixel, 0).rgb;
    fragColor = vec4(rgb, 1.0);
}
