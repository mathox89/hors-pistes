"""Décors des écrans de mort, rendus par Blender : python scenes.py tombe|liste sortie.png [largeur] [échantillons]"""
import math
import random
import sys

import bpy

quoi, sortie = sys.argv[1:3]
largeur = int(sys.argv[3]) if len(sys.argv) > 3 else 1600
essais = int(sys.argv[4]) if len(sys.argv) > 4 else 160
random.seed(7)
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.samples = essais
scene.cycles.use_denoising = True
scene.cycles.volume_step_rate = 4
scene.render.resolution_x = largeur
scene.render.resolution_y = largeur * 9 // 16
scene.view_settings.view_transform = "AgX"
scene.view_settings.look = "AgX - Medium High Contrast"
monde = bpy.data.worlds.new("m")
scene.world = monde
monde.use_nodes = True
fond = next(n for n in monde.node_tree.nodes if n.type == "BACKGROUND")


def matiere(nom, couleur, rugueux=0.8, relief=0.0, echelle=8.0, autre=None, etire=(1, 1, 1), detail=12, grain=0, **plus):
    """Matière à deux teintes mêlées par un bruit, qui creuse aussi la surface."""
    m = bpy.data.materials.new(nom)
    m.use_nodes = True
    a = m.node_tree
    p = next(n for n in a.nodes if n.type == "BSDF_PRINCIPLED")
    p.inputs["Roughness"].default_value = rugueux
    for k, v in plus.items():
        p.inputs[k.replace("_", " ")].default_value = v
    lieu = a.nodes.new("ShaderNodeTexCoord")
    place = a.nodes.new("ShaderNodeMapping")
    place.inputs["Scale"].default_value = etire
    bruit = a.nodes.new("ShaderNodeTexNoise")
    bruit.inputs["Scale"].default_value = echelle
    bruit.inputs["Detail"].default_value = detail
    bruit.inputs["Roughness"].default_value = 0.65
    a.links.new(lieu.outputs["Object"], place.inputs["Vector"])
    a.links.new(place.outputs["Vector"], bruit.inputs["Vector"])
    rampe = a.nodes.new("ShaderNodeValToRGB")
    rampe.color_ramp.elements[0].position = 0.35
    rampe.color_ramp.elements[1].position = 0.68
    rampe.color_ramp.elements[0].color = (*couleur, 1)
    rampe.color_ramp.elements[1].color = (*(autre or couleur), 1)
    a.links.new(bruit.outputs["Fac"] if "Fac" in bruit.outputs else bruit.outputs[0], rampe.inputs[0])
    a.links.new(rampe.outputs["Color"], p.inputs["Base Color"])
    if grain:
        # Un second bruit, bien plus fin : grain de la pierre, fibres du papier.
        fin = a.nodes.new("ShaderNodeTexNoise")
        fin.inputs["Scale"].default_value = grain
        fin.inputs["Detail"].default_value = 10
        fin.inputs["Roughness"].default_value = 0.75
        a.links.new(place.outputs["Vector"], fin.inputs["Vector"])
        tons = a.nodes.new("ShaderNodeValToRGB")
        tons.color_ramp.elements[0].position = 0.36
        tons.color_ramp.elements[1].position = 0.62
        tons.color_ramp.elements[0].color = (0.30, 0.30, 0.30, 1)
        tons.color_ramp.elements[1].color = (1.15, 1.15, 1.15, 1)
        a.links.new(fin.outputs[0], tons.inputs[0])
        mele = a.nodes.new("ShaderNodeMixRGB")
        mele.blend_type = "MULTIPLY"
        mele.inputs["Fac"].default_value = 0.85
        a.links.new(rampe.outputs["Color"], mele.inputs["Color1"])
        a.links.new(tons.outputs["Color"], mele.inputs["Color2"])
        a.links.new(mele.outputs[0], p.inputs["Base Color"])
        bruit = fin
    if relief:
        b = a.nodes.new("ShaderNodeBump")
        b.inputs["Strength"].default_value = relief
        b.inputs["Distance"].default_value = 0.05
        a.links.new(bruit.outputs["Fac"] if "Fac" in bruit.outputs else bruit.outputs[0], b.inputs["Height"])
        a.links.new(b.outputs["Normal"], p.inputs["Normal"])
    return m


def poser(objet, m, lisse=True):
    objet.data.materials.append(m)
    if lisse:
        for f in objet.data.polygons:
            f.use_smooth = True
    return objet


def bosseler(objet, force, taille, detail=3, genre="CLOUDS"):
    t = bpy.data.textures.new("t", genre)
    t.noise_scale = taille
    if genre == "CLOUDS":
        t.noise_depth = detail
    d = objet.modifiers.new("b", "DISPLACE")
    d.texture = t
    d.strength = force
    d.texture_coords = "GLOBAL"
    return objet


def forme(points, epaisseur, nom="forme"):
    """Un contour plan (x, z) épaissi selon y."""
    m = bpy.data.meshes.new(nom)
    n = len(points)
    v = [(x, -epaisseur / 2, z) for x, z in points] + [(x, epaisseur / 2, z) for x, z in points]
    f = [tuple(range(n)), tuple(range(2 * n - 1, n - 1, -1))] + [(i, i + n, (i + 1) % n + n, (i + 1) % n) for i in range(n)]
    m.from_pydata(v, [], f)
    m.update()
    o = bpy.data.objects.new(nom, m)
    scene.collection.objects.link(o)
    return o


def tube(points, rayon, m, fin=None):
    c = bpy.data.curves.new("c", "CURVE")
    c.dimensions = "3D"
    c.bevel_depth = rayon
    c.bevel_resolution = 3
    s = c.splines.new("POLY")
    s.points.add(len(points) - 1)
    for i, p in enumerate(points):
        s.points[i].co = (*p, 1)
        if fin is not None:
            s.points[i].radius = 1 + (fin - 1) * i / max(1, len(points) - 1)
    o = bpy.data.objects.new("c", c)
    scene.collection.objects.link(o)
    c.materials.append(m)
    return o


def lampe(genre, lieu, puissance, couleur, taille=0.2, vers=None):
    d = bpy.data.lights.new("l", genre)
    d.energy = puissance
    d.color = couleur
    if genre == "AREA":
        d.size = taille
    elif genre == "SUN":
        d.angle = taille
    else:
        d.shadow_soft_size = taille
    o = bpy.data.objects.new("l", d)
    o.location = lieu
    scene.collection.objects.link(o)
    if vers:
        viser(o, vers)
    return o


def viser(o, but):
    from mathutils import Vector
    o.rotation_euler = (Vector(but) - Vector(o.location)).to_track_quat("-Z", "Y").to_euler()


def camera(lieu, but, focale):
    d = bpy.data.cameras.new("cam")
    d.lens = focale
    o = bpy.data.objects.new("cam", d)
    o.location = lieu
    scene.collection.objects.link(o)
    viser(o, but)
    scene.camera = o
    return d


def lueur(couleur, force):
    m = bpy.data.materials.new("lueur")
    m.use_nodes = True
    p = next(n for n in m.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    p.inputs["Emission Color"].default_value = (*couleur, 1)
    p.inputs["Emission Strength"].default_value = force
    return m


def branche(p, direction, longueur, rayon, m, reste):
    pts = [p]
    x, y, z = p
    a, b, c = direction
    for _ in range(6):
        a += random.uniform(-0.22, 0.22)
        b += random.uniform(-0.12, 0.12)
        c += random.uniform(-0.12, 0.16)
        n = math.sqrt(a * a + b * b + c * c)
        x, y, z = x + a / n * longueur / 6, y + b / n * longueur / 6, z + c / n * longueur / 6
        pts.append((x, y, z))
    tube(pts, rayon, m, 0.55)
    if reste:
        for k in range(3 if reste > 1 else 4):
            q = pts[random.randint(3, 6)]
            branche(q, (a + random.uniform(-1.2, 1.2), b + random.uniform(-0.5, 0.5), c * 0.7 + random.uniform(-0.2, 0.5)), longueur * random.uniform(0.5, 0.72), rayon * 0.5, m, reste - 1)


def neige():
    m = matiere("neige", (0.74, 0.80, 0.90), 0.55, 0.25, 26, (0.86, 0.90, 0.97))
    p = next(n for n in m.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    p.inputs["Subsurface Weight"].default_value = 0.35
    p.inputs["Subsurface Radius"].default_value = (0.05, 0.07, 0.10)
    return m


def tombe():
    fond.inputs[0].default_value = (0.010, 0.016, 0.030, 1)
    fond.inputs[1].default_value = 1.0
    blanc = neige()
    pierre = matiere("pierre", (0.10, 0.105, 0.11), 0.93, 0.9, 2.2, (0.42, 0.42, 0.40), detail=15, grain=13)
    # Sol enneigé, creusé devant la pierre.
    bpy.ops.mesh.primitive_grid_add(x_subdivisions=420, y_subdivisions=420, size=26, location=(0, 6, 0))
    sol = bpy.context.object
    for v in sol.data.vertices:
        x, y = v.co.x, v.co.y + 6
        v.co.z += 0.22 * math.exp(-((x / 1.15) ** 4) - ((y + 0.95) / 0.75) ** 2) + 0.10 * math.exp(-(x / 1.5) ** 2 - (y / 0.5) ** 2)
    bosseler(poser(sol, blanc), 0.30, 1.5, 4)
    # La pierre : arrondie en haut, avec deux épaules.
    pts = [(-0.95, -0.4), (0.95, -0.4), (0.95, 1.72)]
    pts += [(0.80 + 0.15 * math.cos(a), 1.72 + 0.12 * math.sin(a)) for a in [i * math.pi / 2 / 6 for i in range(1, 7)]]
    pts += [(0.74 * math.cos(a), 1.84 + 0.66 * math.sin(a)) for a in [i * math.pi / 40 for i in range(41)]]
    pts += [(-0.80 - 0.15 * math.sin(a), 1.72 + 0.12 * math.cos(a)) for a in [i * math.pi / 2 / 6 for i in range(7)]]
    dalle = forme(pts, 0.30, "dalle")
    b = dalle.modifiers.new("bord", "BEVEL")
    b.width = 0.035
    b.segments = 3
    b.limit_method = "ANGLE"
    r = dalle.modifiers.new("r", "REMESH")
    r.mode = "VOXEL"
    r.voxel_size = 0.014
    bosseler(poser(dalle, pierre), 0.045, 0.32, 5)
    dalle.rotation_euler = (math.radians(-1.5), 0, 0)
    # Neige posée dessus.
    haut = []
    for i in range(61):
        a = math.pi * i / 60
        haut.append((0.80 * math.cos(a), 1.86 + 0.66 * math.sin(a)))
    for i in range(12, 49):
        x, z = haut[i]
        bord = math.sin(math.pi * (i - 12) / 36)
        bpy.ops.mesh.primitive_uv_sphere_add(segments=20, ring_count=12, radius=1, location=(x, 0.0, z + 0.015))
        bpy.context.object.scale = (0.085, 0.17, 0.035 + 0.085 * bord ** 0.7)
    for sens in (-1, 1):
        for i in range(5):
            bpy.ops.mesh.primitive_uv_sphere_add(segments=20, ring_count=12, radius=1, location=(sens * (0.78 + 0.04 * i), 0, 1.86))
            bpy.context.object.scale = (0.05, 0.16, 0.05 + 0.015 * math.sin(i))
    boules = [o for o in scene.collection.objects if o.name.startswith("Sphere")]
    bpy.ops.object.select_all(action="DESELECT")
    for o in boules:
        o.select_set(True)
    bpy.context.view_layer.objects.active = boules[0]
    bpy.ops.object.join()
    capuchon = bpy.context.object
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
    r = capuchon.modifiers.new("r", "REMESH")
    r.mode = "VOXEL"
    r.voxel_size = 0.014
    l = capuchon.modifiers.new("l", "SMOOTH")
    l.iterations = 12
    bosseler(poser(capuchon, blanc), 0.03, 0.12)
    # Lanterne, sucre d'orge brisé, boule de Noël.
    avant = set(scene.collection.objects)
    metal = matiere("metal", (0.015, 0.014, 0.013), 0.45, 0.2, 30, (0.05, 0.035, 0.02), Metallic=0.9)
    lx, ly = -1.62, -0.85
    for z, r1, h in ((0.24, 0.17, 0.05), (0.70, 0.17, 0.04), (0.77, 0.10, 0.10)):
        bpy.ops.mesh.primitive_cylinder_add(vertices=24, radius=r1, depth=h, location=(lx, ly, z))
        poser(bpy.context.object, metal, False)
    for i in range(4):
        a = math.pi / 4 + i * math.pi / 2
        tube([(lx + 0.14 * math.cos(a), ly + 0.14 * math.sin(a), 0.24), (lx + 0.14 * math.cos(a), ly + 0.14 * math.sin(a), 0.70)], 0.012, metal)
    tube([(lx + 0.13 * math.cos(a), ly, 0.80 + 0.17 * math.sin(a)) for a in [i * math.pi / 12 for i in range(13)]], 0.010, metal)
    bpy.ops.mesh.primitive_uv_sphere_add(radius=0.035, location=(lx, ly, 0.43))
    bpy.context.object.scale = (1, 1, 2.0)
    poser(bpy.context.object, lueur((1.0, 0.45, 0.10), 14))
    lampe("POINT", (lx, ly - 0.02, 0.47), 60, (1.0, 0.50, 0.17), 0.05)
    for o in set(scene.collection.objects) - avant:
        o.location.z -= 0.17
    rouge = matiere("boule", (0.35, 0.01, 0.01), 0.12, Coat_Weight=1.0)
    bpy.ops.mesh.primitive_uv_sphere_add(segments=48, ring_count=32, radius=0.13, location=(1.25, -0.95, 0.20))
    poser(bpy.context.object, rouge)
    raye = bpy.data.materials.new("raye")
    raye.use_nodes = True
    a = raye.node_tree
    p = next(n for n in a.nodes if n.type == "BSDF_PRINCIPLED")
    p.inputs["Roughness"].default_value = 0.2
    onde = a.nodes.new("ShaderNodeTexWave")
    onde.bands_direction = "DIAGONAL"
    onde.inputs["Scale"].default_value = 3.2
    lieu = a.nodes.new("ShaderNodeTexCoord")
    rampe = a.nodes.new("ShaderNodeValToRGB")
    rampe.color_ramp.interpolation = "CONSTANT"
    rampe.color_ramp.elements[0].color = (0.75, 0.72, 0.68, 1)
    rampe.color_ramp.elements[1].color = (0.45, 0.01, 0.01, 1)
    rampe.color_ramp.elements[1].position = 0.5
    a.links.new(lieu.outputs["Object"], onde.inputs["Vector"])
    a.links.new(onde.outputs["Color"], rampe.inputs[0])
    a.links.new(rampe.outputs["Color"], p.inputs["Base Color"])
    tube([(1.52, -0.7, 0.05), (1.56, -0.7, 0.62)] + [(1.70 + 0.14 * math.cos(math.pi - t), -0.7, 0.68 + 0.15 * math.sin(t)) for t in [i * math.pi / 10 for i in range(11)]], 0.045, raye).location.z = -0.22
    # Autres tombes, grille et arbres nus dans le brouillard.
    for x, y, t, i in ((-3.4, 3.6, 0.85, 5), (-1.9, 6.2, 0.8, -7), (2.6, 4.6, 0.9, 6), (4.6, 7.0, 0.9, -4), (5.0, 3.0, 0.7, 10), (-5.6, 6.5, 0.9, -6)):
        o = forme([(px * t, pz * t) for px, pz in pts], 0.28)
        o.location = (x, y, -0.05)
        o.rotation_euler = (0, math.radians(i), math.radians(i * 2))
        poser(o, pierre, False)
    for x, y in ((-3.0, 5.2), (3.7, 5.8)):
        tube([(x, y, 0), (x, y, 1.9)], 0.07, pierre)
        tube([(x - 0.5, y, 1.35), (x + 0.5, y, 1.35)], 0.07, pierre)
    for i in range(46):
        x = -8 + i * 0.36
        tube([(x, 9, 0), (x, 9, 1.7), (x, 9, 1.95)], 0.028, metal)
    for z in (0.5, 1.5):
        tube([(-9, 9, z), (9, 9, z)], 0.028, metal)
    ecorce = matiere("ecorce", (0.018, 0.015, 0.013), 0.95, 0.5, 14, (0.05, 0.045, 0.04))
    for x, y, h in ((-3.9, 7.4, 4.6), (4.3, 8.2, 5.0), (-7.0, 10.5, 5.5), (7.6, 11, 5.5), (1.6, 12, 5.0), (-1.6, 13, 5.2)):
        branche((x, y, -0.2), (random.uniform(-0.2, 0.2), 0, 1), h * 0.62, 0.17, ecorce, 4)
    # Brouillard et lune derrière.
    bpy.ops.mesh.primitive_cube_add(size=1, location=(0, 8, 3))
    cube = bpy.context.object
    cube.scale = (40, 22, 10)
    v = bpy.data.materials.new("air")
    v.use_nodes = True
    v.node_tree.nodes.clear()
    d = v.node_tree.nodes.new("ShaderNodeVolumePrincipled")
    d.inputs["Density"].default_value = 0.042
    d.inputs["Color"].default_value = (0.75, 0.84, 1, 1)
    d.inputs["Anisotropy"].default_value = 0.4
    o = v.node_tree.nodes.new("ShaderNodeOutputMaterial")
    v.node_tree.links.new(d.outputs[0], o.inputs["Volume"])
    cube.data.materials.append(v)
    lampe("AREA", (3.5, 16, 7.5), 1900, (0.45, 0.62, 1.0), 3.5, (0, 0, 1))
    lampe("AREA", (2.8, -5.2, 4.6), 330, (0.52, 0.66, 1.0), 1.6, (0, 0, 1.2))
    c = camera((0, -5.9, 1.42), (0, 0, 1.30), 37)
    c.dof.use_dof = True
    c.dof.focus_distance = 5.75
    c.dof.aperture_fstop = 1.6


def liste():
    fond.inputs[0].default_value = (0.006, 0.007, 0.010, 1)
    bois = matiere("bois", (0.020, 0.010, 0.005), 0.5, 0.35, 3.0, (0.095, 0.045, 0.020), (0.35, 7, 1), 14)
    for i in range(9):
        bpy.ops.mesh.primitive_cube_add(size=1, location=(random.uniform(-0.3, 0.3), -3.2 + i * 0.80, -0.1 + random.uniform(-0.008, 0.008)))
        o = bpy.context.object
        o.scale = (14, 0.785, 0.2)
        bpy.ops.object.transform_apply(location=False, scale=True)
        o.modifiers.new("b", "BEVEL").width = 0.018
        poser(o, bois, False)
    # Parchemin : bords déchirés, coins qui se relèvent.
    papier = matiere("papier", (0.40, 0.265, 0.13), 0.9, 0.25, 1.6, (0.78, 0.62, 0.40), detail=15, grain=9)
    papier.use_backface_culling = False
    a = papier.node_tree
    p = next(n for n in a.nodes if n.type == "BSDF_PRINCIPLED")
    nx, ny, l, h = 220, 300, 2.05, 2.02
    m = bpy.data.meshes.new("papier")
    ph = [random.uniform(0, 6.28) for _ in range(12)]

    def dent(t, k):
        return sum(math.sin(t * f + ph[(k + i) % 12]) * q for i, (f, q) in enumerate(((3.1, 0.016), (7.7, 0.012), (17, 0.008), (41, 0.007), (83, 0.004))))

    v, f = [], []
    for j in range(ny + 1):
        for i in range(nx + 1):
            s, t = i / nx * 2 - 1, j / ny * 2 - 1
            x = s * (l + dent(t * 3, 0 if s < 0 else 5) * abs(s) ** 12)
            y = t * (h + dent(s * 3, 2 if t < 0 else 8) * abs(t) ** 12)
            z = 0.02 + 0.34 * max(0, abs(s) - 0.72) ** 2 * 4 * (0.4 + 0.6 * t * t) + 0.45 * max(0, abs(s) + abs(t) - 1.76) ** 2 * 6 + 0.006 * math.sin(s * 9 + t * 4)
            v.append((x, y, z))
            if i < nx and j < ny:
                q = j * (nx + 1) + i
                f.append((q, q + 1, q + nx + 2, q + nx + 1))
    m.from_pydata(v, [], f)
    m.update()
    o = bpy.data.objects.new("papier", m)
    scene.collection.objects.link(o)
    bosseler(poser(o, papier), 0.030, 0.7, 4)
    o.modifiers.new("e", "SOLIDIFY").thickness = 0.008
    # Bords roussis : la couleur s'assombrit en s'éloignant du centre.
    lieu = a.nodes.new("ShaderNodeTexCoord")
    sep = a.nodes.new("ShaderNodeSeparateXYZ")
    a.links.new(lieu.outputs["Object"], sep.inputs[0])
    sommes = []
    for axe, taille in (("X", l), ("Y", h)):
        u = a.nodes.new("ShaderNodeMath"); u.operation = "ABSOLUTE"
        a.links.new(sep.outputs[axe], u.inputs[0])
        w = a.nodes.new("ShaderNodeMapRange")
        w.inputs["From Min"].default_value = taille * 0.80
        w.inputs["From Max"].default_value = taille * 1.0
        a.links.new(u.outputs[0], w.inputs["Value"])
        sommes.append(w)
    plus = a.nodes.new("ShaderNodeMath"); plus.operation = "ADD"
    plus.use_clamp = True
    a.links.new(sommes[0].outputs[0], plus.inputs[0]); a.links.new(sommes[1].outputs[0], plus.inputs[1])
    mele = a.nodes.new("ShaderNodeMixRGB")
    mele.blend_type = "MULTIPLY"
    mele.inputs["Color2"].default_value = (0.16, 0.075, 0.03, 1)
    ancien = p.inputs["Base Color"].links[0].from_socket
    a.links.new(plus.outputs[0], mele.inputs["Fac"]); a.links.new(ancien, mele.inputs["Color1"]); a.links.new(mele.outputs[0], p.inputs["Base Color"])
    # Bougie.
    cire = matiere("cire", (0.62, 0.50, 0.33), 0.45, 0.1, 6, Subsurface_Weight=0.8, Subsurface_Radius=(0.3, 0.12, 0.05))
    bx, by = -2.95, 0.55
    bpy.ops.mesh.primitive_cylinder_add(vertices=64, radius=0.27, depth=0.75, location=(bx, by, 0.36))
    o = bpy.context.object
    b = o.modifiers.new("b", "BEVEL"); b.width = 0.05; b.segments = 5
    bosseler(poser(o, cire), 0.05, 0.25)
    for _ in range(9):
        t = random.uniform(0, 6.28)
        bpy.ops.mesh.primitive_uv_sphere_add(radius=1, location=(bx + 0.30 * math.cos(t), by + 0.30 * math.sin(t), 0.02))
        bpy.context.object.scale = (random.uniform(0.08, 0.16), random.uniform(0.08, 0.16), 0.04)
        poser(bpy.context.object, cire)
    bpy.ops.mesh.primitive_uv_sphere_add(radius=0.045, location=(bx, by, 0.90))
    bpy.context.object.scale = (1, 1, 2.4)
    poser(bpy.context.object, lueur((1.0, 0.42, 0.09), 14))
    lampe("POINT", (bx + 0.05, by, 1.9), 330, (1.0, 0.56, 0.25), 0.10)
    # Encrier et plume.
    verre = matiere("verre", (0.01, 0.012, 0.02), 0.08, Coat_Weight=1.0)
    ex, ey = 2.95, 0.95
    for r1, h1, z in ((0.30, 0.30, 0.15), (0.17, 0.12, 0.34), (0.20, 0.05, 0.42)):
        bpy.ops.mesh.primitive_cylinder_add(vertices=48, radius=r1, depth=h1, location=(ex, ey, z))
        o = bpy.context.object
        b = o.modifiers.new("b", "BEVEL"); b.width = 0.04; b.segments = 4
        poser(o, verre)
    plume = matiere("plume", (0.055, 0.050, 0.050), 0.7, 0.5, 5, (0.20, 0.18, 0.17), (1, 26, 1))
    v, f = [], []
    n = 90
    for i in range(n + 1):
        t = i / n
        w = 0.0 if t < 0.24 else 0.24 * math.sin(math.pi * ((t - 0.24) / 0.76) ** 0.6) ** 0.8
        w *= 1 - 0.30 * (random.random() < 0.10)
        cx, cy, cz = 2.45 + 0.55 * t + 0.28 * t * t, -0.95 + 2.6 * t - 0.5 * t - 1.0, 0.05 + 0.25 * math.sin(t * math.pi) + 0.10 * t
        v += [(cx - w * 0.9, cy + w * 0.75, cz + 0.05 * w), (cx, cy, cz + 0.02), (cx + w * 0.7, cy + w * 0.20, cz)]
        if i < n:
            q = i * 3
            f += [(q, q + 1, q + 4, q + 3), (q + 1, q + 2, q + 5, q + 4)]
    m = bpy.data.meshes.new("plume")
    m.from_pydata(v, [], f)
    m.update()
    o = bpy.data.objects.new("plume", m)
    scene.collection.objects.link(o)
    poser(o, plume)
    tube([v[i * 3 + 1] for i in range(n + 1)], 0.022, matiere("tige", (0.45, 0.38, 0.27), 0.4), 0.3)
    # Houx, et des gouttes sombres sur le bois.
    baie = matiere("baie", (0.42, 0.008, 0.008), 0.15, Coat_Weight=0.8)
    for x, y in ((-2.72, -1.28), (-2.56, -1.42), (-2.76, -1.47)):
        bpy.ops.mesh.primitive_uv_sphere_add(segments=32, ring_count=20, radius=0.085, location=(x, y, 0.10))
        poser(bpy.context.object, baie)
    feuille = matiere("feuille", (0.008, 0.045, 0.014), 0.3, 0.3, 6, (0.018, 0.085, 0.025), Coat_Weight=0.4)
    for angle in (150, 215, 285):
        c, s = math.cos(math.radians(angle)), math.sin(math.radians(angle))
        v, f = [], []
        for i in range(25):
            t = i / 24
            w = 0.17 * math.sin(math.pi * t) ** 0.7 * (0.72 + 0.28 * abs(math.cos(t * math.pi * 4)))
            for k in (-1, 0, 1):
                u = 0.12 + t * 0.72
                v.append((-2.68 + c * u - s * w * k, -1.39 + s * u + c * w * k, 0.06 + 0.05 * abs(k) + 0.05 * math.sin(t * 3)))
            if i < 24:
                q = i * 3
                f += [(q, q + 1, q + 4, q + 3), (q + 1, q + 2, q + 5, q + 4)]
        m = bpy.data.meshes.new("f")
        m.from_pydata(v, [], f)
        m.update()
        o = bpy.data.objects.new("f", m)
        scene.collection.objects.link(o)
        poser(o, feuille)
    sang = matiere("sang", (0.05, 0.001, 0.001), 0.08, Coat_Weight=1.0)
    for x, y, r1 in ((2.35, -1.75, 0.09), (2.52, -1.60, 0.045), (2.28, -1.55, 0.03), (3.3, -0.3, 0.05), (-2.35, 1.55, 0.05), (-2.5, 1.62, 0.08)):
        bpy.ops.mesh.primitive_uv_sphere_add(segments=32, ring_count=16, radius=1, location=(x, y, 0.0))
        bpy.context.object.scale = (r1, r1 * 0.85, 0.015)
        poser(bpy.context.object, sang)
    lampe("AREA", (4.5, 3.0, 5.0), 170, (0.40, 0.55, 1.0), 2.0, (0, 0, 0))
    c = camera((0, -0.02, 7.6), (0, 0, 0), 35)
    c.dof.use_dof = True
    c.dof.focus_distance = 7.58
    c.dof.aperture_fstop = 1.2


{"tombe": tombe, "liste": liste}[quoi]()
scene.render.filepath = sortie
bpy.ops.render.render(write_still=True)
