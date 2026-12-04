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
    for t in ok:
        for p in t:
            flat += [round(float(v), 4) for v in p]
    parts.append({"c": couleur, "t": flat, "bob": bob, "swing": swing})


def V(*a):
    return np.array(a, dtype=float)


def box(c, s):
    c = V(*c); s = V(*s) / 2
    pts = [c + s * V(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]
    f = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]
    out = []
    for a, b, cc, d in f:
        out += [(pts[a], pts[b], pts[cc]), (pts[a], pts[cc], pts[d])]
    return out


def ellipsoid(c, r, nu=12, nv=8):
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
NOIR = "#2B2B33"; RENNE = "#B9814A"; RENNE_C = "#E8C79C"; BOIS = "#7A4E2A"; VERT = "#2E9E5A"; BLEU = "#2F7BFF"

# ---------- le traîneau ----------
profil = [(-0.78, 0.30), (0.42, 0.30), (0.62, 0.40), (0.74, 0.58), (0.76, 0.78), (0.68, 0.90), (0.58, 0.86),
          (0.62, 0.74), (0.55, 0.62), (0.40, 0.58), (-0.30, 0.60), (-0.50, 0.72), (-0.62, 0.98), (-0.74, 1.04), (-0.84, 0.96)]
for z in (-0.44, 0.38):
    part(extrude(profil, z, z + 0.06), ROUGE)
part(box((-0.18, 0.33, 0), (1.18, 0.06, 0.82)), ROUGE_F)          # plancher
part(box((-0.79, 0.62, 0), (0.08, 0.62, 0.82)), ROUGE_F)          # dossier
part(box((0.55, 0.46, 0), (0.10, 0.30, 0.82)), ROUGE_F)           # avant
part(box((-0.55, 0.55, 0), (0.42, 0.22, 0.80)), "#E04B44")         # banquette
# liseré doré le long du haut des flancs
bord = [(0.68, 0.90), (0.62, 0.74), (0.55, 0.62), (0.40, 0.58), (-0.30, 0.60), (-0.50, 0.72), (-0.62, 0.98), (-0.74, 1.04)]
for z in (-0.47, 0.47):
    part(tube([(x, y, z) for x, y in bord], 0.022, 6), OR)
# volute dorée à l'avant
for z in (-0.47, 0.47):
    part(tube(bezier([(0.70, 0.62, z), (0.86, 0.80, z), (0.70, 0.98, z), (0.60, 0.88, z)], 10), 0.03, 6), OR)
# patins
for z in (-0.40, 0.40):
    chemin = bezier([(-0.95, 0.10, z), (-0.2, 0.0, z), (0.6, 0.0, z), (1.05, 0.02, z), (1.10, 0.30, z), (0.92, 0.36, z)], 22)
    part(tube(chemin, 0.035, 7), OR)
    for x in (-0.6, -0.05, 0.45):
        part(cyl((x, 0.02, z), (x, 0.31, z), 0.025, n=6), OR)

# ---------- le sac et les cadeaux ----------
part(ellipsoid((-0.58, 1.02, 0.0), (0.26, 0.34, 0.30)), "#C0392B")
part(cyl((-0.58, 1.30, 0), (-0.62, 1.42, 0), 0.06, 0.09, n=8), "#C0392B")
part(cyl((-0.58, 1.31, 0), (-0.58, 1.35, 0), 0.075, n=10), OR)
for (x, y, z, s, c) in [(-0.40, 0.78, 0.26, 0.20, VERT), (-0.40, 0.76, -0.24, 0.18, BLEU), (-0.30, 0.97, 0.22, 0.14, OR)]:
    part(box((x, y, z), (s, s, s)), c)
    part(box((x, y, z), (s * 1.02, s * 1.02, s * 0.22)), BLANC)
    part(box((x, y, z), (s * 0.22, s * 1.02, s * 1.02)), BLANC)

# ---------- le père Noël ----------
part(ellipsoid((-0.18, 0.86, 0), (0.25, 0.30, 0.27)), ROUGE)                       # corps
part(cyl((-0.18, 0.74, 0), (-0.18, 0.80, 0), 0.265, n=14), NOIR)                    # ceinture
part(box((-0.04, 0.77, 0), (0.06, 0.08, 0.10)), OR)                                 # boucle
part(cyl((-0.18, 0.62, 0), (-0.18, 0.66, 0), 0.25, n=14), BLANC)                    # bas de manteau
part(ellipsoid((-0.15, 1.24, 0), (0.14, 0.14, 0.14)), PEAU)                         # tête
part(ellipsoid((-0.06, 1.15, 0), (0.12, 0.15, 0.15), 10, 6), BLANC)                 # barbe
part(ellipsoid((-0.02, 1.22, 0.0), (0.035, 0.03, 0.035), 6, 4), "#F09A8A")         # nez
part(cyl((-0.16, 1.32, 0), (-0.38, 1.58, 0), 0.15, 0.0, n=12), ROUGE)               # bonnet
part(cyl((-0.16, 1.31, 0), (-0.17, 1.35, 0), 0.155, n=12), BLANC)
part(ellipsoid((-0.39, 1.59, 0), (0.05, 0.05, 0.05), 6, 4), BLANC)
for z in (-0.2, 0.2):
    part(cyl((-0.16, 1.00, z), (0.12, 0.88, z * 0.9), 0.065, n=8), ROUGE)          # bras
    part(ellipsoid((0.15, 0.87, z * 0.85), (0.06, 0.06, 0.06), 6, 4), NOIR)        # moufles
    part(cyl((0.05, 0.46, z * 0.6), (0.30, 0.48, z * 0.6), 0.07, n=8), ROUGE_F)    # jambes
    part(ellipsoid((0.33, 0.46, z * 0.6), (0.09, 0.06, 0.07), 6, 4), NOIR)         # bottes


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
json.dump({"taille": [round(float(v), 3) for v in (mx - mn)], "parts": parts}, open("/home/claude/traineau3d/traineau3d.json", "w"), separators=(",", ":"))
