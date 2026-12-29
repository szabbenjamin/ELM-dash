precision highp float;
varying vec3 eye;
varying vec3 n;
varying vec3 p;
varying float id;
float strip(float x, float size, float feather) {
    return 1.0-smoothstep(size,size+feather,abs(x));
}
// Analytic silhouettes behind the tinted panes, in car space.
// Intersect the viewing ray with the upholstery and the opposite window.
uniform vec3 camera;
uniform vec3 paint;
uniform float rearTint;
uniform vec2 lights; // x: headlamps and tail lamps, y: current hazard phase
uniform sampler2D plate;
uniform vec2 size;
float cushion(vec3 ray, vec3 center, vec3 radius) {
    vec3 a = (center-p)/radius;
    vec3 b = ray/radius;
    float t = clamp(dot(a,b)/dot(b,b),0.,3.2);
    vec3 delta = a-b*t;
    vec3 rounded = delta*delta;
    return 1.-smoothstep(.61,1.24,dot(rounded,rounded));
}
float interior() {
    vec3 ray = normalize(p-camera);
    vec3 farSide = p + ray*((sign(ray.z)*.69-p.z)/(ray.z+.00001));
    float sideWindow = strip(farSide.x-.47,.93,.018)*strip(farSide.y-1.189,.185,.011)
        *smoothstep(.047,.06,abs(farSide.x-.37))*smoothstep(.05,.07,abs(farSide.x-1.16));
    float paneX = ray.x > 0. ? 1.65 : -.59;
    vec3 farEnd = p + ray*((paneX-p.x)/(ray.x+.00001));
    float windscreen = strip(farEnd.y-1.19,.154,.017)*strip(farEnd.z,.59,.017);
    sideWindow *= 1. - .82 * rearTint * step(.388, farSide.x);
    windscreen *= 1. - .82 * rearTint * step(0., paneX);
    float seat = 0.;
    for(int k=0;k<2;k++) {
        float z = float(k)*.76-.38;
        seat = max(seat,cushion(ray,vec3(.182,1.147,z),vec3(.059,.09,.127)));
        seat = max(seat,cushion(ray,vec3(.111,.831,z),vec3(.102,.216,.224)));
        seat = max(seat,cushion(ray,vec3(1.121,1.101,z),vec3(.052,.073,.125)));
        seat = max(seat,cushion(ray,vec3(1.062,.816,z),vec3(.094,.205,.28)));
    }
    seat=max(seat,cushion(ray,vec3(-.333,1.314,0.),vec3(.026,.034,.105)));
    return .013+.086*max(sideWindow,windscreen)*(1.-seat)-.009*seat;
}
const vec3 warm = vec3(1.,.86,.62);
const vec3 amber = vec3(1.,.44,.016);
const vec3 rear = vec3(1.,.048,.015);
float falloff(vec2 d) {
    return exp(-dot(d,d));
}
void main() {
    // Additive lens bloom, gated by viewing direction as well as the depth test.
    if (id > 16.5) {
        vec2 uv = gl_PointCoord * 2. - 1.;
        float r2 = dot(uv,uv);
        float face = smoothstep(-.06,.87,dot(normalize(n),normalize(eye)));
        float strength = face * (id < 18.5 ? lights.x : lights.y);
        vec3 hue = id < 17.5 ? warm : id < 18.5 ? rear : amber;
        float core = .48*exp(-r2*19.) + .18*exp(-r2*4.6);
        float streak = .11*falloff(uv*vec2(1.9,37.));
        float a = strength*(core+streak)*max(0.,1.-r2);
        gl_FragColor = vec4(hue*a, a);
        return;
    }
    if (abs(id-12.)<.25) {
        vec2 d = abs(p.xz);
        vec2 r = max(d - vec2(1.34,.45), vec2(0.));
        float a = exp(-dot(r,r)*3.65);
        vec2 contact = vec2((min(abs(p.x+1.125),abs(p.x-1.355)))*4.3,(d.y-.707)*6.5);
        float wheel = exp(-dot(contact,contact));
        vec2 xy=gl_FragCoord.xy/size;
        float fade = smoothstep(0.,.094,xy.y)*smoothstep(0.,.072,min(xy.x,1.-xy.x));
        // Local reflections on the floor, fading before the edge of the transparent surface.
        float head = falloff((vec2(p.x,d.y)-vec2(-2.19,.60))*vec2(1.36,1.96));
        float tail = falloff((vec2(p.x,d.y)-vec2(2.04,.67))*vec2(3.2,3.8));
        float turn = falloff((d-vec2(1.94,.76))*vec2(3.6,3.6));
        float frontView = smoothstep(-.28,.52,-camera.x*.13);
        float backView = smoothstep(-.28,.52,camera.x*.13);
        float visibleEnd = p.x < 0. ? frontView : backView;
        vec3 pool = lights.x*(warm*.42*head*frontView + rear*.27*tail*backView)
            + lights.y*amber*.235*turn*visibleEnd;
        float alpha = min(.96,a*.86+wheel*.75+pool.r);
        gl_FragColor=fade*vec4(pool,alpha);
        return;
    }
    vec3 v = normalize(eye);
    vec3 N = normalize(n);
    if(dot(N,v)<0.) N = -N;
    vec3 ref = reflect(-v,N);
    float edge = pow(1.-clamp(dot(N,v),0.,1.),4.);
    float key = max(0.,dot(N,normalize(vec3(-.55,.8,.42))));
    float fill = max(0.,dot(N,normalize(vec3(.79,.34,-.6))));
    float sky = .5+.5*N.y;
    float bounce = smoothstep(.055,.48,p.y);
    float light = .34+.54*key+.2*fill+.24*sky;
    float softbox = strip(ref.y-.67+.24*ref.x,.085,.16)*strip(ref.x+.34,.53,.2);
    float bar = strip(ref.y-.36+.1*ref.x,.018,.036)*strip(ref.x-.28,.47,.21);
    float rim = strip(ref.x-.84,.07,.17)*smoothstep(.0,.48,ref.y);
    float reflection = softbox*.7+bar*.78+rim*.84;
    float horizon = smoothstep(-.05,.08,ref.y);
    float band = strip(ref.y-.13,.06,.12);
    vec3 tint = vec3(.82,.92,1.);
    vec3 c;
    if(id<.5) {
        // Body paint, clear coat and soft studio reflections.
        float side = max(0.,dot(N,normalize(vec3(.64,.32,.88))));
        float illumination = .39+.203*key+.108*fill+.22*side+.074*sky+.102*horizon;
        float door = smoothstep(.71,.79,abs(p.z))*strip(p.x-.08,1.01,.22);
        float arc = p.y-.565+.089*(p.x+.48)*(p.x+.48);
        illumination+=door*(.042*strip(arc+.054,.03,.127)-.046*strip(arc-.071,.024,.094));
        illumination+=.069*strip(p.y-.472,.046,.16);
        illumination-=.07*strip(p.x+1.6,.1,.36)*smoothstep(.61,.78,p.y);
        float sill = .09*strip(p.y-.34,.034,.1);
        c=paint*(illumination-sill)+vec3(.008+.014*key);
        vec3 gloss=vec3(.72)+.28*paint;
        c*=.81+.19*bounce;
        float stripe = strip(ref.y-.31-.26*ref.x,.041,.19);
        c+=gloss*(reflection*.16+stripe*.10)*(.69+edge);
        c+=tint*(edge*.212+.022*band+.023*horizon);
        c+=tint*.031*door*strip(arc,.008,.047);
        // Long, diffused studio lights follow the rounded door and fender normals.
        c+=(vec3(.067)+paint*.051)*strip(ref.y-.32+.05*ref.x,.033,.15)
            *smoothstep(.41,.78,abs(p.z));
        c+=(vec3(.117)+paint*.078)*strip(ref.y-.54+.17*ref.x,.011,.094)
            *smoothstep(.54,.91,p.y);
        float highlight = strip(abs(p.z)-(.573+.15*(p.x+1.21)),.006,.042);
        c+=(vec3(.082)+paint*.088)*highlight*strip(p.x+1.41,.272,.2)*smoothstep(.69,.86,p.y);
        c+=(vec3(.107)+paint*.133)*pow(max(0.,dot(ref,normalize(vec3(-.4,.62,.65)))),24.);
        c+=(gloss*.24)*pow(max(0.,dot(ref,normalize(vec3(.76,.57,.29)))),52.);
    } else if(id<1.5) {
        float gradient = smoothstep(.96,1.56,p.y);
        float tilt = p.z + p.x*.45 + p.y*.77 + .46*ref.x;
        c=vec3(.031,.041,.058)+tint*(.11*gradient+.185*edge+.117*reflection);
        c+=vec3(.136,.163,.189)*smoothstep(-.35,1.,ref.y);
        if(p.y>.93 && abs(p.z)<.83) c+=vec3(.972,1.,.988)*interior();
        c+=tint*(.076*strip(tilt-.71,.158,.046)+.033*strip(tilt-.487,.028,.021));
        c+=tint*.044*strip(ref.y-.15,.05,.22);
        // x=.388 runs under the middle pillar over the full height of the side glass.
        // Tint behind that pillar only. Keep the sky and strip reflections on the film.
        vec3 smoked = vec3(.009,.013,.021) + c*.23 + tint*(.054*reflection+.036*edge);
        c=mix(c,smoked,rearTint*step(.388,p.x));
    } else if(id<2.5) {
        c=vec3(.073,.081,.099)*light+tint*(.045*reflection+.055*edge);
    } else if(id<3.5) {
        c=vec3(.073,.076,.085)*(.52+light*.755)+tint*(.064*reflection+.114*edge+.051*max(0.,N.y));
    } else if(id<5.5) {
        float a = .35+.31*sky+.146*key+.081*band+.31*reflection+.16*edge;
        if (id<4.5) a+=.19*horizon-.14*strip(ref.y+.17,.065,.09);
        c=vec3(.93,.958,1.)*a;
    } else if(id<6.5) {
        c=vec3(.014,.019,.027);
    } else if(id<7.5) {
        c=vec3(1.,.52,.083)*(.59+.45*light+.044*sin(p.z*392.))+tint*.32*reflection;
        float hotspot = p.x < -1.4 ? strip(abs(p.z)-.63,.042,.118) : .93;
        c=mix(c,vec3(1.,.58+.28*hotspot,.028+.26*hotspot)+.055*reflection,lights.y);
    } else if(id<8.5 || abs(id-15.)<.25) {
        vec2 beam = vec2((abs(p.z)-.541)*8.4,(p.y-.657)*15.);
        float bulb = 1.-smoothstep(.0,1.17,dot(beam,beam));
        float facet = .018*sin(p.z*254.)+.044*cos(p.y*139.+abs(p.z)*12.);
        c=vec3(.714,.724,.729)*(.64+.15*key+facet)+tint*(.31*bulb+.13*reflection+.1*edge+.11*band);
        c+=tint*.125*strip(p.y-.658-.19*(abs(p.z)-.54),.008,.018);
        if (id < 8.5) {
            float hot = falloff(vec2((abs(p.z)-.583)*8.,(p.y-.648)*16.));
            vec3 beamColor = mix(vec3(1.,.829,.542),vec3(1.,.99,.92),hot);
            c=mix(c,beamColor+facet*.5,lights.x*(.72+.28*hot));
        } else {
            // Clear lower lens at the rear, independent of the red running light above it.
            float hot = falloff(vec2((abs(p.z)-.65)*13.,(p.y-.772)*23.));
            c=mix(c,vec3(1.,.54+.34*hot,.01+.25*hot)+.55*facet+.05*reflection,lights.y);
        }
    } else if(id<9.5 || abs(id-16.)<.25) {
        c=vec3(.71,.018,.037)*(.71+key*.67+.061*sin(p.y*345.))+tint*(.42*reflection+.194*strip(p.y-.936,.012,.021));
        // The high-mounted stop lamp stays dark with the running lights.
        if (id < 9.5) {
            float hot = falloff(vec2((abs(p.z)-.684)*16.,(p.y-.873)*15.));
            float ribs = .5+.5*sin(p.y*345.);
            float ring = strip(length(vec2((abs(p.z)-.684)*.89,p.y-.873))-.057,.006,.012);
            vec3 running = vec3(.87+.09*ribs+.11*hot,.018+.22*hot+.036*ribs,.012+.091*hot);
            running += vec3(.17,.088,.034)*ring + .12*reflection;
            c=mix(c,running,.91*lights.x);
        }
    } else if(id<10.5) {
        c=vec3(1.,.65,.085)*light+reflection*.35;
    } else if(id<11.5) {
        // The rear plate faces the opposite direction. GLUtils uploads the top row first.
        float center = p.x < 0. ? .392 : .728;
        vec2 uv = vec2(.5-sign(p.x)*p.z/.520, .5-(p.y-center)/.110);
        c=texture2D(plate,uv).rgb*(.79+.18*light);
    } else if(id<13.5) {
        c=vec3(.28,.31,.35)*light+tint*reflection*.2;
    } else {
        c=vec3(.016,.018,.021)+paint*.145;
    }
    c*=.764+.236*bounce;
    gl_FragColor=vec4(c,1.);
}
