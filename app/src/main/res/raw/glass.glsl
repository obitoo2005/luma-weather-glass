#version 300 es
precision highp float;
uniform sampler2D scene;
uniform vec2 resolution, finger, state;
uniform vec3 layoutInfo;
uniform vec4 rect, effects;
uniform float radius, joinAmount;
uniform int quality, appearance;
out vec4 color;

vec2 skyUV(vec2 uv) {
    float t = effects.x;
    if(appearance>0){
        uv += vec2(.013*sin(t*.56+uv.y*6.)+.013*effects.y,.026*sin(t*.45+uv.x*4.));
        return uv;
    }
    float lake = smoothstep(.537,.55,uv.y);
    float ripple = sin(uv.y*650. + t*1.5 + uv.x*6.) + .65*sin(uv.y*355. - t*2.1);
    uv.x = .5+(uv.x-.5)*.967 + effects.y*.013 + lake*ripple*.004;
    uv.y += lake*ripple*.0016;
    uv.x += .008*sin(t*.23)*max(0.,1.-uv.y*2.8);
    return uv;
}
float rounded(vec2 p,vec2 b,float r) {
    vec2 q=abs(p)-b+r;
    float body = min(max(q.x,q.y),0.)+length(max(q,0.))-r;
    if(joinAmount<0.) return body;
    // A smooth union lets the search lens flow into the dock while it is pressed.
    float orb = length(p-vec2(b.x+45.,0.))-33.-2.*joinAmount;
    float k = 6.+36.*joinAmount;
    float u = clamp(.5+.5*(orb-body)/k,0.,1.);
    return mix(orb,body,u)-k*u*(1.-u);
}
void main(){
    vec2 pixel = vec2(gl_FragCoord.x,resolution.y-gl_FragCoord.y);
    vec2 uv = pixel/resolution;
    vec2 p = (pixel-layoutInfo.xy)/layoutInfo.z;
    if(radius<0.){
        vec3 base = textureLod(scene,skyUV(uv),0.).rgb;
        if(effects.w>0.){
            vec2 grid = (uv+vec2(uv.y*.17,-effects.x*.62))*vec2(51.,8.);
            float drop = fract(sin(dot(floor(grid),vec2(41.3,37.9)))*4217.);
            vec2 d = abs(fract(grid)-.5);
            base += step(.74,drop)*(1.-smoothstep(.0,.04,d.x))*(1.-smoothstep(.0,.21,d.y))*.35;
        }
        color=vec4(base,1.);
        return;
    }
    vec2 touch = p-finger;
    float pressure=state.x*exp(-dot(touch,touch)/6900.);
    vec2 a = (p-rect.xy)*(1.-pressure*.023);
    vec2 b = rect.zw;
    float dist = rounded(a,b,radius);
    float aa = .86/layoutInfo.z;
    float shadow = (1.-smoothstep(-3.,12.,rounded(a-vec2(0.,3.),b,radius)))*.24;
    if(dist > aa){color=vec4(.028,.038,.12,shadow);return;}
    vec2 normal = normalize(vec2(rounded(a+vec2(.4,0.),b,radius)-dist,
        rounded(a+vec2(0.,.4),b,radius)-dist)+.00001);
    float rim=exp(min(0.,dist)*.14);
    float lens=pow(rim,1.1)*(20.+pressure*13.);
    vec2 uvStep=layoutInfo.z/resolution;
    vec2 pos = skyUV(uv - (normal*lens+a*.036+touch*pressure*.24)*uvStep);
    float blur = (1.-rim)*(.85+effects.z*3.3);
    vec3 c=textureLod(scene,pos,blur).rgb;
    if(quality>0){
        vec2 offset=normal*uvStep*rim*1.7;
        c.r=textureLod(scene,pos+offset,blur).r;
        c.b=textureLod(scene,pos-offset,blur).b;
        if(quality>1){
            vec2 spread = vec2(1.8,1.2)*uvStep*blur;
            c = .5*c+.25*(textureLod(scene,pos+spread,blur).rgb+textureLod(scene,pos-spread,blur).rgb);
        }
    }
    float luma=dot(c,vec3(.2126,.7152,.0722));
    c=mix(vec3(luma),c,1.16);
    float sweep = pow(max(0.,cos(a.x*.015+a.y*.009-effects.x*.85-effects.y)),6.);
    if(appearance==1) {
        c=mix(c,vec3(1.),.18+.42*effects.z);
        c-=vec3(.125,.093,.045)*(.54+.39*a.y/b.y+.65*rim+state.y*.55);
        c+=.032*sweep;
    } else if(appearance==2) {
        c=vec3(.055+.062*effects.z+.023*sweep+.043*rim-.032*a.y/b.y+.14*state.y);
    } else {
        c=mix(c,vec3(.05,.075,.17),.13+effects.z*.37+luma*.28);
        c+=vec3(.073,.093,.123)*(1.-.39*a.y/b.y)+state.y*vec3(.15,.20,.25);
        c+=.031*sweep;
    }
    vec2 light=normalize(vec2(-.56+effects.y*.9,-.85));
    float shine=pow(abs(dot(normal,light)),3.);
    float edge=1.-smoothstep(.15,1.25,-dist);
    c+=edge*(.19+.58*shine+.1*sweep) + pow(rim,2.)*(.035+.19*shine);
    c+=.055*rim*max(0.,normal.y);
    c+=pressure*.19;
    color=vec4(c,1.-smoothstep(-aa,aa,dist));
}
