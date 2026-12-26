#version 150

// SuitShade: where a cloaked suit's outline is still the nearest thing, give the depth buffer back what it held before.
uniform sampler2D Sampler0; // depth before the outline
uniform sampler2D Sampler1; // with the outline
uniform sampler2D Sampler2; // with the people behind it drawn

out vec4 fragColor;

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    float before = texelFetch(Sampler0, at, 0).r;
    float outline = texelFetch(Sampler1, at, 0).r;
    if (outline >= before || texelFetch(Sampler2, at, 0).r != outline) {
        discard;
    }
    gl_FragDepth = before;
    fragColor = vec4(0.0);
}
