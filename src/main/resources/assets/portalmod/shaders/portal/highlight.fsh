#version 110

uniform sampler2D texture;
uniform float intensity;
uniform int tintOverride;
uniform vec3 tintColor;
uniform int gradientSpinOverride;
uniform int gradientColorCount;
uniform float gradientTime;
uniform float gradientRepeats;
uniform vec3 gradientColor0;
uniform vec3 gradientColor1;
uniform vec3 gradientColor2;
uniform vec3 gradientColor3;
uniform vec3 gradientColor4;
uniform vec3 gradientColor5;
uniform vec3 gradientColor6;
uniform vec3 gradientColor7;

varying vec2 texCoord;
varying float clipDistance;

vec3 gradientColorAt(int index) {
    if(index == 0) return gradientColor0;
    if(index == 1) return gradientColor1;
    if(index == 2) return gradientColor2;
    if(index == 3) return gradientColor3;
    if(index == 4) return gradientColor4;
    if(index == 5) return gradientColor5;
    if(index == 6) return gradientColor6;
    return gradientColor7;
}

vec3 samplePortalGradient(float t) {
    int count = gradientColorCount;
    if(count <= 1)
        return gradientColor0;

    float scaled = fract(t) * float(count);
    int section = int(floor(scaled));
    float blend = smoothstep(0., 1., fract(scaled));
    int nextSection = int(mod(float(section + 1), float(count)));
    return mix(gradientColorAt(section), gradientColorAt(nextSection), blend);
}

void main() {
    if(clipDistance < 0.)
        discard;

    gl_FragDepth = gl_FragCoord.z - 0.00001 * gl_FragCoord.w;
    vec4 sourceColor = texture2D(texture, texCoord);

    if(gradientSpinOverride != 0) {
        vec2 centeredUv = texCoord - vec2(0.5, 0.5);
        float angle = atan(centeredUv.y, centeredUv.x);
        float positionAroundPortal = angle / 6.28318530718 + 0.5;
        vec3 gradientColor = samplePortalGradient(positionAroundPortal * gradientRepeats + gradientTime);
        float sourceIntensity = max(max(sourceColor.r, sourceColor.g), sourceColor.b);
        gl_FragColor = vec4(gradientColor * sourceIntensity, sourceColor.a);
    } else if(tintOverride != 0) {
        float sourceIntensity = max(max(sourceColor.r, sourceColor.g), sourceColor.b);
        gl_FragColor = vec4(tintColor * sourceIntensity, sourceColor.a);
    } else {
        gl_FragColor = sourceColor;
    }

    if(gl_FrontFacing)
        gl_FragColor.a *= smoothstep(0., 1., (intensity - 2.) / 2.);
}
