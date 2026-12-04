"""Construit le traîneau 3D (père Noël + 4 rennes) en triangles colorés -> traineau3d.json.
Repère : x = vers l'avant (sens du vol), y = vers le haut, z = côté droit."""
import json, math
import numpy as np
import mapbox_earcut as earcut

parts = []  # {"c": couleur, "t": [x,y,z]*3 par triangle, "bob": phase|None, "swing": [px,py,pz,phase]|None}


def part(tris, couleur, bob=None, swing=None):
    flat = []
    cg = np.mean([p for t in tris for p in t[:3]], axis=0)
    ok = []
    for tr in tris:
        a, b, c = tr[0], tr[1], tr[2]
        ref = tr[3] if len(tr) > 3 else cg
        n = np.cross(b - a, c - a)
        if np.linalg.norm(n) < 1e-12: continue
        if np.dot(n, (a + b + c) / 3 - ref) < 0: b, c = c, b
        ok.append((a, b, c))
    # normales lissées (les arêtes vives au-delà de 55° restent nettes)
    fn = [np.cross(b - a, c - a) for a, b, c in ok]
    unit = [f / np.linalg.norm(f) for f in fn]
    voisins = {}
    for i, t in enumerate(ok):
        for p in t:
            voisins.setdefault(tuple(np.round(p, 4)), []).append(i)
    norms = []
    for i, t in enumerate(ok):
        for p in t:
            acc = np.zeros(3)
            for j in voisins[tuple(np.round(p, 4))]:
                if np.dot(unit[i], unit[j]) > 0.57: acc += fn[j]
            norms += list(np.round(acc / np.linalg.norm(acc), 4))
    for t in ok:
        for p in t:
            flat += [round(float(v), 4) for v in p]
    parts.append({"c": couleur, "t": flat, "n": [float(v) for v in norms], "bob": bob, "swing": list(swing) if swing else None})


def V(*a):
    return np.array(a, dtype=float)


def rbox(c, s, r=0.25, nu=16, nv=10):
    """Boîte aux coins arrondis (superellipsoïde)."""
    c = V(*c); h = V(*s) / 2
    e = 0.22
    sg = lambda x, p: math.copysign(abs(x) ** p, x)
    def P(i, j):
        th = 2 * math.pi * (i + 0.5) / nu; ph = math.pi * j / nv - math.pi / 2
        return c + h * V(sg(math.cos(ph), e) * sg(math.cos(th), e), sg(math.sin(ph), e), sg(math.cos(ph), e) * sg(math.sin(th), e))
    out = []
    for i in range(nu):
        for j in range(nv):
            a, b, cc, d = P(i, j), P(i + 1, j), P(i + 1, j + 1), P(i, j + 1)
            if j > 0: out.append((a, b, cc))
            if j < nv - 1: out.append((a, cc, d))
    return out


def box(c, s):
    c = V(*c); s = V(*s) / 2
    pts = [c + s * V(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]
    f = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]
    out = []
    for a, b, cc, d in f:
        out += [(pts[a], pts[b], pts[cc]), (pts[a], pts[cc], pts[d])]
    return out


Q = 1.8

def ellipsoid(c, r, nu=12, nv=8):
    nu = int(nu * Q); nv = int(nv * Q)
    c = V(*c); r = V(*r)
    def P(i, j):
        th = 2 * math.pi * i / nu; ph = math.pi * j / nv - math.pi / 2
        return c + r * V(math.cos(ph) * math.cos(th), math.sin(ph), math.cos(ph) * math.sin(th))
    out = []
    for i in range(nu):
        for j in range(nv):
            a, b, cc, d = P(i, j), P(i + 1, j), P(i + 1, j + 1), P(i, j + 1)
            if j > 0: out.append((a, b, cc))
            if j < nv - 1: out.append((a, cc, d))
    return out


def frame(d):
    d = d / np.linalg.norm(d)
    a = V(0, 1, 0) if abs(d[1]) < 0.9 else V(1, 0, 0)
    u = np.cross(d, a); u /= np.linalg.norm(u)
    w = np.cross(d, u)
    return u, w


def cyl(p0, p1, r0, r1=None, n=10, caps=True):
    n = int(n * Q)
    p0 = V(*p0); p1 = V(*p1); r1 = r0 if r1 is None else r1
    u, w = frame(p1 - p0)
    ring = lambda p, r: [p + r * (math.cos(2 * math.pi * k / n) * u + math.sin(2 * math.pi * k / n) * w) for k in range(n)]
    A = ring(p0, r0); B = ring(p1, r1)
    out = []
    for k in range(n):
        k2 = (k + 1) % n
        m = (p0 + p1) / 2
        out += [(A[k], A[k2], B[k2], m), (A[k], B[k2], B[k], m)]
        if caps:
            out.append((p0, A[k2], A[k], m))
            if r1 > 0: out.append((p1, B[k], B[k2], m))
    return out


def tube(path, r, n=8):
    n = int(n * Q)
    path = [V(*p) for p in path]
    out = []
    rings = []
    for i, p in enumerate(path):
        d = (path[min(i + 1, len(path) - 1)] - path[max(i - 1, 0)])
        u, w = frame(d)
        rings.append([p + r * (math.cos(2 * math.pi * k / n) * u + math.sin(2 * math.pi * k / n) * w) for k in range(n)])
    for i in range(len(rings) - 1):
        A, B = rings[i], rings[i + 1]
        m = (path[i] + path[i + 1]) / 2
        for k in range(n):
            k2 = (k + 1) % n
            out += [(A[k], A[k2], B[k2], m), (A[k], B[k2], B[k], m)]
    for p, R, q in ((path[0], rings[0], path[1]), (path[-1], rings[-1], path[-2])):
        for k in range(n):
            out.append((p, R[k], R[(k + 1) % n], q))
    return out


def extrude(profile, z0, z1):
    pts = np.array(profile, dtype=float)
    idx = earcut.triangulate_float64(pts, np.array([len(pts)], dtype=np.uint32))
    out = []
    P = lambda i, z: V(pts[i][0], pts[i][1], z)
    for k in range(0, len(idx), 3):
        a, b, c = idx[k:k + 3]
        out.append((P(a, z0), P(b, z0), P(c, z0), P(a, z0) + V(0, 0, 1)))
        out.append((P(a, z1), P(c, z1), P(b, z1), P(a, z1) - V(0, 0, 1)))
    n = len(pts)
    aire = sum(pts[i][0] * pts[(i + 1) % n][1] - pts[(i + 1) % n][0] * pts[i][1] for i in range(n))
    for i in range(n):
        j = (i + 1) % n
        e = pts[j] - pts[i]
        nout = V(e[1], -e[0], 0) if aire > 0 else V(-e[1], e[0], 0)
        ref = (P(i, (z0 + z1) / 2) + P(j, (z0 + z1) / 2)) / 2 - nout
        out += [(P(i, z0), P(j, z0), P(j, z1), ref), (P(i, z0), P(j, z1), P(i, z1), ref)]
    return out


def bezier(pts, n=16):
    pts = [V(*p) for p in pts]
    res = []
    for k in range(n + 1):
        t = k / n
        q = pts[:]
        while len(q) > 1:
            q = [(1 - t) * q[i] + t * q[i + 1] for i in range(len(q) - 1)]
        res.append(q[0])
    return res


# Couleurs exactes des dessins Google (sleigh-*-santa.svg, g_traineau_rennes)
ROUGE = "#E53935"; ROUGE_F = "#D34637"; INTERIEUR = "#8A2E22"; OR = "#EAAC1C"; BLANC = "#FFFFFF"; PEAU = "#F7CAAD"
ROSE = "#EF9A9A"; GRIS_CHEVEUX = "#BDBDBD"; NOIR = "#212121"; GRIS = "#404040"; JAUNE = "#F9CE1D"
RENNE = "#D9B27C"; RENNE_C = "#F2DDB4"; BOIS = "#C9C9C9"; NEZ = "#4E342E"
VERT = "#2DB04A"; VIOLET = "#8E44AD"; CYAN = "#22B8E8"


def demi_ellipsoide(c, r, nu=14, nv=6, haut=False):
    """Moitié basse (ou haute) d'un ellipsoïde, fermée par un disque plat."""
    nu = int(nu * Q); nv = int(nv * Q)
    c = V(*c); r = V(*r)
    def P(i, j):
        th = 2 * math.pi * i / nu
        ph = (math.pi / 2) * j / nv if haut else -math.pi / 2 + (math.pi / 2) * j / nv
        return c + r * V(math.cos(ph) * math.cos(th), math.sin(ph), math.cos(ph) * math.sin(th))
    out = []
    for i in range(nu):
        for j in range(nv):
            a, b, cc, d = P(i, j), P(i + 1, j), P(i + 1, j + 1), P(i, j + 1)
            out += [(a, b, cc), (a, cc, d)]
    # disque plat
    jj = 0 if haut else nv
    for i in range(nu):
        out.append((c, P(i, jj), P(i + 1, jj), c - V(0, 1 if not haut else -1, 0) * 0.01))
    return out


def arrondi(pts, r=0.07, n=4):
    """Arrondit les coins d'un profil."""
    P = [V(*p) for p in pts]; out = []
    for i in range(len(P)):
        a, b, c = P[i - 1], P[i], P[(i + 1) % len(P)]
        u = (a - b) / np.linalg.norm(a - b); w = (c - b) / np.linalg.norm(c - b)
        p0 = b + u * min(r, np.linalg.norm(a - b) / 2); p1 = b + w * min(r, np.linalg.norm(c - b) / 2)
        for k in range(n + 1):
            t = k / n
            q = (1 - t) ** 2 * p0 + 2 * (1 - t) * t * b + t * t * p1
            out.append((q[0], q[1]))
    return out


# ---------- le traîneau (vue de côté du tracker 2026) ----------
profil = arrondi([(-1.00, 1.08), (-1.00, 0.56), (-0.62, 0.12), (0.60, 0.12), (0.98, 0.40), (0.98, 0.62), (-0.40, 0.62)], 0.12, 6)
part(extrude(profil, -0.50, 0.50), ROUGE)
# l'intérieur sombre, vu d'en haut
part(rbox((0.20, 0.625, 0), (1.10, 0.02, 0.86)), INTERIEUR)
# gros boudin doré tout autour du haut
bord = [(-1.00, 1.08), (-0.40, 0.62), (0.98, 0.62)]
bordL = []
for (x0, y0), (x1, y1) in zip(bord, bord[1:]):
    for k in range(8):
        t = k / 8; bordL.append((x0 + (x1 - x0) * t, y0 + (y1 - y0) * t))
bordL.append(bord[-1])
for z in (-0.50, 0.50):
    part(tube([(x, y, z) for x, y in bordL], 0.055, 10), OR)
part(tube([(-1.00, 1.08, -0.5), (-1.00, 1.08, 0.5)], 0.055, 10), OR)
part(tube([(0.98, 0.62, -0.5), (0.98, 0.62, 0.5)], 0.055, 10), OR)
# la volute dorée de l'avant (le « U » qu'on voit de face)
for z in (-0.47, 0.47):
    courbe = bezier([(0.55, 0.62, z), (0.55, 0.98, z), (0.82, 0.98, z), (0.82, 0.80, z)], 14)
    part(tube(courbe, 0.05, 10), OR)
part(tube([(0.685, 0.935, -0.47), (0.685, 0.935, 0.47)], 0.05, 10), OR)
# patins gris foncé à volutes
def spirale(cx, cy, z, r0, sens, depart, tours=1.15, n=36):
    return [(cx + sens * r0 * (1 - 0.65 * k / n) * math.cos(depart + sens * 2 * math.pi * tours * k / n),
             cy + r0 * (1 - 0.65 * k / n) * math.sin(depart + sens * 2 * math.pi * tours * k / n), z) for k in range(n + 1)]
for z in (-0.40, 0.40):
    av = spirale(0.95, 0.12, z, 0.14, 1, -math.pi / 2)
    ar = spirale(-1.00, 0.12, z, 0.14, -1, -math.pi / 2)
    droit = [(x, -0.02, z) for x in np.linspace(-1.00, 0.95, 10)]
    part(tube(list(reversed(ar))[:-1] + droit + av[1:], 0.032, 8), GRIS)
    for x in (-0.45, 0.45):
        part(cyl((x, -0.02, z), (x, 0.16, z), 0.03, n=8), GRIS)

# ---------- le père Noël (sleigh-*-santa.svg) ----------
part(ellipsoid((-0.28, 0.98, 0), (0.30, 0.38, 0.33)), ROUGE)                         # manteau
part(rbox((-0.15, 1.43, 0), (0.30, 0.30, 0.34)), PEAU)                               # visage
for zz in (-1, 1):
    part(ellipsoid((-0.16, 1.40, zz * 0.175), (0.05, 0.06, 0.03), 8, 5), ROSE)        # oreilles
    part(ellipsoid((-0.25, 1.39, zz * 0.15), (0.07, 0.08, 0.05), 8, 5), GRIS_CHEVEUX) # cheveux
    part(ellipsoid((0.003, 1.475, zz * 0.075), (0.012, 0.022, 0.018), 6, 4), NOIR)    # yeux
    part(ellipsoid((-0.01, 1.41, zz * 0.13), (0.02, 0.035, 0.04), 6, 4), "#F4B0A8")  # joues
part(demi_ellipsoide((-0.06, 1.37, 0), (0.18, 0.31, 0.25)), BLANC)                   # la grande barbe en demi-lune
part(ellipsoid((0.12, 1.36, 0), (0.012, 0.03, 0.045), 6, 4), NOIR)                  # bouche
part(ellipsoid((0.025, 1.42, 0), (0.05, 0.04, 0.065), 8, 5), ROSE)                  # nez
part(rbox((-0.15, 1.615, 0), (0.36, 0.11, 0.40)), BLANC)                             # bande du bonnet
part(demi_ellipsoide((-0.17, 1.655, 0), (0.17, 0.15, 0.195), haut=True), ROUGE)       # bonnet
part(cyl((-0.20, 1.74, 0), (-0.38, 1.80, 0), 0.10, 0.04, n=10), ROUGE)               # pointe qui retombe
part(ellipsoid((-0.42, 1.82, 0), (0.07, 0.07, 0.07), 8, 6), BLANC)                   # pompon
# bras gauche : tient les rênes
part(cyl((-0.22, 1.14, -0.27), (0.08, 0.98, -0.25), 0.075, n=8), ROUGE_F)
part(cyl((0.07, 0.985, -0.25), (0.11, 0.97, -0.245), 0.085, n=10), BLANC)
part(ellipsoid((0.16, 0.965, -0.24), (0.07, 0.065, 0.065), 8, 5), JAUNE)
# bras droit : fait coucou (pivot à l'épaule)
SW = [-0.20, 1.15, 0.27, 100.0]
part(cyl((-0.20, 1.15, 0.27), (-0.08, 1.44, 0.34), 0.075, n=8), ROUGE_F, swing=SW)
part(cyl((-0.085, 1.43, 0.34), (-0.07, 1.48, 0.345), 0.085, n=10), BLANC, swing=SW)
part(ellipsoid((-0.06, 1.56, 0.35), (0.06, 0.09, 0.055), 8, 5), JAUNE, swing=SW)
part(ellipsoid((-0.01, 1.52, 0.33), (0.03, 0.04, 0.03), 6, 4), JAUNE, swing=SW)


# ---------- les rennes de Google (beiges, couverture de couleur, bois gris) ----------
def renne(x0, phase, couverture, nez):
    b = phase; z0 = 0.0
    part(ellipsoid((x0, 0.72, z0), (0.32, 0.15, 0.14)), RENNE, bob=b)                          # corps
    part(ellipsoid((x0 + 0.02, 0.66, z0), (0.24, 0.09, 0.115), 10, 6), RENNE_C, bob=b)          # ventre
    part(cyl((x0 + 0.22, 0.74, z0), (x0 + 0.30, 1.05, z0), 0.085, 0.065, n=10), RENNE, bob=b)   # cou
    part(ellipsoid((x0 + 0.36, 1.10, z0), (0.12, 0.08, 0.075), 10, 6), RENNE, bob=b)            # tête
    part(ellipsoid((x0 + 0.47, 1.08, z0), (0.06, 0.05, 0.05), 8, 5), RENNE_C, bob=b)            # museau
    part(ellipsoid((x0 + 0.53, 1.09, z0), (0.028, 0.028, 0.028), 6, 4), nez, bob=b)              # nez
    for s in (-1, 1):
        part(ellipsoid((x0 + 0.42, 1.13, z0 + s * 0.05), (0.014, 0.02, 0.014), 5, 3), NOIR, bob=b)  # yeux
        part(ellipsoid((x0 + 0.29, 1.15, z0 + s * 0.08), (0.03, 0.05, 0.02), 6, 4), RENNE_C, bob=b)  # oreilles
        tige = [(x0 + 0.33, 1.16, z0 + s * 0.035), (x0 + 0.31, 1.30, z0 + s * 0.06), (x0 + 0.24, 1.38, z0 + s * 0.08)]
        part(tube(tige, 0.016, 5), BOIS, bob=b)
        for (tx, ty) in ((0.31, 1.24), (0.29, 1.32)):
            part(tube([(x0 + tx, ty, z0 + s * 0.05), (x0 + tx + 0.09, ty + 0.02, z0 + s * 0.055)], 0.014, 5), BOIS, bob=b)
    part(ellipsoid((x0 - 0.33, 0.84, z0), (0.07, 0.035, 0.05), 8, 5), BLANC, bob=b)              # queue blanche
    part(rbox((x0 + 0.02, 0.76, z0), (0.22, 0.21, 0.30)), couverture, bob=b)                      # couverture
    part(cyl((x0 + 0.02, 0.62, z0), (x0 + 0.02, 0.655, z0), 0.152, n=12, caps=False), OR, bob=b)  # sangle dorée
    for (dx, dz, ph) in ((0.20, -0.07, 0.0), (0.20, 0.07, 0.5), (-0.22, -0.07, 2.4), (-0.22, 0.07, 2.9)):
        hx = x0 + dx; hz = z0 + dz
        tris = cyl((hx, 0.66, hz), (hx, 0.42, hz), 0.04, 0.03, n=6) + cyl((hx, 0.42, hz), (hx + 0.04, 0.24, hz), 0.03, 0.026, n=6)
        part(tris, RENNE, bob=b, swing=[hx, 0.66, hz, phase + ph])
        part(cyl((hx + 0.04, 0.24, hz), (hx + 0.045, 0.20, hz), 0.03, n=6), NEZ, bob=b, swing=[hx, 0.66, hz, phase + ph])


renne(1.55, 0.0, VERT, NEZ)
renne(2.40, 1.1, VIOLET, NEZ)
renne(3.25, 2.2, ROUGE, ROUGE)
# les rênes : un fil sombre de la main du père Noël jusqu'au renne de tête, et les traits
part(tube([(0.16, 0.965, -0.24), (0.9, 0.86, -0.12), (1.6, 0.80, -0.14), (3.3, 0.80, -0.14)], 0.010, 4), "#5D4037")
part(tube([(0.98, 0.62, 0), (1.35, 0.72, 0), (3.25, 0.72, 0)], 0.012, 4), "#5D4037")

# recentrer : centre de la boîte englobante à l'origine
allp = np.array([p for P in parts for p in np.array(P["t"]).reshape(-1, 3)])
mn, mx = allp.min(0), allp.max(0); centre = (mn + mx) / 2
for P in parts:
    a = np.array(P["t"]).reshape(-1, 3) - centre
    P["t"] = [round(float(v), 4) for v in a.flatten()]
    if P["swing"]:
        P["swing"][:3] = [round(float(v), 4) for v in (np.array(P["swing"][:3]) - centre)]
ntri = sum(len(P["t"]) // 9 for P in parts)
print("parties", len(parts), "triangles", ntri, "taille", (mx - mn).round(2))
import struct
with open("/home/claude/traineau3d/traineau3d.bin", "wb") as f:
    f.write(struct.pack("<4sf i", b"TR3D", float(mx[0] - mn[0]), len(parts)))
    for P in parts:
        c = int(P["c"][1:], 16) | 0xFF000000
        sw = P["swing"] or [float("nan")] * 4
        f.write(struct.pack("<I5f i", c, float("nan") if P["bob"] is None else P["bob"], *sw, len(P["t"]) // 9))
        f.write(struct.pack("<%df" % len(P["t"]), *P["t"]))
        f.write(struct.pack("<%df" % len(P["n"]), *P["n"]))
json.dump({"taille": [round(float(v), 3) for v in (mx - mn)], "parts": parts}, open("/home/claude/traineau3d/traineau3d.json", "w"), separators=(",", ":"))
