"""Genera assets/textures/cards.png (atlas 1024x1024 RGBA): hojas, rama de pino, mata de pasto, hojas caidas."""
import random, math, sys
from PIL import Image, ImageDraw, ImageFilter
random.seed(7)
S = 4  # supersampling
CELL = 512
def newcell(bg):
    return Image.new('RGBA', (CELL*S, CELL*S), bg)
def shade(base, k):
    return tuple(max(0, min(255, int(c*k))) for c in base)
def leaf_poly(cx, cy, ang, L, W):
    pts = []
    for t in [i/10 for i in range(0, 11)]:
        x = L*t; y = W*math.sin(math.pi*t)**0.8
        pts.append((x, y))
    for t in [i/10 for i in range(10, -1, -1)]:
        x = L*t; y = -W*math.sin(math.pi*t)**0.8
        pts.append((x, y))
    ca, sa = math.cos(ang), math.sin(ang)
    return [(cx+x*ca-y*sa, cy+x*sa+y*ca) for x, y in pts]

def broadleaf():
    im = newcell((70, 105, 35, 0)); d = ImageDraw.Draw(im)
    n = 130
    items = []
    for i in range(n):
        r = math.sqrt(random.random())*0.42*CELL*S
        a = random.random()*math.tau
        cx = CELL*S/2 + math.cos(a)*r; cy = CELL*S/2 + math.sin(a)*r*0.9
        ang = random.random()*math.tau
        L = random.uniform(0.10, 0.17)*CELL*S
        items.append((r, cx, cy, ang, L))
    items.sort(key=lambda t: -t[0])  # los de fuera primero
    for r, cx, cy, ang, L in items:
        W = L*0.36
        k = random.uniform(0.62, 1.12) * (0.75 + 0.35*(1-r/(0.45*CELL*S)))
        base = (84, 128, 36) if random.random() < 0.8 else (118, 138, 40)
        d.polygon(leaf_poly(cx, cy, ang, L, W), fill=shade(base, k)+(255,))
        ca, sa = math.cos(ang), math.sin(ang)
        d.line([(cx, cy), (cx+ca*L*0.95, cy+sa*L*0.95)], fill=shade(base, k*0.62)+(255,), width=max(1, S))
    return im.resize((CELL, CELL), Image.LANCZOS)

def pine():
    im = newcell((40, 70, 35, 0)); d = ImageDraw.Draw(im)
    W = CELL*S
    # tallo central de abajo (centro) hacia arriba; agujas a ambos lados
    x0, y0 = W*0.5, W*0.96
    y1 = W*0.06
    d.line([(x0, y0), (x0, y1)], fill=(70, 50, 30, 255), width=3*S)
    for i in range(520):
        t = random.random()**0.8
        y = y0 + (y1-y0)*t
        side = random.choice([-1, 1])
        L = W*0.30*(1-t*0.6)*random.uniform(0.75, 1.1)
        a = side*random.uniform(0.9, 1.35) + random.uniform(-0.2, 0.2)
        ex = x0 + math.sin(a)*L; ey = y + L*random.uniform(0.05, 0.38)
        g = random.uniform(0.55, 1.1)
        col = shade((48, 96, 46), g)+(255,)
        d.line([(x0, y), (ex, ey)], fill=col, width=max(3, int(S*3.2)))
    return im.resize((CELL, CELL), Image.LANCZOS)

def grass():
    im = newcell((60, 95, 30, 0)); d = ImageDraw.Draw(im)
    W = CELL*S
    for i in range(46):
        bx = W*0.5 + random.uniform(-0.28, 0.28)*W
        by = W*0.99
        h = random.uniform(0.45, 0.97)*W
        lean = random.uniform(-0.25, 0.25)*W
        bend = random.uniform(-0.15, 0.15)*W
        wd = random.uniform(0.012, 0.024)*W
        pts_l = []; pts_r = []
        N = 14
        for k in range(N+1):
            t = k/N
            x = bx + lean*t*t + bend*math.sin(t*math.pi)
            y = by - h*t
            w = wd*(1-t)**0.85
            pts_l.append((x-w, y)); pts_r.append((x+w, y))
        poly = pts_l + pts_r[::-1]
        g = random.uniform(0.7, 1.15)
        d.polygon(poly, fill=shade((76, 118, 38), g)+(255,))
        # punta mas clara
        d.line([(bx + lean*0.5, by-h*0.5), (bx+lean+bend*0.0, by-h)], fill=shade((130, 160, 60), g*0.9)+(255,), width=max(1, S))
    # base oscura
    base = Image.new('RGBA', im.size, (0, 0, 0, 0))
    return im.resize((CELL, CELL), Image.LANCZOS)

def litter():
    im = newcell((90, 70, 30, 0)); d = ImageDraw.Draw(im)
    for i in range(36):
        cx = random.uniform(0.1, 0.9)*CELL*S; cy = random.uniform(0.1, 0.9)*CELL*S
        ang = random.random()*math.tau; L = random.uniform(0.09, 0.15)*CELL*S
        base = random.choice([(150, 105, 45), (120, 80, 35), (170, 130, 55), (96, 112, 40)])
        k = random.uniform(0.7, 1.1)
        d.polygon(leaf_poly(cx, cy, ang, L, L*0.38), fill=shade(base, k)+(255,))
        ca, sa = math.cos(ang), math.sin(ang)
        d.line([(cx, cy), (cx+ca*L, cy+sa*L)], fill=shade(base, k*0.6)+(255,), width=S)
    return im.resize((CELL, CELL), Image.LANCZOS)

atlas = Image.new('RGBA', (1024, 1024), (0, 0, 0, 0))
for (cx, cy), f in (((0, 0), broadleaf), ((1, 0), pine), ((0, 1), grass), ((1, 1), litter)):
    atlas.paste(f(), (cx*CELL, cy*CELL))
atlas.save(sys.argv[1], optimize=True)
print('ok')
