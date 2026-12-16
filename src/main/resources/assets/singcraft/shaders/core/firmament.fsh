#version 330
#extension GL_ARB_separate_shader_objects : require
layout(location = 0) in vec3 sightline;
layout(location = 1) flat in vec2 clockAndTheme;
layout(location = 0) out vec4 fragColor;

// Sample in three dimensions so the horizon, cube edges and both poles are continuous.
float hash3(vec3 p) {
    p = fract(p * vec3(.1031, .1030, .0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise3(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec2 z = vec2(0,1);
    return mix(mix(mix(hash3(i), hash3(i+z.yxx), f.x),
                   mix(hash3(i+z.xyx), hash3(i+z.yyx), f.x), f.y),
               mix(mix(hash3(i+z.xxy), hash3(i+z.yxy), f.x),
                   mix(hash3(i+z.xyy), hash3(i+z.yyy), f.x), f.y), f.z);
}

float clouds(vec3 p) {
    float n = 0.0, a = .53;
    for (int i = 0; i < 4; ++i) {
        n += a * noise3(p);
        p = p.yzx * 2.07 + vec3(4.2, 7.1, 1.9);
        a *= .5;
    }
    return n;
}

float stars(vec3 d, float time) {
    vec3 grid = d * 158.0;
    float seed = hash3(floor(grid));
    vec3 delta = fract(grid) - .5;
    float point = max(0.0, 1.0 - dot(delta,delta)*13.0);
    return step(.81,seed) * point*point * (.74+.26*sin(time*(.6+seed)+seed*258.0));
}

vec3 aurora(vec3 d, float t) {
    vec3 col = mix(vec3(.012,.020,.085),vec3(.040,.12,.17), 1.0-abs(d.y));
    col += stars(d,t)*vec3(.7,.85,1);
    for(int k=0;k<3;k++) {
        float layer=float(k);
        float wave = .45*sin(3.4*d.x+2.6*d.z+t*.15+layer)
                   + .15*sin(7.5*d.z-t*.21+layer*.8);
        float h = d.y - wave + .46-layer*.34;
        float curtain = exp(-abs(h)*(h<0.0?28.0:7.5));
        float strands = noise3(vec3(d.x*65.0,d.z*65.0,layer+t*.19));
        vec3 pigment = mix(vec3(.05,.96,.62),vec3(.58,.21,.94),
                           smoothstep(-.1,.38,h+.18*d.x+layer*.055));
        col += pigment * curtain * (.27+.75*strands);
    }
    return col;
}

vec3 eclipse(vec3 d,float t) {
    vec3 sun = normalize(vec3(.30+.035*sin(t*.07),.23,1.));
    float r = length(d-sun);
    float gas = clouds(d*5.0+vec3(t*.054,0,0));
    float veil = clouds(d*11.0+gas*2.8);
    vec3 col = mix(vec3(.09,.023,.075),vec3(.76,.19,.065),gas*gas + .23*(1.0-abs(d.y)));
    col += vec3(.60,.19,.04)*smoothstep(.42,.73,veil);
    vec3 rays = (d-sun)/max(r,.001);
    float jet = noise3(rays*16.0+vec3(0,t*.09,0));
    float corona = exp(-abs(r-.119)*(8.0+24.0*jet));
    col += vec3(1.0,.52,.12)*corona + vec3(1,.85,.56)*exp(-abs(r-.119)*270.0);
    return mix(vec3(.031,.012,.033),col,smoothstep(.109,.120,r));
}

vec3 tempest(vec3 d,float t) {
    vec3 pole=normalize(vec3(-.30,.51,.80));
    float h=dot(d,pole);
    float twist=4.8*h+t*.095;
    vec3 spiral=d*cos(twist)+cross(pole,d)*sin(twist)+pole*h*(1.0-cos(twist));
    float cloud=clouds(spiral*4.8+vec3(0,0,t*.038));
    float fine=clouds(spiral*11.0+cloud*2.7);
    vec3 tangent=normalize(cross(pole,vec3(0,1,0)));
    vec2 plane=vec2(dot(spiral,tangent),dot(spiral,cross(pole,tangent)));
    float spiralArms=sin(3.*atan(plane.y,plane.x+.00001)+5.*cloud)
                   * smoothstep(.02,.28,length(plane));
    float ridge=smoothstep(.22,.77,.6*cloud+.4*fine+.095*spiralArms);
    vec3 col=mix(vec3(.022,.029,.095),vec3(.30,.50,.71),ridge);
    col+=vec3(.28,.17,.34)*pow(ridge,3.0);
    col*=1.0-.84*smoothstep(.967,.994,h);
    float pulse=pow(max(0.,sin(t*.88+1.4*sin(t*.33))),18.);
    return col+vec3(.33,.48,.75)*pulse*smoothstep(.48,.75,fine);
}

vec3 nebula(vec3 d,float t) {
    float mist=clouds(d*3.4+vec3(t*.031,0,0));
    float filament=clouds(d*9.0+vec3(mist*4.9,0,t*.042));
    float lane=dot(d,normalize(vec3(.59,1.,-.35)))+.9*(mist-.48);
    float belt=exp(-abs(lane)*3.1);
    float density=belt*smoothstep(.18,.83,filament);
    vec3 col=vec3(.017,.009,.072)+vec3(.18,.045,.31)*mist;
    col+=mix(vec3(.93,.15,.64),vec3(.085,.70,1.),smoothstep(.36,.65,mist))*density*1.6;
    col+=vec3(.86,.69,.95)*belt*pow(filament,4.)*2.4;
    return col+stars(d,t)*vec3(.94,.89,1.);
}

vec3 rift(vec3 d,float t) {
    float turbulence=clouds(d*5.0+vec3(0,t*.039,0));
    float field=noise3(d*3.4+vec3(turbulence*1.6,t*.027,1.6))-.49;
    float edge=abs(field);
    vec3 smoke=mix(vec3(.048,.012,.041),vec3(.32,.041,.048),turbulence);
    float flicker=.8+.2*sin(4.*d.z+t*1.23);
    return smoke+flicker*(vec3(.90,.16,.024)*exp(-edge*19.)
                         +vec3(1.,.70,.18)*exp(-edge*104.));
}

void main() {
    vec3 d=normalize(sightline);
    float t=clockAndTheme.x;
    int theme=int(clockAndTheme.y+.5);
    vec3 c;
    if(theme==1) c=aurora(d,t);
    else if(theme==2) c=eclipse(d,t);
    else if(theme==3) c=tempest(d,t);
    else if(theme==4) c=nebula(d,t);
    else c=rift(d,t);
    fragColor=vec4(clamp(c,0.,1.),1.);
}
