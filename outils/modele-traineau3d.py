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
    parts.append({"c": couleur, "t": flat, "n": [float(v) for v in norms], "bob": bob, "swing": swing})


def V(*a):
    return np.array(a, dtype=float)


def rbox(c, s, r=0.25, nu=16, nv=10):
    """Boîte aux coins arrondis (superellipsoïde)."""
    c = V(*c); h = V(*s) / 2
    e = 0.22
    sg = lambda x, p: math.copysign(abs(x) ** p, x)
    def P(i, j):
        th = 2 * math.pi * i / nu; ph = math.pi * j / nv - math.pi / 2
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


ROUGE = "#D93A35"; ROUGE_F = "#B52C2A"; OR = "#F5B731"; BLANC = "#FFFFFF"; PEAU = "#F7C6A0"
NOIR = "#2B2B33"; RENNE = "#C08A55"; RENNE_C = "#EED3A8"; BOIS = "#8A5A30"; VERT = "#2E9E5A"; BLEU = "#2F7BFF"

# ---------- le traîneau (style du tracker Google : caisse rouge arrondie, gros liseré doré, patins gris à volutes) ----------
GRIS = "#3B3B42"; ROSE = "#F4A0A0"; SAC = "#9C5B1E"; CYAN = "#22B8E8"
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
profil = arrondi([(-0.80, 0.30), (0.55, 0.30), (0.62, 0.62), (0.40, 0.62), (0.32, 0.68), (-0.36, 0.68),
                  (-0.48, 0.80), (-0.56, 1.02), (-0.82, 1.02)], 0.09)
for z in (-0.44, 0.38):
    part(extrude(profil, z, z + 0.06), ROUGE)
part(rbox((-0.13, 0.33, 0), (1.30, 0.06, 0.82)), ROUGE_F)          # plancher
part(rbox((-0.79, 0.64, 0), (0.06, 0.70, 0.82)), ROUGE_F)          # dossier
part(rbox((0.56, 0.46, 0), (0.08, 0.30, 0.82)), ROUGE_F)           # avant
part(rbox((-0.56, 0.56, 0), (0.42, 0.22, 0.80)), "#E04B44")         # banquette
# gros liseré doré tout le long du haut de la caisse
bord = arrondi([(0.62, 0.62), (0.40, 0.62), (0.32, 0.68), (-0.36, 0.68), (-0.48, 0.80), (-0.56, 1.02), (-0.82, 1.02)], 0.09)
bord = bord[3:-3]
for z in (-0.46, 0.46):
    part(tube([(x, y, z) for x, y in bord], 0.045, 8), OR)
part(tube([(-0.83, 1.02, -0.46), (-0.83, 1.02, 0.46)], 0.045, 8), OR)       # traverse du dossier
part(tube([(0.62, 0.62, -0.46), (0.62, 0.62, 0.46)], 0.045, 8), OR)         # traverse avant
# patins gris foncé, terminés par des volutes
def volute(cx, cy, z, r0, sens, tours=1.1, n=30):
    return [(cx + sens * r0 * (1 - 0.6 * k / n) * math.sin(2 * math.pi * tours * k / n),
             cy + r0 * (1 - 0.6 * k / n) * math.cos(2 * math.pi * tours * k / n), z) for k in range(n + 1)]
for z in (-0.40, 0.40):
    chemin = [(x, 0.0, z) for x in np.linspace(-0.85, 0.85, 8)]
    part(tube(chemin, 0.03, 7), GRIS)
    part(tube([(0.85, 0.0, z)] + volute(0.85, 0.13, z, 0.13, 1)[1:], 0.026, 6), GRIS)
    part(tube([(-0.85, 0.0, z)] + volute(-0.85, 0.13, z, 0.13, -1)[1:], 0.026, 6), GRIS)
    for x in (-0.55, 0.0, 0.42):
        part(cyl((x, 0.02, z), (x, 0.31, z), 0.022, n=6), GRIS)

# ---------- le sac et le cadeau ----------
part(ellipsoid((-0.58, 1.02, 0.0), (0.27, 0.34, 0.30)), SAC)
part(cyl((-0.60, 1.30, 0), (-0.66, 1.44, 0.04), 0.07, 0.11, n=8), SAC)
part(cyl((-0.59, 1.31, 0), (-0.60, 1.35, 0), 0.08, n=10), "#6E3F14")
x, y, z, s_ = -0.36, 0.86, 0.24, 0.22
part(rbox((x, y, z), (s_, s_, s_)), CYAN)
part(box((x, y, z), (s_ * 1.03, s_ * 1.03, s_ * 0.2)), OR)
part(box((x, y, z), (s_ * 0.2, s_ * 1.03, s_ * 1.03)), OR)

# ---------- le père Noël (comme sur le tracker) ----------
part(ellipsoid((-0.20, 0.88, 0), (0.24, 0.30, 0.27)), ROUGE)                       # manteau
part(cyl((-0.20, 0.64, 0), (-0.20, 0.68, 0), 0.25, n=14), BLANC)                    # bas du manteau
part(ellipsoid((-0.16, 1.27, 0), (0.15, 0.15, 0.15)), PEAU)                         # tête
part(ellipsoid((-0.08, 1.07, 0), (0.13, 0.18, 0.19), 12, 8), BLANC)                 # grosse barbe
part(ellipsoid((0.0, 1.215, 0), (0.06, 0.045, 0.14), 10, 5), BLANC)                 # moustache
part(ellipsoid((0.035, 1.265, 0.0), (0.045, 0.04, 0.045), 8, 5), ROSE)               # nez rose
for zz in (-0.09, 0.09):
    part(ellipsoid((-0.005, 1.275, zz), (0.03, 0.025, 0.03), 6, 4), "#F7B3B3")      # joues
    part(ellipsoid((-0.01, 1.315, zz * 0.6), (0.016, 0.022, 0.016), 5, 3), NOIR)    # yeux
    part(box((-0.02, 1.352, zz * 0.62), (0.03, 0.022, 0.06)), BLANC)               # sourcils
part(cyl((-0.17, 1.36, 0), (-0.36, 1.62, 0.02), 0.155, 0.0, n=12), ROUGE)           # bonnet
part(cyl((-0.17, 1.33, 0), (-0.17, 1.41, 0), 0.165, n=14), BLANC)                   # large bande blanche
part(ellipsoid((-0.37, 1.63, 0.02), (0.06, 0.06, 0.06), 8, 5), BLANC)               # pompon
# bras gauche : tient les rênes
part(cyl((-0.17, 1.00, -0.21), (0.12, 0.88, -0.19), 0.07, n=8), ROUGE)
part(ellipsoid((0.15, 0.87, -0.18), (0.065, 0.065, 0.065), 6, 4), BLANC)
# bras droit : fait coucou (animé, pivot à l'épaule)
part(cyl((-0.17, 1.02, 0.22), (-0.10, 1.30, 0.34), 0.07, n=8), ROUGE, swing=[-0.17, 1.02, 0.22, 100.0])
part(ellipsoid((-0.08, 1.36, 0.36), (0.075, 0.075, 0.075), 6, 4), BLANC, swing=[-0.17, 1.02, 0.22, 100.0])
for zz in (-0.12, 0.12):
    part(cyl((0.05, 0.47, zz), (0.30, 0.49, zz), 0.075, n=8), ROUGE_F)            # jambes
    part(ellipsoid((0.34, 0.47, zz), (0.09, 0.06, 0.07), 6, 4), NOIR)             # bottes

# ---------- les rennes ----------
def renne(x0, z0, phase, rudolph=False):
    b = phase
    part(ellipsoid((x0, 0.72, z0), (0.34, 0.17, 0.15)), RENNE, bob=b)
    part(ellipsoid((x0 + 0.02, 0.66, z0), (0.26, 0.10, 0.12), 10, 6), RENNE_C, bob=b)          # ventre
    part(cyl((x0 + 0.24, 0.78, z0), (x0 + 0.38, 1.02, z0), 0.085, 0.07, n=8), RENNE, bob=b)     # cou
    part(ellipsoid((x0 + 0.44, 1.07, z0), (0.13, 0.085, 0.08), 10, 6), RENNE, bob=b)            # tête
    part(ellipsoid((x0 + 0.56, 1.04, z0), (0.06, 0.05, 0.055), 8, 5), RENNE_C, bob=b)           # museau
    part(ellipsoid((x0 + 0.62, 1.05, z0), (0.03, 0.03, 0.03), 6, 4), "#FF2E3B" if rudolph else NOIR, bob=b)
    for s in (-1, 1):
        part(ellipsoid((x0 + 0.48, 1.10, z0 + s * 0.055), (0.018, 0.022, 0.018), 5, 3), NOIR, bob=b)  # yeux
        part(cyl((x0 + 0.38, 1.12, z0 + s * 0.06), (x0 + 0.33, 1.17, z0 + s * 0.13), 0.025, 0.0, n=6), RENNE, bob=b)  # oreilles
        tige = bezier([(x0 + 0.40, 1.13, z0 + s * 0.04), (x0 + 0.36, 1.30, z0 + s * 0.10), (x0 + 0.26, 1.38, z0 + s * 0.14)], 6)
        part(tube(tige, 0.016, 5), BOIS, bob=b)
        part(tube([tige[3], tige[3] + V(0.08, 0.08, s * 0.02)], 0.013, 5), BOIS, bob=b)
        part(tube([tige[5], tige[5] + V(0.02, 0.09, s * 0.01)], 0.012, 5), BOIS, bob=b)
    part(ellipsoid((x0 - 0.34, 0.80, z0), (0.05, 0.06, 0.05), 6, 4), BLANC, bob=b)              # queue
    part(cyl((x0 + 0.16, 0.66, z0), (x0 + 0.16, 0.86, z0), 0.165, n=12, caps=False), ROUGE, bob=b)  # harnais
    part(cyl((x0 + 0.17, 0.66, z0), (x0 + 0.17, 0.72, z0), 0.168, n=12, caps=False), OR, bob=b)
    # pattes : pivot à la hanche, balancement au galop
    for (dx, dz, ph) in ((0.20, -0.08, 0.0), (0.20, 0.08, 0.5), (-0.22, -0.08, 2.4), (-0.22, 0.08, 2.9)):
        hx = x0 + dx; hz = z0 + dz
        tris = cyl((hx, 0.66, hz), (hx, 0.44, hz), 0.045, 0.035, n=6) + cyl((hx, 0.44, hz), (hx + 0.03, 0.26, hz), 0.035, 0.028, n=6)
        part(tris, RENNE, bob=b, swing=[hx, 0.66, hz, phase + ph])
        part(cyl((hx + 0.03, 0.26, hz), (hx + 0.035, 0.22, hz), 0.035, n=6), NOIR, bob=b, swing=[hx, 0.66, hz, phase + ph])


renne(1.55, -0.25, 0.0, rudolph=False)
renne(1.55, 0.25, 0.7)
renne(2.40, -0.25, 1.6, rudolph=True)
renne(2.40, 0.25, 2.3)
# traits (dorés) du traîneau aux rennes, et rênes rouges
for z in (-0.25, 0.25):
    part(tube([(0.80, 0.55, z * 1.2), (1.30, 0.70, z), (1.72, 0.72, z)], 0.015, 5), OR)
    part(tube([(1.72, 0.74, z), (2.57, 0.74, z)], 0.013, 5), OR)
    part(tube([(0.15, 0.88, z * 0.6), (1.0, 0.92, z), (1.95, 0.95, z), (2.7, 1.0, z)], 0.010, 4), "#8E1E1A")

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
