"""Generate the original five-door Kalos showroom mesh, no third-party assets.

Run python3 scripts/kalos.py from the repository. Coordinates in metres:
nose at -X, Y up, wheels on the XZ plane. Position, normal and material id
are packed as seven little-endian floats per vertex followed by uint16 indices.
The final ten vertices are lamp centres for a separate, depth-tested glow pass.
"""
from math import sin, cos, pi, sqrt, hypot, exp
from pathlib import Path
import gzip
import struct

PAINT, GLASS, TRIM, TIRE, SILVER, ALLOY, VOID, AMBER, LENS, RUBY, GOLD, PLATE, SHADE, RIM, SEAM = range(15)
REAR_TURN, STOP, HEAD_GLOW, TAIL_GLOW, TURN_GLOW, SIDE_GLOW = range(15,21)
verts, indices, emitters = [], [], []
TAU = pi * 2


def sub(a, b):
    return tuple(x-y for x, y in zip(a, b))


def plus(a, b):
    return tuple(x+y for x, y in zip(a, b))


def mul(a, k):
    return tuple(x*k for x in a)


def unit(v):
    return mul(v, 1 / max(1e-10, hypot(*v)))


def cross(a, b):
    x, y, z = a
    i, j, k = b
    return y*k-z*j, z*i-x*k, x*j-y*i


def mix(a, b, t):
    return a+(b-a)*t


def curve(points, t):
    # Nonuniform cubic Hermite interpolation with shape-preserving slopes.
    if t <= points[0][0]:
        return points[0][1]
    if t >= points[-1][0]:
        return points[-1][1]
    def slope(a, b):
        return (b[1]-a[1])/(b[0]-a[0])
    def tangent(i):
        if i == 0:
            return slope(*points[:2])
        if i == len(points)-1:
            return slope(*points[-2:])
        s, r = slope(*points[i-1:i+1]), slope(*points[i:i+2])
        return 2*s*r/(s+r) if s*r > 0 else 0
    for i, ((x, a), (y, b)) in enumerate(zip(points, points[1:])):
        if t <= y:
            u = (t-x)/(y-x)
            return mix(a, b, u*u*(3-2*u)) + (y-x)*u*(1-u)*((1-u)*tangent(i)-u*tangent(i+1))


def steps(n):
    return [i/n for i in range(n+1)] if isinstance(n, int) else n


def grid(mat, xs, ys, fn):
    xs, ys = steps(xs), steps(ys)
    rows = [[fn(x, y) for x in xs] for y in ys]
    base, w = len(verts), len(xs)
    for j, row in enumerate(rows):
        for i, v in enumerate(row):
            a = sub(row[min(i+1, w-1)], row[max(i-1, 0)])
            b = sub(rows[min(j+1, len(ys)-1)][i], rows[max(j-1, 0)][i])
            verts.append((*v, *unit(cross(a, b)), mat))
            if i and j:
                k = base+j*w+i
                indices.extend((k-w-1, k-w, k, k-w-1, k, k-1))


def tube(mat, points, r, sides=6):
    frames = []
    axis = (0, 0, 1)
    for i, p in enumerate(points):
        d = unit(sub(points[min(i+1, len(points)-1)], points[max(0, i-1)]))
        if hypot(*cross(d, axis)) < .01:
            axis = (0, 1, 0)
        v = unit(cross(d, axis))
        axis = cross(v, d)
        frames.append((axis, v))
    def point(i, a):
        x, y = frames[i]
        return plus(points[i], plus(mul(x, cos(a*TAU)*r), mul(y, sin(a*TAU)*r)))
    grid(mat, range(len(points)), sides, point)


def oval(mat, center, radii, n=14, m=8):
    def point(u, v):
        a, b = u*TAU, (v-.5)*3.135
        return plus(center, (radii[0]*cos(a)*cos(b), radii[1]*sin(b), radii[2]*sin(a)*cos(b)))
    grid(mat, n, m, point)


def panel(mat, mapping, left, right, bottom, top, depth, nx=10, ny=4):
    def point(u, v):
        a, b = (f(v) if callable(f) else f for f in (left, right))
        x = mix(a, b, u)
        lo, hi = (f(x) if callable(f) else f for f in (bottom, top))
        return mapping(x, mix(lo, hi, v), depth)
    grid(mat, nx, ny, point)


def badge(face, y, size):
    for mat, w, dep in [(SILVER, size, .027), (GOLD, size*.84, .030)]:
        panel(mat, face, lambda v: (-1+.22*v)*w, lambda v: (.78+.22*v)*w, y-.16*w, y+.16*w, dep, 6, 1)
        panel(mat, face, -.28*w, .28*w, y-.32*w, y+.32*w, dep+.001, 3, 1)


wheels = [-1.125, 1.355]
front, rear = -1.515, 1.724
radius = .333


def shoulder(x):
    return curve([(front,.749),(-1.35,.802),(-.91,.871),(-.66,.885),(.44,.938),
                  (1.24,.987),(1.54,.99),(rear,.976)], x)


def width(x, y):
    # A continuously rounded cross-section: undercut sill, convex door skin
    # and a rolling shoulder. The flares blend into the skin without a ledge.
    wheel = min(abs(x-w) for w in wheels)
    arch = hypot(wheel,max(0,y-.296))
    flare = .022*exp(-((arch-.363)/.081)**2)+.009*exp(-((arch-.338)/.02)**2)
    crease = .558-.088*(x+.48)**2
    belt = shoulder(x)-.096
    return (curve([(.15,.698),(.19,.745),(.23,.768),(.255,.767),(.38,.806),
                   (.563,.827),(.68,.828),(.755,.822),(.855,.797),(.97,.763),(1.04,.73)], y)
            + flare - .087*max(0,abs(x-.08)-1.11)**2
            + .008*exp(-((y-crease)/.059)**2)*exp(-((x-.1)/1.07)**6)
            + .006*exp(-((y-belt)/.039)**2) + .009*exp(-((y-belt+.065)/.124)**2))


def side(x, y, dep=0):
    return x, y, sign*(width(x, y)+dep)


def top(x, u):
    h = shoulder(x)
    hood = min(1,max(0,(-x-.77)/.74))
    ridge = .76-hood*.155
    # Roll the outer part of the bonnet down over the fenders.
    arc = max(0,1-u*u)
    crown = (.072+.023*hood)*(.56*arc+.44*sqrt(arc))
    # Ease the corner where the light lens and front wing meet.
    roll = .024*exp(-((x-front)/.141)**2)*abs(u)**8*sqrt(arc)
    return x,h+crown+roll+.006*exp(-((abs(u)-ridge)/.094)**2),width(x,h)*u


def end(sign_x, u, y, depth=0):
    x = front if sign_x < 0 else rear
    if sign_x < 0:
        d = curve([(.15,.299),(.2,.373),(.275,.409),(.392,.433),(.461,.428),
                   (.503,.404),(.53,.384),(.61,.353),(.68,.31),(.755,.201),(.815,.11)],y)
        # Bowed belt of the nose rolls into the fenders.
        d *= sqrt(max(0,1-abs(u)**1.99))
    else:
        d = curve([(.15,.115),(.22,.192),(.399,.232),(.48,.227),(.55,.193),
                   (.63,.172),(.804,.16),(.947,.128),(1.04,.086)],y)
        d *= sqrt(max(0,1-abs(u)**2.23))
        d -= .03*exp(-((y-.296)/.047)**2) * max(0,1-(abs(u)/.779)**6)
    return x+sign_x*(d+depth),y,u*(width(x,min(y,shoulder(x)))+depth*.34)


X = sorted(set([mix(front,rear,t) for t in steps(96)]+[w+radius*cos(a*pi) for w in wheels for a in steps(36)]))
for sign in [-1, 1]:
    def joint(x,y):
        return side(x,y,.005)
    # Separate the arch ends so they meet the sills vertically.
    def span(a,b,arch):
        xs = [a]+[x for x in X if a+1e-5<x<b-1e-5]+[b]
        def surface(x,t):
            low = .296+sqrt(max(0,radius**2-(x-arch)**2)) if arch else .157
            return side(x,mix(low,shoulder(x),t))
        grid(PAINT,xs,[0,.04,.08,.1,.12,.15,.22,.28,.36,.41,.47,.52,.57,.62,.68,.73,.79,.84,.88,.91,.94,.97,1],surface)
    start=front
    for wheel in wheels:
        span(start,wheel-radius,None)
        span(wheel-radius,wheel+radius,wheel)
        start=wheel+radius
        def arch_lip(a,t):
            x,y=wheel+radius*cos(a*pi),.296+radius*sin(a*pi)
            return side(x,y,-.021*t*t+.004*sin(t*pi))
        grid(PAINT,40,4,arch_lip)
        grid(VOID,40,1,lambda u,v: (wheel+radius*cos(pi*u),.296+radius*sin(pi*u),
                                   sign*mix(.49,abs(arch_lip(u,1)[2]),v)))
        grid(VOID,40,1,lambda u,v: (wheel+radius*cos(pi*u),mix(.15,.296+radius*sin(pi*u),v),sign*.51))
        for k in [-1,1]:
            grid(VOID,1,1,lambda u,v: (wheel+k*radius,.157+.14*u,sign*mix(.49,width(wheel+k*radius,.157+.14*u),v)))
    span(start,rear,None)
    # Lower door seams and sills, repeaters and two separate handles per side.
    for seam in [[(-.746,.22),(-.773,.41),(-.79,.74),(-.818,.91)],
                 [(.362,.22),(.362,.49),(.355,.77),(.351,.95)],
                 [(.972,.22),(.981,.43),(1.107,.606),(1.245,.722),(1.29,.984)]]:
        tube(SEAM,[joint(mix(a[0],b[0],t),mix(a[1],b[1],t)) for a,b in zip(seam,seam[1:])
                   for t in steps(9)[:-1]]+[joint(*seam[-1])],.0042)
    tube(SEAM,[side(mix(-.746,.972,t),.22,.002) for t in steps(16)],.004)
    tube(PAINT,[side(mix(-.76,.97,t),.195,.006) for t in steps(16)],.013)
    for x in [.187,1.119]:
        y=shoulder(x)-.075
        oval(SEAM,side(x,y,.002),(.093,.047,.012))
        oval(TRIM,side(x,y+.003,.013),(.084,.036,.012))
        oval(TRIM,side(x,y+.016,.027),(.077,.018,.016))
        tube(RIM,[side(x-.066,y+.024,.036),side(x+.063,y+.024,.036)],.003)
    oval(AMBER,side(-.932,.757,.002),(.035,.024,.012))
    emitters.append((*side(-.932,.757,.016),0,0,sign,SIDE_GLOW))
    if sign == -1:
        tube(SEAM,[side(1.47+.075*cos(t*TAU),.822+.075*sin(t*TAU),.004) for t in steps(32)],.004)
# Main deck and hood. The fillets on the leading edge meet the lens borders.
deck_us = [sin(pi*(t-.5)) for t in steps(72)]
for sign in [-1,1]:
    tube(SEAM,[plus(top(mix(front,-.793,t),sign*mix(.827,.91,t)),(0,.002,0)) for t in steps(16)],.0037)
    oval(TRIM,top(-1.06,sign*.391),(.016,.01,.012),8,4)

for sx,x in [(-1,front),(1,rear)]:
    def face(u,y,d=0):
        return end(sx,u,y,d)
    def edge(u):
        if sx>0:
            return top(x,u)[1]
        return curve([(0,.691),(.43,.697),(.532,.722),(.76,.748),(.914,.765),(1,.749)],abs(u))
    def lip(u,v):
        a,b=face(u,edge(u)),top(x,u)
        height=mix(a[1],b[1],v)+(.022+.001*exp(-((abs(u)-.56)/.07)**2))*sin(pi*v)*(1-u*u)
        return mix(a[0],x,v),height,mix(a[2],b[2],v)
    grid(PAINT,deck_us,24,lambda u,v:face(u,mix(.157,edge(u),v)))
    if sx<0:
        # Keep the lip and bonnet in a single grid. Shared vertices along the
        # join give one normal on each side of the transverse highlight.
        def bonnet(u,k):
            return lip(u,k/10) if k<10 else top(mix(front,rear,(k-10)/44),u)
        grid(PAINT,deck_us,range(55),bonnet)
    else:
        grid(PAINT,deck_us,8,lip)
    if sx<0:
        # The T200 nose has a shallow black grille, a narrow chrome bar and
        # swept glass over a separate, tapered amber indicator.
        for mat,w,lo,hi,d in [(SEAM,.435,.543,.682,.006),(RIM,.427,.548,.68,.011),(VOID,.414,.556,.674,.016)]:
            panel(mat,face,lambda v:-w*(.53+.47*v**.48-.047*v**10),lambda v:w*(.53+.47*v**.48-.047*v**10),
                  lambda u:lo+.038*(u/.429)**4,lambda u:hi-.005*u*u,d,28,8)
        for v in [.584,.598,.64,.656]:
            tube(TRIM,[face(.684*(t-.5),v,.018) for t in steps(16)],.003)
        panel(SILVER,face,lambda v:-.347-.042*v,lambda v:.347+.042*v,.603,.635,.022,24,3)
        badge(face,.618,.099)
        for sign in [-1,1]:
            def lamp(u,y,d):
                return face(u*sign,y,d)
            def low(u):
                return .502+.036*(u-.465)+.084*((u-.465)/.54)**3
            def high(u):
                return edge(u)-.004-.011*max(0,(u-.915)/.07)**3
            def left(v):
                return .45+.043*v+.062*v**5+.015*(1-v)**8
            def right(v):
                return .994-.007*v-.058*v**6-.023*(1-v)**5
            panel(TRIM,lamp,left,right,low,high,.009,30,10)
            panel(LENS,lamp,lambda v:left(v)+.012,lambda v:right(v)-.005,
                  lambda u:low(u)+.059,lambda u:high(u)-.009,.016,30,8)
            panel(AMBER,lamp,lambda v:.478-.006*v,lambda v:.962+.025*v,lambda u:low(u)+.008,
                  lambda u:low(u)+.052-.023*((u-.465)/.53)**3,.019,28,3)
            emitters.append((*lamp(.703,.648,.031),*unit((-.94,.04,sign*.34)),HEAD_GLOW))
            emitters.append((*lamp(.769,.558,.034),*unit((-.76,0,sign*.65)),TURN_GLOW))
            for i in range(3):
                tube(SILVER,[lamp(mix(.814,.965-i*.018,t),.634+i*.033+.031*t,.019) for t in steps(10)],.004)
            tube(SEAM,[plus(lip(sign*.826,t),(0,.003,0)) for t in steps(8)],.0038)
            tube(SEAM,[plus(lip(sign*.553*t,0),(0,.002,0)) for t in steps(15)],.0036)
            tube(SEAM,[lamp(.397+.063*t,.188+.314*t,.004) for t in steps(22)],.0035)
            # Insets at each corner of the bumper with partially recessed fog lamps.
            panel(SEAM,lamp,.647,lambda v:.818+.044*v-.025*v**5,
                  lambda u:.211+.44*(u-.647)**2,lambda u:.302+.037*(u-.647),.01,12,4)
            panel(RIM,lamp,.663,lambda v:.806+.039*v-.028*v**5,
                  lambda u:.217+.46*(u-.647)**2,lambda u:.295+.031*(u-.647),.016,12,4)
        panel(VOID,face,lambda v:-.588-.043*v,lambda v:.588+.043*v,
              lambda u:.202+.018*u*u,lambda u:.291+.037*u*u,.009,32)
        for i in range(-4,5):
            tube(TRIM,[face(i*.128,.208,.016),face(i*.128,.299,.017)],.005)
        tube(PAINT,[face(u,.249+.026*u*u,.019) for u in [mix(-.607,.607,t) for t in steps(32)]],.008)
        y=.392
    else:
        for sign in [-1,1]:
            def lamp(u,y,d):
                return face(u*sign,y,d)
            for mat,left,lower,height,d in [(SEAM,.624,.694,.982,.007),(RUBY,.638,.702,.971,.014),(REAR_TURN,.648,.704,.766,.021)]:
                panel(mat,lamp,lambda v:left+.145*v*(height-.70)/.286,.999,lambda u:lower+.055*(u-.64),lambda u:height+.05*(u-.64),d,24)
            for mat,r,d in [(SEAM,.078,.018),(RUBY,.073,.023),(RIM,.045,.027),(RUBY,.039,.033)]:
                grid(mat,24,3,lambda a,v:lamp(.869+r*1.2*v*cos(TAU*a),.873+r*v*sin(TAU*a),d+.006*(1-v)))
            emitters.append((*lamp(.869,.873,.047),*unit((.90,.03,sign*.43)),TAIL_GLOW))
            emitters.append((*lamp(.829,.778,.034),*unit((.81,0,sign*.59)),TURN_GLOW))
            tube(SEAM,[lamp(.567+.199*t,.57+.445*t,.009) for t in steps(16)],.004)
        tube(SEAM,[face(mix(-.567,.567,t),.57,.008) for t in steps(22)],.004)
        panel(SEAM,face,lambda v:-.371-.06*v,lambda v:.371+.06*v,.641,.825,.007,18)
        badge(face,.902,.097)
        y=.728
    # The renderer maps the runtime texture to the 520 x 110 mm plate in
    # car space. Keep the edges straight even though the bumpers are curved.
    def plate_face(z, h, depth):
        return face(z/face(1,h,depth)[2],h,depth)
    for side_sign in [-1,1]:
        grid(TRIM,5,1,lambda u,v:plate_face(side_sign*.272,y+(u-.5)*.136,.024*v))
        grid(TRIM,18,1,lambda u,v:plate_face(.544*(u-.5),y+side_sign*.068,.024*v))
    panel(TRIM,plate_face,-.272,.272,y-.068,y+.068,.024,18)
    panel(PLATE,plate_face,-.260,.260,y-.055,y+.055,.029,18)
grid(VOID,1,1,lambda u,v:(mix(-1.6,1.69,u),.158,mix(-.68,.68,v)))

# Greenhouse. Each pillar follows the same crowned glass surface as the adjacent window.
def cabin_edge(s, t):
    if s == -1:
        return curve([(0,-.872),(.15,-.797),(.46,-.596),(.73,-.349),
                      (.88,-.172),(.952,-.032),(1,.163)],t)
    return curve([(0,1.744),(.21,1.723),(.57,1.631),(.81,1.512),
                  (.95,1.389),(1,1.192)],t)


def window(x,t,depth=0):
    # The lower edge follows the same shoulder as the doors and tailgate.
    y0 = shoulder(x)
    y = mix(y0-.008,1.467-.061*(x-.623)**2,t)
    w0 = width(x,y0)
    w = curve([(0,w0),(.14,min(w0-.003,.785-.017*(x-.36)**2)),(.56,min(w0-.017,.741-.012*(x-.36)**2)),
               (.8,.686-.012*(x-.36)**2),(.935,.631),(.988,.564),(1,.506)],t)
    return x,y,sign*(w+depth)


def wind(s,u,t,d=0):
    x=cabin_edge(s,t)
    y,z=window(x,t)[1:]
    arc=1-u*u
    bow=arc*(mix(.128,.061,t)+.029*sin(pi*t))
    return (x+s*(bow+d),y+arc*mix(.026,.062,t)+d*.63,u*abs(z))


# Side panels and the two curved screens must share their edge samples.
pillar_steps = steps(30)[:-1]+[.98,.99,1]
for sign in [-1,1]:
    def cabin(u,v):
        return window(mix(cabin_edge(-1,v),cabin_edge(1,v),u),v)
    grid(PAINT,40,pillar_steps,cabin)
    # A thin blend below the sill joins upper and lower bodywork.
    grid(PAINT,36,2,lambda u,v: plus(cabin(u,0),(0,v*.034,-sign*v*.029)))
    for mat,start,end,h1,h2,dep in [(TRIM,.059,.186,.098,.918,.006),(GLASS,.087,.217,.121,.892,.011)]:
        def glazed(u,t):
            x0=cabin_edge(-1,t)+start+.097*max(0,(t-.74)/.17)**3+.027*max(0,(.185-t)/.09)**2
            x1=1.735-end-.202*(1-t)**4-.164*t-.064*max(0,(t-.746)/.157)**2
            return window(mix(x0,x1,u),t,dep)
        grid(mat,32,[mix(h1,h2,t) for t in steps(19)],glazed)
    # The rear door wraps around the quarter light. Both pillars lean rearwards.
    for center,shift,rad in [(.351,.074,.059),(1.229,-.121,.054)]:
        grid(TRIM,2,16,lambda u,t:window(center+t*shift+(2*u-1)*rad,.098+t*.817,.017))
    for k in [0,1]:
        tube(SEAM,[window((.351+.077*t) if not k else (1.292-.104*t),.048+.909*t,.021) for t in steps(20)],.004)
    tube(TRIM,[glazed(t,.109) for t in steps(35)],.008)
    tube(SEAM,[window(mix(.01,1.31,t),.946,.005) for t in steps(20)],.004)
    tube(SEAM,[window(cabin_edge(-1,t)+.012,t,.004) for t in pillar_steps if .02<t<.94],.004)
    # mirror foot, painted cap and smoked mirror
    grid(TRIM,4,8,lambda u,v:window(mix(cabin_edge(-1,.11+.25*v)+.048,-.515+.035*v,u),.11+.25*v,.021))
    tube(TRIM,[(-.64,.985,sign*.77),(-.638,.998,sign*.871)],.042,10)
    oval(TRIM,(-.621,1.018,sign*.916),(.074,.067,.123))
    oval(PAINT,(-.638,1.035,sign*.916),(.075,.067,.13))
    oval(GLASS,(-.584,1.026,sign*.916),(.043,.056,.112))

for s in [-1,1]:
    grid(PAINT,32,pillar_steps,lambda u,t:wind(s,2*u-1,t))
    start=.112 if s == -1 else .126
    # Leave a painted header above each pane, well clear of the roof curvature.
    top = .838 if s == -1 else .813
    for mat,edge,lo,hi,d in [(TRIM,.951,start,top,.007),(GLASS,.923,start+.041,top-.028,.012)]:
        def windscreen(u,t):
            a=abs(2*u-1)
            rounding=.064*a**8
            return wind(s,(2*u-1)*edge,mix(lo+rounding,hi-rounding,t),d)
        grid(mat,38,18,windscreen)
    if s == -1:
        for i in [-.48,.41]:
            tube(TRIM,[wind(s,i-.35+t*.73,.192+.046*sin(t*pi),.024) for t in steps(18)],.009)
            tube(TRIM,[wind(s,i+.22,.15,.02),wind(s,i,.235,.026)],.009)
    else:
        tube(TRIM,[wind(s,.13-.74*t,.235+t*.02,.028) for t in steps(14)],.012)
        def spoiler(u,v):
            f=sin(v*pi)
            return wind(s,2*u-1,.931+.069*v,.042*(1-(2*u-1)**8)*f**.6)
        grid(PAINT,36,9,spoiler)
        tube(STOP,[wind(s,.21*(2*t-1),top-.061,.021) for t in steps(10)],.014)


def roof(u,v):
    a=wind(-1,u,1)
    b=wind(1,u,1)
    x = mix(a[0],b[0],v)
    # Match the side rails exactly along the edges of the roof.
    arch = .061*(b[0]-a[0])**2*v*(1-v)
    return x,mix(a[1],b[1],v)+arch,mix(a[2],b[2],v)


grid(PAINT,32,40,lambda u,v:roof(2*u-1,v))
for sign in [-1,1]:
    tube(TRIM,[plus(roof(sign*.922,t),(0,.003,0)) for t in steps(20)],.007)
oval(TRIM,(.122,1.512,0),(.049,.022,.031))
tube(TRIM,[(.122,1.527,0),(.238,1.681,0)],.005)

# Tyres, machined lips, slotted silver covers and four wheel nuts.
for sign in [-1,1]:
    for x in wheels:
        def polar(r,t,z):
            return x+r*cos(t*TAU),.292+r*sin(t*TAU),sign*z
        def radial(mat,profile,n=48):
            grid(mat,n,range(len(profile)),lambda t,i:polar(profile[i][0],t,profile[i][1]))
        radial(TIRE,[(.171,.621),(.256,.619),(.284,.643),(.29,.669),(.29,.757),(.285,.779),
                     (.269,.797),(.235,.808),(.208,.805),(.19,.796),(.179,.785)],64)
        for z in [.66,.695,.733,.77]:
            radial(VOID,[(.29,z-.004),(.291,z+.004)],40)
        for r,z in [(.272,.797),(.22,.808),(.204,.805)]:
            radial(TRIM,[(r-.002,z),(r,z+.0017),(r+.002,z)],48)
        radial(VOID,[(.0001,.71),(.19,.715),(.19,.789)])
        radial(RIM,[(.159,.733),(.161,.742),(.17,.749)])
        radial(ALLOY,[(.174,.775),(.175,.8),(.181,.807),(.189,.8),(.19,.786)])
        radial(ALLOY,[(.0001,.82),(.047,.826),(.077,.821),(.086,.814),(.091,.793)])
        for k in range(8):
            def spoke(a,b):
                return polar(.068+.113*b,k/8+a*mix(.066,.03,b)+.011*b,.816+.004*sin(b*pi)-.012*b-.012*abs(a)**4)
            grid(ALLOY,[-1,-.82,-.63,0,.63,.82,1],4,spoke)
            for a in [-1,1]:
                grid(RIM,1,3,lambda u,v:plus(spoke(a,v),(0,0,-sign*.017*u)))
        for k in range(4):
            oval(TRIM,polar(.056,k/4,.827),(.011,.011,.003),8,4)
            oval(SILVER,polar(.056,k/4,.829),(.006,.006,.003),6,4)
        radial(RIM,[(.03,.827),(.033,.829),(.036,.823)],20)
        radial(SILVER,[(.0001,.833),(.027,.831),(.03,.825)],20)
# A single procedural shadow receiver.
grid(SHADE,1,1,lambda u,v: (mix(-4,4,u),0,mix(-3,3,v)))
# Draw these as GL_POINTS after the opaque car. They have no triangle indices.
assert len(emitters) == 10
verts.extend(emitters)
assert len(verts)<65536
raw=struct.pack('<II',len(verts),len(indices))
raw+=b''.join(struct.pack('<7f',*v) for v in verts)
raw+=struct.pack('<%dH'%len(indices),*indices)
path=Path(__file__).resolve().parents[1]/'dashboard/src/main/res/raw/kalos.bin'
path.write_bytes(gzip.compress(raw,compresslevel=9,mtime=0))
print(len(verts),'vertices,',len(indices)//3,'triangles,',path.stat().st_size,'bytes')
