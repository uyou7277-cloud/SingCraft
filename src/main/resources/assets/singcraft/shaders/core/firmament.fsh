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

// A rotating octave basis keeps the cloud detail from lining up with the grid.
float vapor(vec2 p) {
    float sum = 0., weight = .49;
    for (int i=0; i<6; i++) {
        vec2 cell = floor(p);
        vec2 f = fract(p);
        f = f*f*(3.-2.*f);
        vec4 n = dot(cell, vec2(1.,157.)) + vec4(0.,1.,157.,158.);
        n = fract(n * .1031);
        n *= n + 33.33;
        n = fract(n * (n+n));
        vec2 pair = mix(n.xz,n.yw,f.x);
        sum += weight * mix(pair.x,pair.y,f.y);
        p = mat2(1.63,1.22,-1.22,1.63) * p + 7.3;
        weight *= .52;
    }
    return sum;
}

// Two wind speeds and a second density sample toward the light give the banks
// depth. Fade out the projected layers before the vanishing point.
vec3 cloudDeck(vec3 sky, vec3 d, vec3 light, float t, vec3 shade, vec3 rim) {
    if (d.y <= -.035) return sky;
    vec2 plane = d.xz / (d.y + .14);
    vec2 wind = vec2(.021, .006)*t;
    float cirrus = vapor(plane * vec2(.84,3.8) + wind*.56 + 23.);
    sky = mix(sky,rim,.36*smoothstep(.48,.8,cirrus)*smoothstep(0.,.26,d.y));
    vec2 p = plane*1.65 + wind;
    float fold = vapor(p*1.8 - wind*.48);
    p += .65*fold;
    float mass = vapor(p) + .21*(fold-.5);
    float angle = max(0.,dot(d,light));
    float edge = mass - .53 + .11*exp(-max(0.,d.y)*7.) - .12*pow(angle,22.);
    float opacity = smoothstep(-.044,.045,edge) * smoothstep(-.035,.10,d.y);
    if (opacity > 0.) {
        float shadow = vapor(p + .13*normalize(light.xz));
        float glow = clamp(.54 - 2.5*edge + 2.8*(mass-shadow),0.,1.);
        vec3 cloud = mix(shade*(.73+.54*fold),rim,glow*(.36+.64*angle));
        cloud += rim*.38*pow(angle,9.)*exp(-abs(edge)*24.);
        sky = mix(sky,cloud,opacity*.96);
    }
    return sky;
}

vec3 golden(vec3 d, float t) {
    vec3 sun = normalize(vec3(.26 + .09*sin(.025*t),.17+.035*sin(.044*t),1.));
    float r = length(d-sun);
    float h = max(0.,d.y);
    vec3 sky = mix(vec3(1.,.51,.29),vec3(.87,.41,.49),smoothstep(.0,.36,h));
    sky = mix(sky,vec3(.19,.28,.59),smoothstep(.19,.91,h));
    sky += vec3(.24,.33,.06)*exp(-r*2.7) + vec3(.06,.08,.05)*exp(-h*12.);
    sky += vec3(.44,.33,.25)*exp(-r*7.);
    sky = mix(sky,vec3(1.,1.,.88),1.-smoothstep(.078,.081,r));
    sky = cloudDeck(sky,d,sun,t,vec3(.28,.18,.38),vec3(1.,.68,.37));
    sky += vec3(.42,.22,.075)*exp(-r*4.5);
    return mix(sky,vec3(.30,.16,.35),smoothstep(.0,.58,-d.y));
}

// Each star is a tiny ball in a 3D lattice cut by the viewing sphere. The
// larger ones get a soft halo and a slow, individually phased twinkle.
vec3 starLayer(vec3 grid, float t, float halo) {
    vec3 cell = floor(grid);
    vec3 jitter = vec3(hash3(cell),hash3(cell+8.),hash3(cell-17.));
    float seed = fract(jitter.x*71.);
    vec3 delta = fract(grid)-.5-.54*(jitter-.5);
    float rr = dot(delta,delta);
    float bright = smoothstep(.60,1.,seed);
    float flicker = .77+.23*sin(t*(.7+seed)+seed*726.);
    float width = length(fwidth(grid));
    float focus = 1./(1.+10.*width*width);
    float point = focus*exp(-rr*138.*focus) + halo*exp(-rr*46.);
    vec3 tint = mix(vec3(.58,.8,1.),vec3(1.,.80,.58),fract(27.*seed));
    return tint*bright*flicker*point;
}

vec3 starlight(vec3 d, float t) {
    return starLayer(d*48.,t,.27)*1.6 + starLayer(d*126.,t,0.);
}

float meteor(vec3 d, float t) {
    float cycle = t/4.7;
    float age = fract(cycle)*4.7;
    if (age>1.5) return 0.;
    float azimuth = floor(cycle)*2.4 - .8;
    vec3 start = vec3(sin(azimuth),.78+.22*sin(azimuth*3.),cos(azimuth));
    vec3 travel = vec3(cos(azimuth),-.62,-sin(azimuth));
    vec3 normal = normalize(cross(start,travel));
    vec3 head = normalize(start+travel*age);
    float behind = dot(d,cross(head,normal));
    float across = dot(d,normal);
    float trail = smoothstep(-.004,.003,behind)*exp(-abs(behind)*8.);
    float line = exp(-abs(across)*900.) + .12*exp(-abs(across)*110.);
    float spark = 1.6*exp(-length(d-head)*220.);
    return (spark+line*trail)*smoothstep(0.,.16,age)*(1.-smoothstep(.8,1.5,age))
            *smoothstep(.65,.9,dot(d,head));
}

vec3 moonrise(vec3 d, float t) {
    vec3 moon = normalize(vec3(-.32+.08*sin(.029*t),.41+.06*sin(.037*t),1.));
    float r = length(d-moon);
    float h = max(0.,d.y);
    vec3 sky = vec3(.022,.035,.126) + vec3(.085,.18,.345)*exp(-h*2.7)
             + vec3(.57,.21,.17)*exp(-h*10.);
    sky += (starlight(d,t) + vec3(.72,.90,1.)*meteor(d,t))*smoothstep(.01,.36,h);
    sky += vec3(.13,.41,.72)*exp(-4.8*r) + vec3(.4,.6,.7)*exp(-abs(r-.118)*41.);
    if (r < .121) {
        vec3 right = normalize(cross(moon,vec3(0,1,0)));
        vec2 uv = vec2(dot(d,right),dot(d,cross(right,moon)))/.118;
        vec3 n = vec3(uv,sqrt(max(0.,1.-dot(uv,uv))));
        float rock = clouds(n*4.8+3.);
        float maria = smoothstep(.46,.61,rock+.21*(clouds(n*19.)-.5));
        float phase = smoothstep(-.03,.22,dot(n,normalize(vec3(-.85,.35,.47))));
        vec3 surface = mix(vec3(.19,.39,.61),vec3(.94,.98,1.),phase);
        surface *= 1.02 - .19*maria + .1*rock;
        sky = mix(surface,sky,smoothstep(.117,.120,r));
    }
    sky += vec3(.19,.30,.34)*exp(-abs(r-.118)*75.);
    sky = cloudDeck(sky,d,moon,t*.77+140.,vec3(.046,.060,.18),vec3(.37,.64,1.));
    return mix(sky,vec3(.045,.037,.14),smoothstep(.0,.46,-d.y));
}

float ringOpacity(float r, float pixel) {
    float aa = max(.015,pixel*.5);
    float mainRing = smoothstep(1.23,1.52,r)*(1.-smoothstep(1.805-aa,1.805+aa,r));
    float outer = smoothstep(1.865-aa,1.865+aa,r)*(1.-smoothstep(2.11-aa,2.11+aa,r));
    // Drop individual bands as they become narrower than a pixel.
    vec3 frequency = vec3(39.,75.,191.);
    vec3 bands = sin(r*frequency)*(1.-smoothstep(1.,3.,frequency*pixel));
    float grain = dot(bands,vec3(.07,.07,.04));
    return (mainRing+.65*outer)*(.78+grain) + .004/aa*exp(-abs(r-2.19)/aa);
}

vec3 orbit(vec3 d, float t) {
    float haze = exp(-abs(d.y)*4.);
    vec3 sky = vec3(.013,.029,.084) + vec3(.09,.44,.49)*haze;
    float dust = clouds(d*4.+vec3(.012*t,0,0));
    float lane = dot(d,normalize(vec3(-.44,1.,-.24)))+.36*(dust-.5);
    float belt = exp(-abs(lane)*6.);
    float knots = clouds(d*13.+dust*3.+vec3(0,.01*t,0));
    sky += mix(vec3(.14,.28,.54),vec3(.35,.91,.77),dust)
         * belt * (.07+1.25*smoothstep(.35,.8,knots)*dust);
    sky += starlight(d,t)*(.78+belt);

    // Work in planet radii, with the local x axis along the line of nodes.
    vec3 center = normalize(vec3(.22+.12*sin(.023*t),.47+.05*sin(.033*t),1.));
    vec3 right = normalize(cross(center,vec3(0,1,0)));
    vec3 up = cross(right,center);
    vec2 p = mat2(.94,-.342,.342,.94)*vec2(dot(d,right),dot(d,up))/.225;
    float r = length(p);
    vec3 pole = normalize(vec3(0,1.,.285+.06*sin(t*.046)));
    vec3 ring = vec3(p,-p.y*pole.y/pole.z);
    float ringRadius = length(ring);
    float pixel = fwidth(ringRadius);
    if (dot(d,center) < .8) return sky;
    vec3 light = normalize(vec3(-.88,.44,.19));
    float rim = exp(-abs(r-1.)*13.);
    sky += vec3(.23,.66,.68)*(.19*exp(-abs(r-1.)*3.)+.68*rim);
    if (r<1.01) {
        vec3 n = vec3(p,sqrt(max(0.,1.-r*r)));
        float latitude = dot(n,pole);
        vec2 flow = vec2(n.x*2.+t*.047,latitude*13.);
        float swirl = vapor(flow);
        float bands = vapor(vec2(.7*swirl,latitude*31.+swirl));
        vec3 gas = mix(vec3(.12,.39,.48),vec3(.98,.87,.69),bands);
        gas += vec3(.18,.096,.06)*sin(latitude*19.+swirl*2.);
        float diffuse = sqrt(max(0.,dot(n,light)));
        float shadowDist = -latitude/dot(pole,light);
        if (shadowDist>0.) diffuse *= 1.-.66*ringOpacity(length(n+light*shadowDist),.05);
        vec3 planet = gas*(.11+diffuse) + vec3(.025,.079,.13);
        planet += vec3(.35,.82,.91)*rim*(.29+diffuse);
        sky = mix(planet,sky,smoothstep(.995,1.005,r));
    }

    // The projected ring plane passes behind the far limb and in front of
    // the near one. Test the path to the sun for the planet's cast shadow.
    if (r>1. || ring.z>0.) {
        float shadow = (1.-smoothstep(.85,1.09,length(cross(ring,light))))
                     * step(dot(ring,light),0.);
        vec3 ice = mix(vec3(1.,.82,.59),vec3(.19,.32,.38),shadow);
        sky = mix(sky,ice,ringOpacity(ringRadius,pixel));
    }
    return sky;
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
    else if(theme==5) c=rift(d,t);
    else if(theme==6) c=golden(d,t);
    else if(theme==7) c=moonrise(d,t);
    else c=orbit(d,t);
    fragColor=vec4(clamp(c,0.,1.),1.);
}
