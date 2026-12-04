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


Q = 1.4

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

# ---------- le père Noël (d'après le père Noël 3D officiel de Google) ----------
BARBE = "#ECECEC"; BOUCHE = "#2A2020"; CEINTURE = "#1E1E1E"

def plaque(profil_zy, x0, x1, bord=0.03, couches=6):
    """Plaque épaisse aux bords arrondis (comme la barbe du père Noël de Google).
    profil_zy : contour (z, y) ; épaisseur selon x de x0 à x1."""
    P = np.array(profil_zy, float); cz, cy = P.mean(0)
    def anneau(k):
        t = k / couches                       # 0 -> 1 d'une face à l'autre
        ang = math.pi * (t - 0.5)
        x = (x0 + x1) / 2 + (x1 - x0) / 2 * math.sin(ang)
        ins = bord * (1 - math.cos(ang))      # rentré sur les bords : arrondi
        out = []
        for z, y in P:
            dz, dy = z - cz, y - cy; d = math.hypot(dz, dy) or 1
            out.append(V(x, y - dy / d * ins, z - dz / d * ins))
        return out
    A = [anneau(k) for k in range(couches + 1)]
    n = len(P); res = []
    centre_g = V((x0 + x1) / 2, cy, cz)
    for k in range(couches):
        for i in range(n):
            j = (i + 1) % n
            res += [(A[k][i], A[k][j], A[k + 1][j], centre_g), (A[k][i], A[k + 1][j], A[k + 1][i], centre_g)]
    for k, sgn in ((0, -1), (couches, 1)):
        c = V(A[k][0][0], cy, cz)
        for i in range(n):
            res.append((c, A[k][i], A[k][(i + 1) % n], c - V(sgn, 0, 0)))
    return res

def tore(c, R, r, nu=24, nv=10, axe_y=True):
    nu = int(nu * Q); nv = int(nv * Q); c = V(*c)
    def P(i, j):
        u = 2 * math.pi * i / nu; v = 2 * math.pi * j / nv
        return c + V((R + r * math.cos(v)) * math.cos(u), r * math.sin(v), (R + r * math.cos(v)) * math.sin(u))
    out = []
    for i in range(nu):
        cu = c + V(R * math.cos(2 * math.pi * (i + 0.5) / nu), 0, R * math.sin(2 * math.pi * (i + 0.5) / nu))
        for j in range(nv):
            a, b, cc, d = P(i, j), P(i + 1, j), P(i + 1, j + 1), P(i, j + 1)
            out += [(a, b, cc, cu), (a, cc, d, cu)]
    return out

# corps tout rond et dodu
part(ellipsoid((-0.28, 0.95, 0), (0.33, 0.38, 0.35)), ROUGE)
part(cyl((-0.28, 0.80, 0), (-0.28, 0.90, 0), 0.345, n=22, caps=False), CEINTURE)
part(rbox((0.06, 0.85, 0), (0.05, 0.14, 0.15)), JAUNE)
part(rbox((0.078, 0.85, 0), (0.02, 0.07, 0.07)), CEINTURE)

# tête bien ronde (grosse tête = mignon)
H = V(-0.13, 1.47, 0.0); RT = 0.205
def dirn(el, az): return V(math.cos(el) * math.cos(az), math.sin(el), math.cos(el) * math.sin(az))
def surf(el, az, k=1.0): return H + dirn(el, az) * RT * k
part(ellipsoid(tuple(H), (0.195, 0.205, 0.21), 16, 12), PEAU)
for s_ in (-1, 1):
    # grands yeux noirs brillants
    e = surf(0.26, s_ * 0.33, 0.985)
    part(ellipsoid(tuple(e), (0.024, 0.042, 0.03), 8, 6), NOIR)
    part(ellipsoid(tuple(e + V(0.02, 0.014, s_ * 0.006)), (0.008, 0.009, 0.008), 5, 4), BLANC)   # reflet
    # sourcils blancs tout doux
    arc = [surf(0.47 + 0.04 * math.sin(math.pi * k / 6), s_ * (0.22 + 0.04 * k), 1.02) for k in range(7)]
    part(tube(arc, 0.016, 6), BLANC)
    # joues roses
    part(ellipsoid(tuple(surf(0.02, s_ * 0.50, 0.95)), (0.035, 0.04, 0.05), 8, 6), "#F59C9C")
    # oreilles
    part(ellipsoid(tuple(H + V(-0.01, -0.01, s_ * 0.205)), (0.045, 0.06, 0.03), 8, 6), "#F4B4A0")
    # cheveux blancs sur les côtés
    part(ellipsoid(tuple(H + V(-0.10, -0.02, s_ * 0.17)), (0.08, 0.08, 0.06), 8, 6), "#F2F2F2")
# nez rond
part(ellipsoid(tuple(surf(0.02, 0, 1.12)), (0.055, 0.05, 0.058), 10, 8), "#F08A8A")
# la barbe : un nuage de boules blanches tout autour du menton
NUAGE = "#F7F7F7"
for k in range(15):
    az = -1.35 + 2.7 * k / 14
    el = -0.22 - 0.78 * math.cos(az * 1.1) ** 2
    rr = 0.06 + 0.05 * math.cos(az * 1.1) ** 2
    part(ellipsoid(tuple(surf(el, az, 0.98)), (rr, rr, rr), 9, 7), NUAGE)
for k in range(5):
    az = -0.6 + 1.2 * k / 4
    part(ellipsoid(tuple(surf(-1.15, az, 0.80) + V(0.03, -0.05, 0)), (0.10, 0.10, 0.10), 9, 7), NUAGE)
# moustache en deux touffes qui remontent
for s_ in (-1, 1):
    part(ellipsoid(tuple(surf(-0.14, s_ * 0.16, 1.06)), (0.04, 0.038, 0.08), 9, 7), BLANC)
    part(ellipsoid(tuple(surf(-0.09, s_ * 0.31, 1.02)), (0.035, 0.032, 0.055), 8, 6), BLANC)
# grand sourire ouvert, avec la langue
m = surf(-0.33, 0, 1.03)
part(demi_ellipsoide(tuple(m), (0.03, 0.055, 0.075)), "#7A2020")
part(ellipsoid(tuple(m + V(0.012, -0.03, 0)), (0.02, 0.018, 0.04), 6, 4), "#F28B8B")
# bonnet : bande toute ronde, bonnet mou qui retombe, pompon
part(tore(tuple(H + V(-0.005, 0.135, 0)), 0.185, 0.055), BLANC)
part(demi_ellipsoide(tuple(H + V(-0.02, 0.15, 0)), (0.185, 0.19, 0.195), haut=True), ROUGE)
pointe = bezier([H + V(-0.06, 0.27, 0), H + V(-0.18, 0.36, 0.04), H + V(-0.32, 0.30, 0.12), H + V(-0.34, 0.14, 0.17)], 12)
for k, p in enumerate(pointe):
    r_ = 0.12 * (1 - k / len(pointe)) + 0.03
    part(ellipsoid(tuple(p), (r_, r_, r_), 9, 7), ROUGE)
part(ellipsoid(tuple(pointe[-1] + V(-0.02, -0.04, 0)), (0.065, 0.065, 0.065), 9, 7), BLANC)

# bras gauche : tient les rênes devant le ventre
part(cyl((-0.24, 1.16, -0.30), (0.02, 1.00, -0.28), 0.085, n=10), ROUGE)
part(cyl((0.01, 1.005, -0.28), (0.06, 0.985, -0.275), 0.095, n=12), BLANC)
part(ellipsoid((0.12, 0.97, -0.26), (0.08, 0.075, 0.075), 10, 6), JAUNE)
# bras droit : coude plié, main levée à côté de la tête, qui se balance de gauche à droite
part(cyl((-0.24, 1.16, 0.30), (-0.20, 1.24, 0.52), 0.085, n=10), ROUGE)                  # bras, vers le côté
part(ellipsoid((-0.20, 1.24, 0.52), (0.085, 0.085, 0.085), 8, 6), ROUGE)                 # coude
SW = [-0.20, 1.24, 0.52, 100.0]
part(cyl((-0.20, 1.24, 0.52), (-0.17, 1.50, 0.55), 0.08, n=10), ROUGE, swing=SW)        # avant-bras levé
part(cyl((-0.17, 1.49, 0.55), (-0.165, 1.54, 0.552), 0.09, n=12), BLANC, swing=SW)      # revers blanc
part(ellipsoid((-0.16, 1.62, 0.56), (0.06, 0.09, 0.085), 10, 6), JAUNE, swing=SW)     # moufle, paume vers l'avant
part(ellipsoid((-0.15, 1.59, 0.48), (0.035, 0.045, 0.03), 6, 4), JAUNE, swing=SW)       # pouce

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
