// Corps entiers des monstres, sous les têtes de visage.frag (collé avant ce fichier).
// Repère : 16 unités par bloc, y vers le haut, sol à 0, il regarde vers +z. Bras écartés de ECART, jambes de PATTE.
// QUI = 1 : VARIANTE 0 le géant décharné, VARIANTE 1 l'obèse du village.
#define CUIR 13.
#define TOILE 14.
#define LINGE 15.
#define POIL 16.
#define GRIFFE 17.
#define GLACE 18.
#define LINCEUL 19.
#define RAYURE 20.
#define VIDE vec2(1e3, 0.)
const float ECART = .62, PATTE = .07;

// BY bassin ; TETE pivot de la tête ; K taille de la tête, HO son centre ; EP épaule ; B1 B2 bras ; HX C1 C2 jambes ; MN main
#if QUI == 0
const float BY = 20., K = 3.75, B1 = 11., B2 = 11., HX = 1.9, C1 = 10., C2 = 9., MN = 1.05, DOIGT = 4.9;
const vec3 HO = vec3(0., 39.1, .5), EP = vec3(4.3, 32.4, -.2);
#elif QUI == 1 && VARIANTE == 0
const float BY = 30.8, K = 5.0, B1 = 15., B2 = 14.5, HX = 2.5, C1 = 15., C2 = 14., MN = 1.35, DOIGT = 5.4;
const vec3 HO = vec3(0., 57.2, 2.6), EP = vec3(4.7, 50., -.2);
#elif QUI == 1
const float BY = 16., K = 5.2, B1 = 9.5, B2 = 9., HX = 3.4, C1 = 7.5, C2 = 6.7, MN = 1.4, DOIGT = 3.4;
const vec3 HO = vec3(0., 38.3, 2.4), EP = vec3(7., 30.6, -.3);
#elif QUI == 2
const float BY = 20., K = 4.3, B1 = 11., B2 = 10.5, HX = 2.4, C1 = 9.5, C2 = 8.5, MN = 1.25, DOIGT = 4.6;
const vec3 HO = vec3(0., 40.2, 2.9), EP = vec3(5.3, 32.8, 0.);
#elif QUI == 3
const float BY = 8., K = 3.1, B1 = 3.4, B2 = 3.2, HX = 1.15, C1 = 3.6, C2 = 3.2, MN = .62, DOIGT = 4.6;
const vec3 HO = vec3(0., 18.1, .2), EP = vec3(2.4, 13.8, 0.);
#elif QUI == 4
const float BY = 12., K = 3.8, B1 = 6.2, B2 = 5.8, HX = 1.8, C1 = 5.2, C2 = 5.2, MN = .88, DOIGT = 4.6;
const vec3 HO = vec3(0., 28.1, .5), EP = vec3(3.8, 22.2, 0.);
#else
const float BY = 19., K = 3.35, B1 = 10.5, B2 = 10.5, HX = 1.6, C1 = 9.5, C2 = 8.5, MN = .9, DOIGT = 5.1;
const vec3 HO = vec3(0., 36.4, .4), EP = vec3(3.5, 30.4, -.2);
#endif

float seg(vec3 p, vec3 a, vec3 b, float ra, float rb) { return caps(p, a, b, ra, rb); }
float boite(vec3 p, vec3 b, float r) { vec3 q = abs(p) - b + r; return length(max(q, 0.)) + min(max(q.x, max(q.y, q.z)), 0.) - r; }
float cone4(vec3 p, float y0, vec2 r0, float y1, vec2 r1) { // tronc de cône elliptique, bas y0, haut y1
    float t = clamp((p.y - y0) / (y1 - y0), 0., 1.); vec2 r = mix(r0, r1, t);
    float d = (length(p.xz / r) - 1.) * min(r.x, r.y);
    return max(d, max(y0 - p.y, p.y - y1));
}
float plis(vec3 p, float f) { return fbm3(vec3(p.x * f, p.y * f * .28, p.z * f) + 3.) ; }

vec3 versBras(vec3 q) { vec3 l = q - EP; l.xy *= rot(-ECART); return l; }
vec3 versJambe(vec3 q) { vec3 l = q - vec3(HX, BY, 0.); l.xy *= rot(-PATTE); return l; }

vec2 mainGriffue(vec3 l, float cote) { // poignet à l'origine, doigts vers -y, paume vers -x
    l /= MN;
    float loin = length(l - vec3(0., -3.4, .2)) - 5.2;
    if (loin > 1.5) return vec2(loin, loin + .5) * MN;
    float d = ell(l - vec3(.05, -1.35, .05), vec3(.52, 1.45, 1.12));
    d = smin(d, seg(l, vec3(0., 1., 0.), vec3(0., -.5, 0.), .55, .5), .5);
    float g = 1e3;
    for (int i = 0; i < 5; i++) {
        float fi = float(i); bool pouce = i == 4;
        float h = h1(fi * 3.1 + cote * 7.);
        float L = DOIGT * (i == 0 ? 1. : i == 1 ? 1.13 : i == 2 ? 1.05 : i == 3 ? .86 : .62);
        vec3 a = pouce ? vec3(-.12, -.7, .85) : vec3(.12, -2.25 + .10 * abs(fi - 1.3), .92 - fi * .62);
        float e = pouce ? .9 : (1.2 - fi) * .13 + (h - .5) * .12;
        vec3 v1 = normalize(pouce ? vec3(-.45, -1., .8) : vec3(.34 + .2 * h, -1., e));
        vec3 v2 = normalize(pouce ? vec3(-.55, -1., .25) : vec3(-.22 - .25 * h, -1., e * .8));
        vec3 v3 = normalize(pouce ? vec3(-.7, -1., -.1) : vec3(-.75 - .3 * h, -.9, e * .4));
        vec3 b = a + v1 * L * .40, c = b + v2 * L * .33, f = c + v3 * L * .20;
        float o = seg(l, a, b, .32, .25);
        o = smin(o, seg(l, b, c, .25, .20), .08); o = smin(o, seg(l, c, f, .20, .15), .06);
        o = smin(o, length(l - b) - .33, .12); o = smin(o, length(l - c) - .27, .10); o = smin(o, length(l - a) - .36, .2);
        if (!pouce) o = smin(o, seg(l, vec3(.42, -.4, a.z * .55), a + vec3(.22, 0., 0.), .06, .10), .16); // tendon
        d = smin(d, o, .13);
        g = min(g, seg(l, f - v3 * .1, f + normalize(v3 + vec3(-.35, 0., 0.)) * (.95 + .4 * h), .15, .012));
    }
    return vec2(d, g) * MN;
}

float bras(vec3 l, float gros, float mou) { // bras nu : os, muscles secs, coude pointu
    float d = seg(l, vec3(0., .2, 0.), vec3(0., -B1, 0.), .62 * gros, .46 * gros);
    d = smin(d, ell(l - vec3(.15, -.3, 0.), vec3(1.05, 1.5, 1.05) * gros), .7);
    d = smin(d, ell(l - vec3(-.05, -B1 * .45, .28 * gros), vec3(.66, B1 * .27, .62) * vec3(gros, 1., gros)), .4);
    d = smin(d, ell(l - vec3(.05, -B1 * .42, -.35 * gros), vec3(.6, B1 * .3, .5) * vec3(gros, 1., gros)), .4);
    d = smin(d, ell(l - vec3(0., -B1, -.2 * gros), vec3(.66, .8, .74) * gros), .45);
    d = smin(d, length(l - vec3(0., -B1 + .1, -.72 * gros)) - .26 * gros, .3);
    vec3 a = l + vec3(0., B1, 0.);
    float f = seg(a, vec3(0.), vec3(0., -B2, 0.), .5 * gros, .36 * gros);
    f = smin(f, ell(a - vec3(.12, -B2 * .27, .1), vec3(.66 * gros, B2 * .27, .78 * gros)), .45);
    f = smin(f, seg(a, vec3(.12, -B2 * .3, -.42 * gros), vec3(.1, -B2, -.34 * gros), .2 * gros, .24 * gros), .28);
    f = smin(f, seg(a, vec3(-.05, -B2 * .3, .42 * gros), vec3(-.05, -B2, .38 * gros), .2 * gros, .24 * gros), .28);
    return smin(d, f, .35);
}
float jambe(vec3 l, float gros) {
    float d = seg(l, vec3(0., .4, 0.), vec3(0., -C1, 0.), .95 * gros, .62 * gros);
    d = smin(d, ell(l - vec3(.2, -C1 * .34, .4 * gros), vec3(1.05 * gros, C1 * .36, .95 * gros)), .6);
    d = smin(d, ell(l - vec3(-.1, -C1 * .38, -.5 * gros), vec3(.9 * gros, C1 * .34, .8 * gros)), .5);
    d = smin(d, ell(l - vec3(0., -C1, .32 * gros), vec3(.74, .92, .66) * gros), .45);
    vec3 a = l + vec3(0., C1, 0.);
    float t = seg(a, vec3(0.), vec3(0., -C2, 0.), .62 * gros, .42 * gros);
    t = smin(t, ell(a - vec3(0., -C2 * .3, -.45 * gros), vec3(.78 * gros, C2 * .27, .72 * gros)), .45);
    t = smin(t, seg(a, vec3(0., -.8, .42 * gros), vec3(0., -C2, .15 * gros), .28 * gros, .26 * gros), .25); // tibia saillant
    return smin(d, t, .4);
}
vec2 pied(vec3 l, float gros) { // cheville à l'origine, sol à -CH
    l.xy *= rot(PATTE); float CH = BY - C1 - C2;
    float d = seg(l, vec3(0., -.1, -.7) * gros, vec3(0., -CH + .5 * gros, 2.5 * gros), .62 * gros, .42 * gros);
    d = smin(d, ell(l - vec3(0., -CH + .55 * gros, -.75 * gros), vec3(.62, .62, .7) * gros), .3);
    d = smin(d, ell(l - vec3(.05, -CH + .42 * gros, 1.9 * gros), vec3(.98, .42, 1.0) * gros), .4);
    float g = 1e3;
    for (int i = 0; i < 5; i++) {
        float x = (-.78 + float(i) * .38) * gros, z = (2.6 - .12 * float(i * i) * .5) * gros;
        vec3 a = vec3(x, -CH + .42 * gros, z), b = vec3(x * 1.12, -CH + .52 * gros, z + .75 * gros), c = vec3(x * 1.15, -CH + .24 * gros, z + 1.3 * gros);
        d = smin(d, min(seg(l, a, b, .25 * gros, .22 * gros), seg(l, b, c, .21 * gros, .18 * gros)), .12);
        g = min(g, seg(l, c, c + vec3(0., -.1, .6) * gros, .14 * gros, .015));
    }
    return vec2(max(d, -l.y - CH), g);
}
float botte(vec3 l, float gros, float haut) {
    vec3 a = l + vec3(0., C1, 0.); float CH = BY - C1 - C2;
    float d = seg(a, vec3(0., -haut, 0.), vec3(0., -C2, 0.), 1.18 * gros, .95 * gros);
    vec3 f = a + vec3(0., C2, 0.); f.xy *= rot(PATTE);
    d = smin(d, seg(f, vec3(0., -.1, -.4) * gros, vec3(0., -CH + .85 * gros, 3.4 * gros), 1.0 * gros, .85 * gros), .7);
    d = smin(d, ell(f - vec3(0., -CH + .8 * gros, 3.2 * gros), vec3(1.15, .85, 1.35) * gros), .5);
    d += .10 * sin(a.y * 3.2 + 3. * bruit(a * .6)) * smoothstep(-C2 - .6, -C2 + 2.5, a.y) + .10 * fbm3(a * 1.3);
    float s = max(boite(f - vec3(0., -CH + .28, 1.5 * gros), vec3(1.2 * gros, .3, 2.9 * gros), .25), -l.y * 0. - 1.);
    d = min(d, s);
    return max(max(d, a.y + haut - .4), -f.y - CH);
}

float torseMaigre(vec3 p, float L, float P, float H) { // L largeur, P profondeur, H hauteur du bassin aux épaules
    vec3 q = vec3(abs(p.x), p.y - BY, p.z);
    float h = q.y / H;
    float d = ell(q - vec3(0., H * .70, 0.), vec3(L, H * .37, P));
    d = smin(d, seg(q, vec3(0., H * .05, -.35), vec3(0., H * .55, -.5), P * .50, P * .55), 1.4);
    d = smin(d, ell(q - vec3(0., -.1, -.1), vec3(L * .70, 1.9, P * .74)), 1.0);
    d = smin(d, seg(q, vec3(L * .26, 1.1, P * .56), vec3(L * .70, 1.9, -.1), .30, .42), .5);        // crêtes du bassin
    d = smax(d, -ell(q - vec3(0., H * .30, P * 1.0), vec3(L * .50, H * .17, P * .55)), .9);       // ventre creux
    d = smax(d, -ell(q - vec3(0., H * .46, P * 1.22), vec3(L * .30, H * .10, P * .4)), .6);
    // côtes : elles descendent vers l'avant
    float a = atan(q.x, q.z), ph = (q.y + .42 * L * cos(a) * .9 - .10 * q.x) * 6.283 / (H * .098);
    float m = smoothstep(H * .40, H * .50, q.y) * smoothstep(H * .97, H * .86, q.y) * smoothstep(.16, .42, a);
    float cote = pow(.5 + .5 * sin(ph + .5 * bruit(p * .5)), 1.4);
    d += m * (.13 - .30 * cote) * (P / 2.3);
    d += .16 * (1. - smoothstep(.0, .5, q.x)) * step(0., q.z) * smoothstep(H * .55, H * .65, q.y);         // sternum
    // clavicules, omoplates, trapèzes, vertèbres
    d = smin(d, seg(q, vec3(.35, H * .945, P * .62), vec3(EP.x * .96, H * 1.0, .1), .24, .32), .28);
    d = smin(d, ell(q - vec3(L * .52, H * .80, -P * .86), vec3(L * .30, H * .15, .5)), .4);
    d = smin(d, seg(q, vec3(.6, H * 1.12, -.2), vec3(EP.x * .9, H * .99, -.3), .55, .55), .9);
    float v = q.y / (H * .078); v = (fract(v) - .5) * H * .078 + 9. * max(0., max(.5 - q.y, q.y - H * 1.1));
    d = smin(d, length(vec3(q.x, v, q.z + P * mix(.62, 1.02, smoothstep(.1, .7, h)) - .05)) - .30, .22) ;
    d = smin(d, seg(q, vec3(0., H * .9, 0.), vec3(0., HO.y - BY - 1.1 * K, HO.z - .32 * K), 1.15 * P / 2.3, .36 * K), .8);
    return d;
}

float feuillet(float d, float e) { return abs(d) - e; }

vec2 corps(vec3 p) {
    vec3 q = vec3(abs(p.x), p.yz); float cote = p.x > 0. ? 1. : 0.;
    vec3 lb = versBras(q), lj = versJambe(q);
    vec3 la = lb + vec3(0., B1, 0.), lm = la + vec3(0., B2, 0.), lt = lj + vec3(0., C1, 0.), lp = lt + vec3(0., C2, 0.);
    vec2 r = VIDE;
    vec3 T = p - vec3(0., BY, 0.); vec3 Q = vec3(abs(T.x), T.yz);
#if QUI == 0
    float d = torseMaigre(p, 3.6, 2.3, 12.6);
    d = smin(d, bras(lb, 1., 0.), .7);
    d = smin(d, jambe(lj, 1.08), .7);
    vec2 pi = pied(lp, 1.); d = smin(d, pi.x, .4);
    vec2 m = mainGriffue(lm, cote); d = smin(d, m.x, .3);
    d += .07 * fbm3(p * 1.1) - .05 * smoothstep(.06, 0., abs(fbm3(p * .7 + 9.)));
    r = plus(r, d, PEAU); r = plus(r, min(m.y, pi.y), GRIFFE);
#elif QUI == 5
    float d = torseMaigre(p, 2.95, 2.0, 11.6);
    d = smin(d, bras(lb, .84, 0.), .6);
    d = smin(d, jambe(lj, .92), .6);
    vec2 pi = pied(lp, .88); d = smin(d, pi.x, .4);
    vec2 m = mainGriffue(lm, cote); d = smin(d, m.x, .3);
    d += .07 * fbm3(p * 1.0);
    r = plus(r, d, PEAU); r = plus(r, min(m.y, pi.y), GRIFFE);
    // chemise de nuit trempée : collée au buste, elle pend en lambeaux raidis par le gel
    float a = atan(T.x, T.z);
    float col = d - .16 - .10 * smoothstep(.1, .5, plis(p, 1.1));
    float haut = T.y - 9.3 - .9 * sin(a * 2. + 1.) - .5 * Q.x * .3;
    float jupe = cone4(T, -9.5, vec2(4.5, 3.9), 2.2, vec2(2.35, 1.75)) + (.42 * sin(a * 11. + 1.5 * sin(T.y * .4)) + .25 * sin(a * 23. + 2.)) * smoothstep(3., -7., T.y) + .3 * plis(p, .9);
    float bas_ = -3.5 - 4.8 * (.5 + .5 * bruit(vec3(a * 3.2, 1., 4.))) - 1.6 * bruit(vec3(a * 9., 3., 1.));
    jupe = max(feuillet(jupe, .11), bas_ - T.y);
    float trous = fbm3(p * .55 + 20.);
    col = max(max(col, haut), -T.y + .5); col = smin(col, jupe, .3);
    col = smax(col, (trous - .30) * 2., .1);
    col = smin(col, max(seg(Q, vec3(2.0, 8.6, 2.0), vec3(1.9, 12., .3), .5, .4), -(d - .02)), .15);
    r = plus(r, col * .7, LINCEUL);
#elif QUI == 1
    float mince = VARIANTE == 0 ? 1. : 0.;
  #if VARIANTE == 0
    // manteau trop grand qui pend sur la carcasse
    float d = cone4(T, -7.2, vec2(5.4, 4.4), 1.5, vec2(3.3, 2.6));
    d = smin(d, ell(T - vec3(0., 12.4, 0.), vec3(4.7, 8.2, 3.3)), 1.2);
    d = smin(d, seg(Q, vec3(1.0, 20.6, -.3), vec3(4.9, 18.9, -.2), 1.7, 1.7), 1.2);
    d = smin(d, seg(T, vec3(0., 0., 0.), vec3(0., 9., -.3), 2.7, 2.9), 1.2);
    d = smin(d, seg(T, vec3(0., 19., 0.), vec3(0., 23.4, 1.3), 2.3, 1.9), .8);
    d = smin(d, seg(lb, vec3(0., .2, 0.), vec3(0., -B1, 0.), 1.75, 1.25), 1.1);
    float gm = seg(la, vec3(0., 0., 0.), vec3(0., -10.2, 0.), 1.28, 1.5); d = smin(d, gm, .5);
    d = smin(d, seg(lj, vec3(0., 0., 0.), vec3(0., -C1, 0.), 1.9, 1.35), .7);
    d = smin(d, seg(lt, vec3(0.), vec3(0., -6., 0.), 1.35, 1.35), .4);
    float serre = .55, by = .5; vec2 rc = vec2(3.6, 2.9); float yb = -7.0; vec2 rb = vec2(5.4, 4.4); float yf = -6.1; float zb = 3.2;
  #else
    float d = cone4(T, -4.4, vec2(7.3, 6.1), 1.0, vec2(6.9, 5.9));
    d = smin(d, ell(T - vec3(0., 4.6, 1.2), vec3(7.7, 6.6, 7.3)), 1.4);
    d = smin(d, ell(T - vec3(0., 11., 0.), vec3(7.0, 6.2, 5.0)), 1.6);
    d = smin(d, seg(Q, vec3(1.5, 15.6, -.2), vec3(6.8, 14.2, -.3), 2.6, 2.6), 1.6);
    d = smin(d, seg(lb, vec3(0., .2, 0.), vec3(0., -B1, 0.), 2.6, 2.1), 1.4);
    float gm = seg(la, vec3(0.), vec3(0., -6.8, 0.), 2.15, 2.0); d = smin(d, gm, .7);
    d = smin(d, seg(lj, vec3(0.), vec3(0., -C1, 0.), 2.9, 2.35), .8);
    d = smin(d, seg(lt, vec3(0.), vec3(0., -2., 0.), 2.3, 2.1), .5);
    float serre = .5, by = 1.0; vec2 rc = vec2(7.5, 7.2); float yb = -4.3; vec2 rb = vec2(7.3, 6.1); float yf = -1.5; float zb = 7.9;
  #endif
    // plis du feutre : tirés vers la ceinture, cassés aux coudes et aux genoux
    float f = plis(p, .42) * .95 + .32 * plis(p, 1.1);
    f += .22 * sin(la.y * 2.6 + 2. * bruit(la * .5)) * exp(-la.y * la.y * .12) + .2 * sin(lt.y * 2.4 + 2. * bruit(lt * .5)) * exp(-lt.y * lt.y * .10);
    d += f * .62 + .5 * serre * exp(-pow((T.y - by) / .8, 2.)) * step(Q.x, 8.);
    // déchirures du bas
    r = plus(r, d * .75, FEUTRE);
    float ce = max(feuillet(d + .10 - .5 * serre * exp(-pow((T.y - by) / .8, 2.)), .42), abs(T.y - by) - .85);
    if (lb.x < -1. || Q.x < 5.) r = plus(r, ce, CUIR);
    // fourrure souillée : bas du manteau, poignets, boutonnière, col
    float n = .32 * fbm3(p * 1.7) + .10 * bruit(p * vec3(6., 4., 6.));
    float a = atan(T.x, T.z);
    vec2 u = T.xz / rb; float e = (length(u) - 1.) * min(rb.x, rb.y);
    float fo = length(vec2(e, T.y - yb)) - .85;
    fo = min(fo, length(vec2(length(la.xz) - (VARIANTE == 0 ? 1.15 : 1.75), la.y - (VARIANTE == 0 ? -10.4 : -7.0))) - .75);
    float pan = max(feuillet(d, .38), abs(T.x + .25 * sin(T.y * .5)) - .62); if (T.z > 0. && T.y > yb && T.y < HO.y - BY - 1.1 * K) fo = min(fo, pan);
    fo = min(fo, length(vec2(length((T.xz - vec2(0., HO.z * .55)) * vec2(.95, 1.)) - .56 * K, T.y - (HO.y - BY - 1.15 * K) + .25 * T.z)) - .85);
    fo = min(fo, length(vec2(length(lt.xz) - (VARIANTE == 0 ? 1.1 : 1.95), lt.y - yf)) - .68);
    r = plus(r, (fo + n) * .7, FOURRURE);
    r = plus(r, botte(lj, VARIANTE == 0 ? 1.12 : 1.55, -yf) * .8, CUIR);
    // avant-bras et mains nus
    float pe = seg(la, vec3(0., -B2 + 5.2, 0.), vec3(0., -B2, 0.), .72 * MN, .60 * MN);
    vec2 m = mainGriffue(lm, cote); pe = smin(pe, m.x, .35) + .05 * fbm3(p * 1.5);
    r = plus(r, pe, PEAU); r = plus(r, m.y, GRIFFE);
    // la hotte
  #if VARIANTE == 0
    vec3 s = T - vec3(.4, 11., -10.4); vec3 rs = vec3(8.8, 10.4, 7.4); float ys = 11.6;
  #else
    vec3 s = T - vec3(.6, 6.6, -8.9); vec3 rs = vec3(7.2, 7.4, 5.7); float ys = 8.0;
  #endif
    float sac = ell(s, rs); sac = smin(sac, cone4(s, ys - 5.5, rs.xz * .84, ys, rs.xz * .90), 1.2);
    sac -= .9 * smoothstep(.0, .6, fbm3(s * .16 + 5.)) ; sac += .35 * plis(s, .5) + .3 * sin(atan(s.x, s.z) * 14. + 2. * bruit(s * .2)) * smoothstep(ys - 5., ys - 1.5, s.y);
    sac = smax(sac, -cone4(s, ys - 1.6, rs.xz * .74, ys + 3., rs.xz * .82), .3);
    r = plus(r, sac * .75, TOILE);
    float bo = length(vec2((length(s.xz / rs.xz / .87) - 1.) * rs.z * .87, s.y - ys)) - .8 + n; r = plus(r, bo * .6, FOURRURE);
#elif QUI == 2
    // colosse velu : dos voûté, poitrail, pattes de bouc
    float d = ell(T - vec3(0., 9.2, -.2), vec3(4.9, 5.6, 3.5));
    d = smin(d, ell(T - vec3(0., .4, 0.), vec3(3.3, 2.5, 2.5)), 1.4);
    d = smin(d, seg(T, vec3(0., 1., -.2), vec3(0., 7., -.3), 2.3, 2.7), 1.2);
    d = smin(d, seg(T, vec3(0., 11.5, -.6), vec3(0., 16.2, 1.2), 3.0, 2.1), 1.4);
    d = smin(d, seg(Q, vec3(1.0, 13.6, -.8), vec3(5.0, 12.9, -.2), 1.9, 1.8), 1.0);
    d = smin(d, ell(Q - vec3(1.95, 10.2, 2.55), vec3(2.0, 1.7, 1.1)), .45);                // pectoraux
    for (int i = 0; i < 3; i++) d = smin(d, ell(Q - vec3(.85, 6.9 - float(i) * 1.75, 2.35 - .12 * float(i)), vec3(.85, .8, .5)), .25);
    d = smin(d, bras(lb, 1.62, 0.), .9);
    // cuisse puissante, jarret, canon fin
    float j = seg(lj, vec3(0., .4, 0.), vec3(0., -C1, 0.), 2.05, 1.05);
    j = smin(j, ell(lj - vec3(.2, -2.6, .2), vec3(2.0, 3.9, 2.35)), .7);
    j = smin(j, ell(lt - vec3(0., .1, .2), vec3(1.15, 1.2, 1.1)), .5);
    j = smin(j, seg(lt, vec3(0.), vec3(0., -C2, 0.), 1.05, .72), .5);
    j = smin(j, ell(lt - vec3(0., -2.2, -.7), vec3(.95, 2.3, .9)), .5);
    d = smin(d, j, .9);
    vec2 m = mainGriffue(lm, cote); 
    // la peau nue du torse, des mains ; ailleurs, le pelage en mèches
    float nu = smoothstep(.0, 1., 1. - length((T.xy - vec2(0., 7.4)) / vec2(3.7, 5.2))) * smoothstep(.5, 1.6, T.z);
    nu = max(nu, smoothstep(-B2 + 3.0, -B2 + 1.2, la.y) * step(lb.y, -B1 * .5));
    float an = atan(p.x - (T.y < 1. ? sign(p.x) * HX : 0.), p.z);
    vec3 fp = p.y < BY && lb.y > -99. && lj.y < -.5 && lb.x < 0. ? lj : (lb.x > -1.6 && lb.y < .5 ? lb : T);
    float fan = atan(fp.x, fp.z);
    float meche = bruit(vec3(fan * 5.5, fp.y * .55 + 1.2 * bruit(vec3(fan * 3., fp.y * .3, 2.)), 1.)) * .5 + bruit(vec3(fan * 13., fp.y * .9, 5.)) * .28 + .10 * sin(fan * 46. + 5. * bruit(fp * .5));
    d = smin(d, m.x, .35);
    float relief = -.42 * (meche + .35);
    d += mix(relief, .07 * fbm3(p * 1.6) - .05 * smoothstep(.06, 0., abs(fbm3(p * .8 + 9.))), nu);
    r = plus(r, d * .8, nu > .5 ? PEAU : POIL); r = plus(r, m.y, GRIFFE);
    // sabots fendus
    vec3 s = lp; s.xy *= rot(PATTE); float CH = BY - C1 - C2;
    float sa = 1e3; for (float k = -1.; k <= 1.; k += 2.) {
        vec3 v = s - vec3(k * .62, -CH, .25); float t = clamp(v.y / 2.3, 0., 1.);
        sa = min(sa, max(ell(v - vec3(0., .5, .5 - t * .9), vec3(.72, 2.2, 1.65)), -v.y));
    }
    r = plus(r, sa + .04 * sin(s.y * 9.), GRIFFE);
    r = plus(r, max(feuillet(d + .1, .4), abs(T.y - 1.2) - .55), CUIR);
#elif QUI == 3
    // tunique trop courte, collants rayés, chaussons recourbés
    float d = ell(T - vec3(0., 2.9, 0.), vec3(2.35, 3.6, 2.0));
    d = smin(d, cone4(T, -2.1, vec2(3.3, 2.9), 1., vec2(2.2, 1.9)), .6);
    d = smin(d, seg(Q, vec3(.4, 5.8, 0.), vec3(2.3, 5.6, 0.), .85, .85), .6);
    d = smin(d, seg(lb, vec3(0., .1, 0.), vec3(0., -B1, 0.), .98, .72), .5);
    d = smin(d, seg(la, vec3(0.), vec3(0., -2.2, 0.), .74, .92), .25);
    float an = atan(T.x, T.z);
    d += .30 * plis(p, .95) + .10 * plis(p, 2.4) + .28 * exp(-pow((T.y - .1) / .5, 2.)) * step(Q.x, 3.2);
    d += .10 * sin(la.y * 5. + 2. * bruit(la)) * exp(-la.y * la.y * .5);
    d = max(d, -(T.y + 1.75 + .45 * sin(an * 7.) + .3 * bruit(vec3(an * 5., 1., 1.))) + (lb.x > -.9 ? -9. : 0.));
    r = plus(r, d * .8, FEUTRE);
    float ce = max(feuillet(d - .02, .24), abs(T.y - .1) - .42); if (Q.x < 3.2 && lb.x < -.9) r = plus(r, ce, CUIR);
    float n = .14 * fbm3(p * 3.) + .05 * bruit(p * 12.);
    float fo = length(vec2(length(la.xz) - .80, la.y + 2.4)) - .36;
    r = plus(r, (fo + n) * .7, FEUTRE + 5.);
    float col = length(vec2(length(T.xz) - 1.25 - .5 * smoothstep(6.6, 5.4, T.y), 0.)); 
    float cr = cone4(T, 5.0 + .85 * abs(sin(an * 3.5)), vec2(2.75, 2.4), 6.7, vec2(1.15, 1.1)); r = plus(r, max(cr, -cone4(T, 4., vec2(2.4, 2.05), 6.6, vec2(.95, .9))) * .7, RAYURE + 1.);
    float j = seg(lj, vec3(0., .2, 0.), vec3(0., -C1, 0.), 1.02, .62); j = smin(j, length(lt - vec3(0., .1, .15)) - .68, .25);
    j = smin(j, seg(lt, vec3(0.), vec3(0., -C2, 0.), .60, .46), .2);
    j = smin(j, ell(T - vec3(0., -.4, 0.), vec3(2.0, 1.5, 1.7)), .4) + .05 * plis(p, 2.5);
    r = plus(r, j, RAYURE);
    vec3 s = lp; s.xy *= rot(PATTE); float CH = BY - C1 - C2;
    float ch = seg(s, vec3(0., .1, -.3), vec3(0., -CH + .6, 1.6), .78, .72); ch = smin(ch, seg(s, vec3(0., -CH + .62, 1.6), vec3(0., -CH + .75, 3.0), .66, .40), .4);
    ch = smin(ch, seg(s, vec3(0., -CH + .75, 3.0), vec3(0., -CH + 1.9, 3.7), .38, .22), .25); ch = smin(ch, seg(s, vec3(0., -CH + 1.9, 3.7), vec3(0., -CH + 2.3, 3.0), .2, .12), .12);
    ch = max(max(ch, -s.y - CH), s.y - .75) + .05 * fbm3(s * 2.); r = plus(r, ch, FEUTRE);
    r = plus(r, length(s - vec3(0., -CH + 2.25, 2.85)) - .33, METAL);
    float pe = seg(la, vec3(0., -2., 0.), vec3(0., -B2, 0.), .40, .34);
    vec2 m = mainGriffue(lm, cote); r = plus(r, smin(pe, m.x, .2), PEAU); r = plus(r, m.y, GRIFFE);
    r = plus(r, seg(T, vec3(0., 5.6, 0.), vec3(0., 8., .1), .85, .95), PEAU);
#elif QUI == 4
    // vieille voûtée : robe lourde, tablier taché, châle
    float an = atan(T.x, T.z);
    float d = cone4(T, -11.4, vec2(6.9, 6.2), 1.5, vec2(3.5, 2.9));
    d += (.38 * sin(an * 9. + 1.2 * sin(T.y * .3)) + .22 * sin(an * 19. + 1.)) * smoothstep(1., -9., T.y);
    d = smin(d, ell(T - vec3(0., 6.2, -.2), vec3(3.9, 5.2, 3.1)), 1.0);
    d = smin(d, ell(Q - vec3(1.7, 5.4, 2.2), vec3(1.8, 1.9, 1.5)), .8);
    d = smin(d, seg(Q, vec3(.8, 10.3, -.5), vec3(3.7, 10.1, -.1), 1.35, 1.35), 1.);
    d = smin(d, seg(lb, vec3(0., .1, 0.), vec3(0., -B1, 0.), 1.55, 1.15), .8);
    float av = seg(la, vec3(0.), vec3(0., -4.3, 0.), 1.15, 1.1); d = smin(d, av, .4);
    d += .42 * plis(p, .6) + .16 * plis(p, 1.6) + .35 * exp(-pow((T.y - 1.4) / .7, 2.)) * step(Q.x, 4.6);
    d += .13 * sin(la.y * 3.6 + 2. * bruit(la * .8)) * exp(-la.y * la.y * .25);
    r = plus(r, d * .75, FEUTRE);
    float n = .22 * fbm3(p * 2.2) + .07 * bruit(p * vec3(8., 6., 8.));
    vec2 u = T.xz / vec2(6.8, 6.1); float fo = length(vec2((length(u) - 1.) * 6.1, T.y + 11.2)) - .62;
    fo = min(fo, length(vec2(length(la.xz) - 1.02, la.y + 4.5)) - .5); r = plus(r, (fo + n) * .7, FOURRURE);
    float tb = max(feuillet(d - .12, .14), max(abs(T.x + .3 * sin(T.y * .6)) - 2.6 - .20 * (1. - T.y), -T.y - 8.6 - .8 * bruit(vec3(T.x * .8, 1., 1.)))); tb = max(tb, T.y - 1.9); if (T.z > 0.) r = plus(r, tb, LINGE);
    float li = max(feuillet(d - .1, .2), abs(T.y - 1.5) - .5); if (lb.x < -1.2) r = plus(r, li, LINGE);
    // châle à franges, noué devant
    float w = T.y - 7.2 + .8 * Q.x * .9 - 1.4 * step(0., -T.z) * 0.; float ch = max(feuillet(d - .22, .20 + .1 * plis(p, 1.4)), max(-(T.y - 5.0 - .55 * Q.x - .35 * sin(an * 26.) * .7), T.y - 11.3)); if (lb.y > -3.2) r = plus(r, ch * .8, LINGE);
    r = plus(r, seg(T, vec3(0., 10., 0.), vec3(0., HO.y - BY - 1.1 * K, .1), 1.4, 1.35), PEAU);
    float pe = seg(la, vec3(0., -4., 0.), vec3(0., -B2, 0.), .60, .48);
    vec2 m = mainGriffue(lm, cote); r = plus(r, smin(pe, m.x, .25) + .04 * fbm3(p * 2.), PEAU); r = plus(r, m.y, GRIFFE);
    r = plus(r, botte(lj, .82, 2.) * .8, CUIR);
#endif
    return r;
}

vec2 total(vec3 p) {
    vec3 t = (p - HO) / K;
    float loin = length(t - vec3(0., .1, 0.)) - 2.3;
    vec2 c = corps(p);
    if (loin > .5) return c.x < loin * K ? c : vec2(min(c.x, loin * K), c.y);
    vec2 h = scene(t); h.x *= K;
    if (h.y == PEAU && c.y == PEAU) return vec2(smin(h.x, c.x, .5), PEAU);
    return h.x < c.x ? h : c;
}

float finDetail(vec3 p, float m) {
    vec2 r = total(p); float d = r.x;
    if (length((p - HO) / K) < 1.5) { vec3 g = (p - HO) / K;
        if (m == PEAU) return d + K * (.0022 * bruit(g * 60.) + .0058 * fbm3(g * 17.)); }
    if (m == PEAU) d += .009 * bruit(p * 15.) + .035 * fbm3(p * vec3(4., 6., 4.)) + .012 * fbm3(p * 9.);
    else if (m == FEUTRE || m == RAYURE || m == RAYURE + 1.) d += .014 * bruit(p * 14.) + .04 * fbm3(p * 3.);
    else if (m == TOILE) d += .04 * sin(p.y * 9.) * sin((p.x + p.z) * 9.) + .06 * fbm3(p * 2.);
    else if (m == LINGE || m == LINCEUL) d += .02 * sin(p.y * 16.) * sin((p.x + p.z) * 16.) + .07 * plis(p, 3.);
    else if (m == CUIR) d += .05 * abs(fbm3(p * 5.)) + .02 * bruit(p * 13.);
    else if (m == POIL || m == FOURRURE || m == FEUTRE + 5.) d += .07 * bruit(p * vec3(9., 2.4, 9.)) + .04 * bruit(p * vec3(19., 5., 19.));
    else if (m == CHEVEU) d += .02 * bruit(p * vec3(14., 2., 14.));
    else if (m == GRIFFE || m == CORNE) d += .02 * fbm3(p * vec3(8., 3., 8.));
    return d;
}
vec3 normaleC(vec3 p, float m, float pas) {
    vec2 e = vec2(1, -1) * pas;
    return normalize(e.xyy * finDetail(p + e.xyy, m) + e.yyx * finDetail(p + e.yyx, m) + e.yxy * finDetail(p + e.yxy, m) + e.xxx * finDetail(p + e.xxx, m));
}
vec3 normaleL(vec3 p, float pas) {
    vec2 e = vec2(1, -1) * pas;
    return normalize(e.xyy * total(p + e.xyy).x + e.yyx * total(p + e.yyx).x + e.yxy * total(p + e.yxy).x + e.xxx * total(p + e.xxx).x);
}

void matiereC(vec3 p, float m, vec3 n, out vec3 col, out float brille, out vec3 emet) {
    vec3 g = (p - HO) / K; float ru, ch;
    matiere(g, m, n, col, brille, ru, ch, emet);
    float a = fbm(p * .55 + 2.), b = fbm(p * 2.2 + 5.), c = fbm(p * .22 + 11.);
    float sang = smoothstep(.16, .30, fbm(p * vec3(.45, .22, .45) + 30.));
    vec3 S = vec3(.075, .005, .005) * (.8 + .7 * b);
    if (m == PEAU && length(g) > 1.4) {
        float v = smoothstep(.07, .0, abs(fbm3(p * .9 + 4.)));
        col = mix(col, col * vec3(.45, .40, .62), .55 * v); col = mix(col, col * .45, .7 * smoothstep(.05, .5, a));
        if (QUI == 0) { col = mix(col, vec3(.15, .125, .13) * (1. + b), .8 * smoothstep(BY + 15., BY + 9., p.y + 3. * a)); }
        vec3 lm = versBras(vec3(abs(p.x), p.yz)); float bout = smoothstep(-B1 - B2 + 1., -B1 - B2 - 5., lm.y);
        col = mix(col, QUI == 5 ? vec3(.05, .06, .10) : vec3(.06, .025, .025), .85 * bout * step(-3.5, lm.x));       // doigts noircis
        if (QUI != 5) { col = mix(col, S, .85 * max(sang * .8, smoothstep(.2, .7, bout + .5 * b))); }
        else col = mix(col, vec3(.55, .66, .70), .55 * smoothstep(.05, .35, fbm(p * 1.3 + 7.)));                        // givre
    }
    if (m == FEUTRE) { if (QUI == 4) col = vec3(.62, .035, .03) * (1. + .6 * b); col *= QUI == 3 ? .8 : .52; col *= .85 + .5 * plis(p, .8); col = mix(col, S * .8, .8 * sang); col = mix(col, vec3(.05, .035, .025), .75 * smoothstep(9., 0., p.y + 3. * a) ); }
    if (m == FOURRURE) { col = mix(col, vec3(.10, .07, .05), .6 * smoothstep(8., 0., p.y + 3. * a)); col *= .72 + .7 * bruit(p * vec3(5., 1.6, 5.)) * .6; }
    if (m == CUIR) { col = vec3(.055, .038, .030) * (1. + .9 * b); col = mix(col, vec3(.16, .115, .08), .5 * smoothstep(.12, .0, abs(fbm3(p * 1.7)))); brille = .7; }
    if (m == TOILE) { col = vec3(.21, .135, .080) * (1. + .7 * b); col = mix(col, vec3(.05, .03, .02), .7 * smoothstep(-.05, .4, a)); col = mix(col, S, .9 * smoothstep(.10, .26, fbm(p * .30 + 50.))); brille = .08; }
    if (m == LINGE) { col = vec3(.46, .42, .34) * (1. + .35 * b); col = mix(col, vec3(.20, .14, .08), .6 * smoothstep(.0, .5, a)); col = mix(col, S, .93 * smoothstep(.02, .18, fbm(p * vec3(.5, .28, .5) + 60.))); brille = .08; }
    if (m == LINCEUL) { col = vec3(.36, .40, .40) * (1. + .5 * plis(p, 1.4)); col = mix(col, vec3(.11, .13, .10), .75 * smoothstep(-.05, .4, a)); col = mix(col, vec3(.07, .08, .07), .6 * smoothstep(16., 8., p.y)); col = mix(col, vec3(.70, .80, .85), .6 * smoothstep(.1, .35, fbm(p * 1.5 + 9.))); brille = .8; }
    if (m == POIL) { float br = .5 + .5 * bruit(p * vec3(9., 1.8, 9.)); col = mix(vec3(.022, .016, .013), vec3(.125, .088, .066), br * (.6 + .8 * smoothstep(-.3, .4, a))); col = mix(col, S * .7, .6 * sang); brille = .35; }
    if (m == GRIFFE) { col = mix(vec3(.035, .026, .022), vec3(.17, .135, .10), smoothstep(-.4, .4, b)); if (QUI == 5) col = mix(col, vec3(.10, .13, .17), .6); brille = 1.3; }
    if (m == RAYURE) { vec3 l = versJambe(vec3(abs(p.x), p.yz)); float s = smoothstep(-.15, .15, sin(l.y * 4.4 + .3 * b)); col = mix(vec3(.42, .38, .31), vec3(.36, .025, .022), s) * (1. + .5 * b); col = mix(col, vec3(.06, .04, .03), .7 * smoothstep(-.05, .4, a)); brille = .06; }
    if (m == RAYURE + 1.) { col = vec3(.36, .022, .02) * (1. + .6 * b); col = mix(col, vec3(.05, .02, .015), .6 * smoothstep(0., .4, a)); brille = .06; }
    if (m == METAL && QUI == 3) { col = vec3(.40, .27, .09) * (1. + .6 * b); brille = 2.; }
}

const float EXPO = QUI == 0 ? .66 : QUI == 2 ? 1.05 : QUI == 3 || QUI == 5 ? .8 : .88;
uniform int mode;            // 0 : distances d'un bloc de grille ; 1 : distance et matière de points ; 2 : couleur de points
uniform vec3 origine; uniform float maille; uniform int cote;
uniform highp sampler2D points; uniform highp sampler2D normales;

void main() {
    ivec2 f = ivec2(gl_FragCoord.xy);
    if (mode == 0) {
        int i = f.y * int(taille.x) + f.x; vec3 k = vec3(i % cote, (i / cote) % cote, i / cote / cote);
        vec2 r = total(origine + k * maille); sortie = vec4(r, 0., 0.); return;
    }
    vec4 q = texelFetch(points, f, 0); vec3 p = q.xyz;
    if (q.w < .5) { sortie = vec4(0.); return; }
    if (mode == 1) { sortie = vec4(total(p), 0., 0.); return; }
    vec3 nb = texelFetch(normales, f, 0).xyz;
    for (int i = 0; i < 3; i++) { vec2 r = total(p); if (abs(r.x) < .004) break; p -= normaleL(p, .02) * clamp(r.x, -.12, .12); }
    float m = total(p).y;
    vec3 n = normaleC(p, m, .022), nl = normaleL(p, .16);
    if (any(isnan(n))) n = nb; if (any(isnan(nl))) nl = nb;
    vec3 col, em; float br; matiereC(p, m, n, col, br, em);
    float o = 0., s = 1.; for (int i = 0; i < 6; i++) { float h = .08 + .30 * float(i); o += (h - total(p + nb * h).x) / h * s * .24; s *= .80; }
    float ao = clamp(1. - .85 * o, 0., 1.);
    // relief : ce que la lumière d'en haut et de face ferait des creux trop fins pour le maillage
    vec3 A = normalize(vec3(-.35, .75, .55)), B = normalize(vec3(.5, .25, .85));
    float re = 1. + 1.25 * (dot(n, A) - dot(nl, A)) + .6 * (dot(n, B) - dot(nl, B));
    float hb = pow(max(dot(n, normalize(vec3(-.2, .45, .9))), 0.), 40.) + .6 * pow(max(dot(n, normalize(vec3(.4, .7, -.6))), 0.), 40.);
    vec3 c = col * clamp(re, .18, 2.2) * mix(.16, 1.08, ao) + hb * .035 * min(br, 2.5) * ao;
    vec3 g = gauchir((p - HO) / K);
    if (length(g) < 1.4 && cavite(g) < 0. && m != DENT) c *= mix(.25, 1., smoothstep(-.1, .62, g.z));
    c = c * EXPO + min(em, vec3(1.5));
    c = c * (2.51 * c + .03) / (c * (2.43 * c + .59) + .14);
    sortie = vec4(pow(clamp(c, 0., 1.), vec3(1. / 2.2)), m);
}
