"""Convierte un GLB con esqueleto (MakeHuman/UAL) a G3DJ de libGDX.
Dobla los dedos en la malla y funde los huesos de los dedos en la mano (menos huesos = cabe en GLES2).
Uso: python3 glb2g3dj.py in.glb outdir"""
import json, struct, sys, os, io
import numpy as np
from PIL import Image

src, outdir = sys.argv[1], sys.argv[2]
os.makedirs(outdir, exist_ok=True)
b = open(src, 'rb').read()
jl = struct.unpack('<I', b[12:16])[0]
J = json.loads(b[20:20 + jl])
off = 20 + jl + 8
BIN = b[off:]

def acc(i):
    a = J['accessors'][i]; bv = J['bufferViews'][a['bufferView']]
    ct = {5126: np.float32, 5123: np.uint16, 5125: np.uint32, 5121: np.uint8}[a['componentType']]
    n = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4, 'MAT4': 16}[a['type']]
    start = bv.get('byteOffset', 0) + a.get('byteOffset', 0)
    cnt = a['count'] * n
    arr = np.frombuffer(BIN, dtype=ct, count=cnt, offset=start)
    return arr.reshape(a['count'], n) if n > 1 else arr

def qmat(q):
    x, y, z, w = q
    return np.array([[1-2*(y*y+z*z), 2*(x*y-z*w), 2*(x*z+y*w)],
                     [2*(x*y+z*w), 1-2*(x*x+z*z), 2*(y*z-x*w)],
                     [2*(x*z-y*w), 2*(y*z+x*w), 1-2*(x*x+y*y)]])

def mat_to_q(m):
    t = m[0,0]+m[1,1]+m[2,2]
    if t > 0:
        s = np.sqrt(t+1)*2; w = s/4; x = (m[2,1]-m[1,2])/s; y = (m[0,2]-m[2,0])/s; z = (m[1,0]-m[0,1])/s
    elif m[0,0] > m[1,1] and m[0,0] > m[2,2]:
        s = np.sqrt(1+m[0,0]-m[1,1]-m[2,2])*2; w = (m[2,1]-m[1,2])/s; x = s/4; y = (m[0,1]+m[1,0])/s; z = (m[0,2]+m[2,0])/s
    elif m[1,1] > m[2,2]:
        s = np.sqrt(1+m[1,1]-m[0,0]-m[2,2])*2; w = (m[0,2]-m[2,0])/s; x = (m[0,1]+m[1,0])/s; y = s/4; z = (m[1,2]+m[2,1])/s
    else:
        s = np.sqrt(1+m[2,2]-m[0,0]-m[1,1])*2; w = (m[1,0]-m[0,1])/s; x = (m[0,2]+m[2,0])/s; y = (m[1,2]+m[2,1])/s; z = s/4
    return [x, y, z, w]

nodes = J['nodes']
parent = {}
for i, n in enumerate(nodes):
    for c in n.get('children', []): parent[c] = i
def local(i):
    n = nodes[i]; m = np.eye(4)
    m[:3,:3] = qmat(n.get('rotation', [0,0,0,1])) * np.array(n.get('scale', [1,1,1]))
    m[:3,3] = n.get('translation', [0,0,0])
    return m
world = {}
def W(i):
    if i not in world:
        world[i] = (W(parent[i]) if i in parent else np.eye(4)) @ local(i)
    return world[i]

skin = J['skins'][0]
joints = skin['joints']
ibm = acc(skin['inverseBindMatrices']).reshape(-1, 4, 4).transpose(0, 2, 1)  # column-major -> row
jname = {k: nodes[j]['name'] for k, j in enumerate(joints)}
isfinger = lambda nm: any(nm.startswith(p) for p in ('thumb', 'index', 'middle', 'ring', 'pinky'))
drop = lambda nm: isfinger(nm) or nm == 'ball_leaf_l' or nm == 'ball_leaf_r'
keep = [k for k in range(len(joints)) if not drop(jname[k])]
newidx = {k: n for n, k in enumerate(keep)}
name2k = {v: k for k, v in jname.items()}
def mergeTarget(k):
    nm = jname[k]
    if nm.endswith('_l') and isfinger(nm): return name2k['hand_l']
    if nm.endswith('_r') and isfinger(nm): return name2k['hand_r']
    if nm.startswith('ball_leaf'): return name2k['ball' + nm[-2:]]
    return k

# ---- pose de dedos (rotacion en espacio del mundo alrededor de cada articulacion)
def rotz(a):
    c, s = np.cos(a), np.sin(a); return np.array([[c,-s,0],[s,c,0],[0,0,1]])
def roty(a):
    c, s = np.cos(a), np.sin(a); return np.array([[c,0,s],[0,1,0],[-s,0,c]])
P = {k: np.eye(4) for k in range(len(joints))}
CURL = float(os.environ.get('CURL', '1'))
for side, sg in (('l', 1), ('r', -1)):
    for fn, angs in (('index', (0.45, 0.75, 0.5)), ('middle', (0.5, 0.8, 0.55)), ('ring', (0.55, 0.85, 0.6)), ('pinky', (0.6, 0.9, 0.6)), ('thumb', (0.25, 0.3, 0.25))):
        par = np.eye(4)
        for n in (1, 2, 3):
            k = name2k['%s_0%d_%s' % (fn, n, side)]
            piv = W(joints[k])[:3, 3]
            a = angs[n-1] * CURL
            R = rotz(-sg * a) if fn != 'thumb' else roty(sg * a)
            T = np.eye(4); T[:3,:3] = R; T[:3,3] = piv - R @ piv
            par = T @ par
            P[k] = par.copy()

def tex(imgidx, name, maxs, alpha):
    im = J['images'][imgidx]; bv = J['bufferViews'][im['bufferView']]
    data = BIN[bv.get('byteOffset', 0): bv.get('byteOffset', 0) + bv['byteLength']]
    img = Image.open(io.BytesIO(data))
    img = img.convert('RGBA' if alpha else 'RGB')
    if max(img.size) > maxs: img = img.resize((maxs, maxs), Image.LANCZOS)
    fn = name + ('.png' if alpha else '.jpg')
    if alpha: img.save(os.path.join(outdir, fn), optimize=True)
    else: img.save(os.path.join(outdir, fn), quality=88, optimize=True)
    return fn

def r(v): return round(float(v), 5)

meshes = []; materials = []; meshnodes = []
for ni, n in enumerate(nodes):
    if 'mesh' not in n: continue
    m = J['meshes'][n['mesh']]; pr = m['primitives'][0]; at = pr['attributes']
    pos = acc(at['POSITION']).astype(np.float64); nor = acc(at['NORMAL']).astype(np.float64)
    uv = acc(at['TEXCOORD_0']) if 'TEXCOORD_0' in at else None
    jj = acc(at['JOINTS_0']).astype(int); ww = acc(at['WEIGHTS_0']).astype(np.float64)
    idx = acc(pr['indices']).astype(int)
    # piel con la pose de dedos
    newp = np.zeros_like(pos); newn = np.zeros_like(nor)
    for c in range(4):
        for k in set(jj[:, c].tolist()):
            if np.allclose(P[k], np.eye(4)):
                newp_c = pos; newn_c = nor
            else:
                M = P[k]
                newp_c = pos @ M[:3,:3].T + M[:3,3]; newn_c = nor @ M[:3,:3].T
            sel = (jj[:, c] == k)
            newp[sel] += newp_c[sel] * ww[sel, c:c+1]; newn[sel] += newn_c[sel] * ww[sel, c:c+1]
    ln = np.linalg.norm(newn, axis=1, keepdims=True); newn = newn / np.maximum(ln, 1e-9)
    # fundir huesos
    verts = []
    for v in range(len(pos)):
        d = {}
        for c in range(4):
            if ww[v, c] <= 1e-6: continue
            k = mergeTarget(int(jj[v, c]))
            d[newidx[k]] = d.get(newidx[k], 0) + ww[v, c]
        top = sorted(d.items(), key=lambda t: -t[1])[:4]
        s = sum(w for _, w in top) or 1
        top = [(bi, w / s) for bi, w in top] + [(0, 0.0)] * (4 - len(top))
        row = [r(x) for x in newp[v]] + [r(x) for x in newn[v]]
        if uv is not None: row += [r(uv[v][0]), r(uv[v][1])]
        for bi, w in top: row += [bi, r(w)]
        verts.extend(row)
    attrs = ['POSITION', 'NORMAL'] + (['TEXCOORD0'] if uv is not None else []) + ['BLENDWEIGHT0', 'BLENDWEIGHT1', 'BLENDWEIGHT2', 'BLENDWEIGHT3']
    mid = 'mesh_' + n['name']
    meshes.append({'attributes': attrs, 'vertices': verts, 'parts': [{'id': mid + '_p', 'type': 'TRIANGLES', 'indices': idx.tolist()}]})
    mt = J['materials'][pr['material']]; pbr = mt['pbrMetallicRoughness']
    fac = pbr.get('baseColorFactor', [1,1,1,1])
    mat = {'id': 'mat_' + n['name'], 'diffuse': [r(fac[0]), r(fac[1]), r(fac[2])], 'opacity': 1.0, 'shininess': 8 if n['name'] != 'eyes' else 60}
    if 'baseColorTexture' in pbr:
        ti = J['textures'][pbr['baseColorTexture']['index']]['source']
        alpha = mt.get('alphaMode', 'OPAQUE') != 'OPAQUE'
        mat['textures'] = [{'id': 't_' + n['name'], 'filename': tex(ti, 'c_' + n['name'], 512 if alpha or n['name'] in ('eyes', 'teeth', 'tongue') else 1024, alpha), 'type': 'DIFFUSE'}]
    if mt.get('alphaMode') == 'MASK': mat['alphaTest'] = mt.get('alphaCutoff', 0.5)
    if mt.get('doubleSided'): mat['doubleSided'] = True
    materials.append(mat)
    bones = []
    for k in keep:
        M = np.linalg.inv(np.linalg.inv(ibm[k]))  # ibm = inverse bind (mundo->hueso)
        M = W(joints[k])   # libGDX guarda la pose de reposo y la invierte al cargar
        sc = np.linalg.norm(M[:3, 0])
        R = M[:3, :3] / sc
        bones.append({'node': jname[k], 'translation': [r(x) for x in M[:3, 3]], 'rotation': [r(x) for x in mat_to_q(R)], 'scale': [r(sc)] * 3})
    meshnodes.append({'id': 'node_' + n['name'], 'parts': [{'meshpartid': mid + '_p', 'materialid': mat['id'], 'bones': bones}]})

# jerarquia de huesos
def build(i):
    nm = nodes[i]['name']
    k = joints.index(i)
    d = {'id': nm, 'translation': [r(x) for x in nodes[i].get('translation', [0,0,0])],
         'rotation': [r(x) for x in nodes[i].get('rotation', [0,0,0,1])], 'scale': [1, 1, 1]}
    ch = [build(c) for c in nodes[i].get('children', []) if c in joints and not drop(nodes[c]['name'])]
    if ch: d['children'] = ch
    return d
rootnode = build(joints[0])
out = {'version': [0, 1], 'id': 'hero', 'meshes': meshes, 'materials': materials, 'nodes': [rootnode] + meshnodes, 'animations': []}
json.dump(out, open(os.path.join(outdir, 'hero.g3dj'), 'w'), separators=(',', ':'))
print('ok', len(keep), 'huesos;', sum(len(m['vertices']) for m in meshes) // 16, 'vertices aprox')
