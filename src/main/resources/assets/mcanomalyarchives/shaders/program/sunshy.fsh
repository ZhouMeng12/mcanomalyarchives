#version 150
uniform sampler2D DiffuseSampler;
uniform float Influence;
uniform float Time;
uniform vec2 OutSize;
in vec2 texCoord;
out vec4 fragColor;
void main(){
    vec2 px=1.0/OutSize;
    float edge=smoothstep(.15,.68,length(texCoord-.5));
    // Fine unstable outlines, without moving the player's actual camera or aiming direction.
    vec2 uv=clamp(texCoord+vec2(sin(texCoord.y*950.0+Time*19.0)*.0011,sin(Time*3.1)*.00045)*Influence,px,1.0-px);
    vec3 original=texture(DiffuseSampler,texCoord).rgb;
    vec2 offset=px*(1.6+edge*4.0)*Influence;
    vec3 c=texture(DiffuseSampler,uv).rgb*.4;
    c+=(texture(DiffuseSampler,uv+vec2(offset.x,0)).rgb+texture(DiffuseSampler,uv-vec2(offset.x,0)).rgb+texture(DiffuseSampler,uv+vec2(0,offset.y)).rgb+texture(DiffuseSampler,uv-vec2(0,offset.y)).rgb)*.15;
    // Keep a pale grey sky, but crush textured ground into black patches and sickly yellow-green.
    // A uniform dark green multiply lost this defining contrast in the previous version.
    float luminance=dot(c,vec3(.299,.587,.114));
    float foliage=smoothstep(.012,.075,c.g-max(c.r,c.b));
    float visibility=mix(pow(smoothstep(.29,.59,luminance),1.65),pow(smoothstep(.18,.43,luminance),1.8),foliage);
    vec3 sky=vec3(luminance)*vec3(.91,.96,1.05);
    vec3 green=vec3(c.r*.47,c.g*.84,c.b*.19);
    c=mix(sky,green,foliage)*visibility*.67;
    c*=1.0-edge*.22;
    float noise=fract(sin(dot(gl_FragCoord.xy+floor(Time*16.0),vec2(12.9898,78.233)))*43758.5453)-.5;
    c=max(c+noise*.007,vec3(0));
    fragColor=vec4(mix(original,c,clamp(Influence,0.0,1.0)),1.0);
}
