"""절차적 3D 모델 도구: 단면(높이, 반지름)을 돌려서 만드는 회전체와 OBJ/GLB 내보내기."""
import numpy as np
from scipy.interpolate import CubicSpline

def smooth_profile(points, n):
    """(높이, 반지름) 조절점을 호 길이 기준으로 부드럽게 n개로 다시 뽑는다."""
    p = np.array(points, float)
    d = np.r_[0, np.cumsum(np.hypot(*np.diff(p, axis=0).T))]
    cs_y, cs_r = CubicSpline(d, p[:, 0]), CubicSpline(d, p[:, 1])
    t = np.linspace(0, d[-1], n)
    return np.c_[cs_y(t), np.maximum(cs_r(t), 0)]

def lathe(profile, nt, radial=None, uv_v=None, flip=False):
    """profile: (n,2) [y,r]. radial(theta,y)->곱해지는 값. 반환: verts, uvs, faces (세로 n × 가로 nt+1, 이음매 중복)."""
    n = len(profile)
    th = np.linspace(0, 2*np.pi, nt+1)
    Y = np.repeat(profile[:, 0][:, None], nt+1, 1)
    R = np.repeat(profile[:, 1][:, None], nt+1, 1)
    T = np.repeat(th[None, :], n, 0)
    if radial is not None:
        R = R * radial(T, Y)
    V = np.stack([R*np.cos(T), Y, R*np.sin(T)], -1).reshape(-1, 3)
    v = (profile[:, 0]-profile[0, 0])/(profile[-1, 0]-profile[0, 0]) if uv_v is None else uv_v
    UV = np.stack([1-T/(2*np.pi), np.repeat(v[:, None], nt+1, 1)], -1).reshape(-1, 2)
    F = []
    for i in range(n-1):
        for j in range(nt):
            a, b = i*(nt+1)+j, i*(nt+1)+j+1
            c, d = (i+1)*(nt+1)+j, (i+1)*(nt+1)+j+1
            F += [(a, b, d), (a, d, c)] if not flip else [(a, d, b), (a, c, d)]
    return V, UV, np.array(F)

def disc(y, r, nt, up=True, rad=None):
    th = np.linspace(0, 2*np.pi, nt+1)
    c = np.array([[0, y, 0]])
    ring = np.stack([r*np.cos(th), np.full_like(th, y), r*np.sin(th)], -1)
    V = np.r_[c, ring]
    UV = np.r_[[[0.5, 0.5]], np.stack([0.5+0.5*np.cos(th), 0.5+0.5*np.sin(th)], -1)]
    F = [(0, i+1, i+2) if up else (0, i+2, i+1) for i in range(nt)]
    return V, UV, np.array(F)

def merge(parts):
    V, UV, F, o = [], [], [], 0
    for v, uv, f in parts:
        V.append(v); UV.append(uv); F.append(f+o); o += len(v)
    return np.vstack(V), np.vstack(UV), np.vstack(F)

def normals(V, F):
    n = np.zeros_like(V)
    tri = V[F]
    fn = np.cross(tri[:, 1]-tri[:, 0], tri[:, 2]-tri[:, 0])
    for k in range(3):
        np.add.at(n, F[:, k], fn)
    l = np.linalg.norm(n, axis=1, keepdims=True); l[l == 0] = 1
    return n/l

def write_obj(path, name, meshes, scale=1.0):
    """meshes: {재질이름: (V,UV,F)}. OBJ + MTL 한 쌍으로 쓴다(법선 포함)."""
    mtl = path.rsplit('.', 1)[0] + '.mtl'
    out = [f"mtllib {mtl.split('/')[-1]}", f"o {name}"]
    off = 0
    for mat, (V, UV, F) in meshes.items():
        N = normals(V, F)
        out.append(f"g {mat}\nusemtl {mat}")
        out += [f"v {x*scale:.5f} {y*scale:.5f} {z*scale:.5f}" for x, y, z in V]
        out += [f"vt {u:.5f} {v:.5f}" for u, v in UV]
        out += [f"vn {x:.4f} {y:.4f} {z:.4f}" for x, y, z in N]
        for a, b, c in F + off + 1:
            out.append(f"f {a}/{a}/{a} {b}/{b}/{b} {c}/{c}/{c}")
        off += len(V)
    open(path, 'w').write("\n".join(out) + "\n")
