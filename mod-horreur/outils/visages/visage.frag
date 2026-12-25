#version 300 es
precision highp float;
// Visages des jumpscares : chaque tête est une surface implicite, éclairée comme par une lampe tenue sous le menton.
// QUI : 0 Guetteur, 1 père Noël, 2 Krampus, 3 lutin, 4 mère Noël, 5 Noyée.
uniform vec2 taille;
uniform vec2 coin;
uniform float ouvre;   // 0 bouche presque fermée, 1 hurlement
uniform vec3 pose;     // lacet, tangage, roulis
uniform float pres;    // distance de la caméra
uniform vec2 regard;
uniform float graine;
out vec4 sortie;

#if QUI == 1 || QUI == 3
#define HAUTEUR .12
#elif QUI == 2
#define HAUTEUR .22
#else
#define HAUTEUR -.02
#endif
#define PEAU 1.
#define DENT 2.
#define GENCIVE 3.
#define LANGUE 4.
#define OEIL 5.
#define CHEVEU 6.
#define FEUTRE 7.
#define FOURRURE 8.
#define CORNE 9.
#define METAL 10.
#define FOND 11.

float h1(float n) { return fract(sin(n * 127.1) * 43758.5453); }
float h3(vec3 p) { p = fract(p * vec3(.1031, .1030, .0973)); p += dot(p, p.yxz + 33.33); return fract((p.x + p.y) * p.z); }
float bruit(vec3 p) {
    vec3 i = floor(p), f = fract(p); f = f * f * (3. - 2. * f);
    return mix(mix(mix(h3(i), h3(i + vec3(1, 0, 0)), f.x), mix(h3(i + vec3(0, 1, 0)), h3(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(h3(i + vec3(0, 0, 1)), h3(i + vec3(1, 0, 1)), f.x), mix(h3(i + vec3(0, 1, 1)), h3(i + vec3(1, 1, 1)), f.x), f.y), f.z) * 2. - 1.;
}
float fbm(vec3 p) { float s = 0., a = .5; for (int i = 0; i < 5; i++) { s += a * bruit(p); p = p.yzx * 2.03 + 7.1; a *= .5; } return s; }
float fbm3(vec3 p) { float s = 0., a = .5; for (int i = 0; i < 3; i++) { s += a * bruit(p); p = p.yzx * 2.03 + 7.1; a *= .5; } return s; }
float smin(float a, float b, float k) { float h = max(k - abs(a - b), 0.) / k; return min(a, b) - h * h * k * .25; }
float smax(float a, float b, float k) { return -smin(-a, -b, k); }
mat2 rot(float a) { float c = cos(a), s = sin(a); return mat2(c, -s, s, c); }
float ell(vec3 p, vec3 r) { float a = length(p / r), b = length(p / (r * r)); return a * (a - 1.) / max(b, 1e-4); }
float caps(vec3 p, vec3 a, vec3 b, float ra, float rb) { vec3 pa = p - a, ba = b - a; float h = clamp(dot(pa, ba) / dot(ba, ba), 0., 1.); return length(pa - ba * h) - mix(ra, rb, h); }

// ------------------------------------------------ mesures propres à chacun
#if QUI == 0
const vec3 OEIL_C = vec3(.31, .15, .62); const float OEIL_R = .16; const float FENTE = 1.25; const float LARGE = .34; const float HAUT = .60; const float MAIGRE = 1.;
#elif QUI == 1
const vec3 OEIL_C = vec3(.30, .16, .635); const float OEIL_R = .165; const float FENTE = .92; const float LARGE = .42; const float HAUT = .46; const float MAIGRE = -.35;
#elif QUI == 2
const vec3 OEIL_C = vec3(.40, .22, .50); const float OEIL_R = .17; const float FENTE = .8; const float LARGE = .44; const float HAUT = .52; const float MAIGRE = .7;
#elif QUI == 3
const vec3 OEIL_C = vec3(.32, .13, .62); const float OEIL_R = .20; const float FENTE = 1.2; const float LARGE = .52; const float HAUT = .36; const float MAIGRE = .35;
#elif QUI == 4
const vec3 OEIL_C = vec3(.30, .15, .61); const float OEIL_R = .19; const float FENTE = 1.15; const float LARGE = .34; const float HAUT = .54; const float MAIGRE = .85;
#else
const vec3 OEIL_C = vec3(.31, .13, .62); const float OEIL_R = .2; const float FENTE = 1.1; const float LARGE = .36; const float HAUT = .56; const float MAIGRE = .3;
#endif

vec3 gauchir(vec3 p) { // personne n'est symétrique, eux encore moins
    p.x += .035 * sin(p.y * 2.1 + .6) + .02 * sin(p.y * 5. + 1.);
    p.y += .035 * p.x + .02 * sin(p.x * 4.);
    return p;
}
float bas() { return -.42 - ouvre * HAUT * .62; }           // milieu de la bouche
float demi() { return .06 + ouvre * HAUT * .66; }           // demi-hauteur
float large(){ return LARGE * (1. - .12 * ouvre); }

float cavite(vec3 p) {
    vec3 c = p - vec3(0., bas(), .62);
#if QUI == 3
    c.y -= .75 * c.x * c.x * (1.6 - ouvre * .5);            // un sourire fendu jusqu'aux oreilles
#elif QUI == 4 || QUI == 5
    c.y += .25 * c.x * c.x;
#endif
    float w = large() * (1. - .28 * smoothstep(0., -1., c.y / demi()) );
    return ell(c, vec3(w, demi(), .75));
}

float crane(vec3 p) {
    vec3 q = vec3(abs(p.x), p.yz);
    float o = ouvre * HAUT;
    float d = ell(p - vec3(0., .42, -.18), vec3(.78, .86, .95));
    d = smin(d, ell(p - vec3(0., -.12, .18), vec3(.60 - .05 * MAIGRE, .74, .60)), .25);
    // mâchoire, qui descend avec la bouche
    d = smin(d, ell(p - vec3(0., -.62 - o * .95, .16 - o * .1), vec3(.46 - .06 * MAIGRE, .40 + o * .3, .50)), .24);
    d = smin(d, length(p - vec3(0., -.86 - o * 1.28, .50 - o * .12)) - .15, .2);
    d = smin(d, caps(q, vec3(.56, -.12, -.12), vec3(.36, -.74 - o, .22), .13, .11), .2);
    // pommettes, creux des joues et des tempes
    d = smin(d, ell(q - vec3(.46, -.06, .50), vec3(.2, .12, .19)), .14);
    d = smax(d, -ell(q - vec3(.66, -.50 - o * .3, .52), vec3(.17, .34 + o * .3, .28)), .22 + .1 * (1. - MAIGRE)) ;
#if QUI == 1
    d = smin(d, ell(q - vec3(.42, -.22, .48), vec3(.24, .22, .24)), .22);
#endif
    d = smax(d, -ell(q - vec3(.86, .34, .34), vec3(.17, .26, .3)), .2);
    // arcade
    d = smin(d, caps(q, QUI == 1 || QUI == 2 ? vec3(.09, .27, .78) : vec3(.10, .335, .74), QUI == 1 || QUI == 2 ? vec3(.54, .43, .56) : vec3(.52, .38, .54), QUI == 1 ? .10 : .075, .07), .13);
    d = smax(d, -ell(q - (OEIL_C + vec3(0., .0, .22)), vec3(.22, .165, .22)), .13);
    // nez
#if QUI == 2
    d = smin(d, caps(p, vec3(0., .16, .62), vec3(0., -.08, .96), .10, .11), .2);
    d = smax(d, -ell(q - vec3(.065, -.14, .99), vec3(.05, .10, .12)), .05);
#elif QUI == 0
    d = smin(d, caps(p, vec3(0., .24, .74), vec3(0., -.02, .84), .05, .055), .1);
    d = smax(d, -ell(q - vec3(.05, -.13, .84), vec3(.045, .10, .12)), .04);
#else
    float gros = QUI == 1 ? .115 : .072;
    float loin = QUI == 4 ? .98 : QUI == 3 ? .97 : .93;
    d = smin(d, caps(p, vec3(0., .24, .74), vec3(0., -.12, loin), .055, gros), .1);
    d = smin(d, ell(q - vec3(.088, -.165, .85), vec3(.055, .06, .085)), .13);
    d = smax(d, -ell(q - vec3(.048, -.215, .92), vec3(.030, .05, .07)), .035);
#endif
    // plis du nez aux lèvres, tirés par le cri
    vec3 a = vec3(.15, -.13, .84), b = vec3(large() + .13, bas() - .02, .62);
    d += .035 * exp(-pow(caps(q, a, b, 0., 0.) / .035, 2.));
    d -= .022 * exp(-pow(caps(q, a + vec3(.07, 0, 0), b + vec3(.07, .02, 0), 0., 0.) / .05, 2.));
    // cou et tendons
    float cou = length(vec2(p.x, p.z + .30)) - .40;
    float tendon = caps(q, vec3(.5, -.5, -.2), vec3(.09, -2.2, .16), .07, .06);
    cou = smin(cou, tendon, .1);
#ifdef CORPS
    cou = smax(cou, -(p.y + 1.45), .2);
#endif
    d = smin(d, max(cou, p.y + .3), .2);
#if QUI == 3 || QUI == 2
    // oreilles pointues
    vec3 e = q - vec3(.74, .10, -.12); e.xy *= rot(-.95); e.z += e.y * .25;
    float larg = .17 * (1. - smoothstep(0., .85, e.y)) + .012;
    float or_ = ell(e - vec3(0., .34, 0.), vec3(larg + .03, .5, .07));
    or_ = smax(or_, -ell(e - vec3(0., .3, .07), vec3(larg * .7, .36, .06)), .04);
    d = smin(d, or_ * .7, .06);
#elif QUI != 5
    vec3 e = q - vec3(.78, .05, -.12);
    float or_ = ell(e, vec3(.055, .2, .13)); or_ = smax(or_, -ell(e - vec3(.03, 0., .04), vec3(.04, .13, .08)), .03);
    d = smin(d, or_, .05);
#endif
    return d;
}

float rides(vec3 p) {
    vec3 q = vec3(abs(p.x), p.yz);
    float r = 0.;
    float f = fbm3(p * vec3(2.5, 3., 2.5) + 4.);
    // front, contour des yeux, lèvre
    r += .008 * (.5 + f) * sin(p.y * 40. + f * 11. + q.x * q.x * 9.) * smoothstep(.36, .5, p.y) * smoothstep(1.05, .6, p.y);
    vec2 v = q.xy - OEIL_C.xy; float dv = length(v * vec2(.8, 1.1));
    r += .009 * sin(dv * 95. + f * 8.) * smoothstep(.17, .24, dv) * smoothstep(.42, .26, dv);
    float c = cavite(p);
    r += .006 * sin(atan(p.y - bas(), p.x) * 27. + f * 11.) * smoothstep(.03, .07, c) * smoothstep(.26, .1, c);
#if QUI == 4
    r *= 2.1; r += .012 * fbm3(p * vec3(6., 15., 6.));
#elif QUI == 3
    r *= .75;
#elif QUI == 5
    r *= .45; r += .012 * fbm3(p * 4.);
#elif QUI == 0
    r *= 1.3; r -= .02 * smoothstep(.06, 0., abs(fbm3(p * 2.6 + 9.)));
#endif
    return r;
}

float peau(vec3 p) {
    float d = crane(p);
    vec3 q = vec3(abs(p.x), p.yz);
    // paupières : une coque autour de l'oeil, fendue
    vec3 o = q - OEIL_C;
    float cote = p.x > 0. ? 1. : .86;
    vec3 f = o; f.y -= .012 - .22 * f.x * f.x; f.xy *= rot(-.10);
    float fente = ell(f - vec3(0., 0., OEIL_R), vec3(OEIL_R * .92, OEIL_R * .56 * FENTE * cote, OEIL_R * 1.3));
#if QUI == 0
    d = smax(d, -(length(o - vec3(0., 0., .08)) - .215), .07);
#else
    d = smin(d, length(o) - OEIL_R * 1.13, .05);
    d = smax(d, -fente, .025);
    d = max(d, -(length(o) - OEIL_R * 1.01));
#endif
    // bouche
    float c = cavite(p);
    d -= .045 * exp(-pow(c / .055, 2.)) * step(-.3, p.z);
    d = smax(d, -c, .035);
    return d;
}

vec2 plus(vec2 a, float d, float m) { return d < a.x ? vec2(d, m) : a; }

float dents(vec3 p, float sens, out float gencive) {
    float w = large() * .93, y0 = bas() + sens * demi() * (sens > 0. ? .84 : .80);
    vec3 c = p - vec3(0., y0, .17);
#if QUI == 3
    c.y -= .75 * p.x * p.x * (1.6 - ouvre * .5) * .8;
#endif
    float rz = QUI == 2 ? .56 : .50;
    if (sens < 0.) { rz -= .10; w *= .86; c.z += ouvre * .05; }
    float a = atan(c.x / w, c.z / rz);
    float R = length(vec2(c.x / w, c.z / rz));
#if QUI == 3
    float n = 9.5;
#elif QUI == 0
    float n = 5.6;
#elif QUI == 2
    float n = 5.;
#else
    float n = 5.2;
#endif
    float pas = 1. / n, i0 = floor(a / pas + .5);
    float d = 1e3;
    for (float k = -1.; k <= 1.; k++) {
        float i = i0 + k; if (abs(i * pas) > 1.35) continue;
        float g = h1(i * 3.7 + sens * 11. + float(QUI) * 5.);
        float aa = (i + (g - .5) * .35) * pas;
        vec3 b = vec3(sin(aa) * w, 0., cos(aa) * rz);
        vec3 l = c - b; l.xz *= rot(aa); l.xy *= rot((g - .5) * .34); l.yz *= rot(-sens * .12 + (h1(i + 2.) - .5) * .22);
        float y = -l.y * sens; // vers l'intérieur de la bouche
        float larg = pas * w * .5 * (.82 + .25 * h1(i * 1.3));
#if QUI == 0
        float L = .15 + .20 * g; float pointe = .85;
#elif QUI == 1
        float L = .13 + .10 * g; float pointe = .35;
        if (abs(i) == 2.) { L += .08; pointe = .8; }
        if (h1(i * 9.1 + sens) < .16) L = .03;
#elif QUI == 2
        float L = .10 + .08 * g; float pointe = .8; if (abs(i) == 2.) L = .34;
#elif QUI == 3
        float L = .12 + .05 * g; float pointe = .93;
#elif QUI == 4
        float L = .10 + .13 * g; float pointe = .45; if (h1(i * 5.3 + sens) < .3) L = .02;
#else
        float L = .10 + .07 * g; float pointe = .7;
#endif
        larg = max(larg, .02);
        float v = clamp(y / L, 0., 1.);
        float ww = larg * (1. - pointe * pow(v, 1.7)) + .002, ep = .042 * (1. - .75 * v);
        vec2 s = abs(l.xz) - vec2(ww, ep) * .6;
        float t = length(max(s, 0.)) + min(max(s.x, s.y), 0.) - min(ww, ep) * .45;
        t = smax(t, max(-y - .07, y - L), .02);
        d = min(d, t * .7);
    }
    vec3 g = c; float arc = (R - 1.) * min(w, rz);
    gencive = length(vec2(arc, g.y - sens * .055)) - .056 - .006 * cos(a * n * 6.283);
    gencive = max(gencive * .8, -c.z - .05);
    return d;
}

float meches(vec3 p, float n, float r, float ep, float g) { // rideau de cheveux autour de la tête
    float a = atan(p.x, p.z + .1);
    a += .10 * sin(p.y * 2.3 + g) + .05 * sin(p.y * 5.7 + g * 2.) + .03 * bruit(vec3(a * 9., p.y * 2., g));
    float k = a * n, i = floor(k + .5);
    float x = (k - i + .6 * (h1(i + g) - .5)) / n * r;
    float R = r + .05 * (h1(i * 1.7 + g) - .5) + .03 * sin(p.y * 4. + i);
    return length(vec2(x, length(vec2(p.x, p.z + .1)) - R)) - ep * (.4 + h1(i * 2.3 + g));
}

vec2 scene(vec3 p0) {
    vec3 p = gauchir(p0);
    vec3 q = vec3(abs(p.x), p.yz);
    float c = cavite(p);
    vec2 r = vec2(peau(p) + (c > -.02 ? rides(p) : 0.), PEAU);
#if QUI == 0
    r = plus(r, length(q - OEIL_C - vec3(0., 0., -.02)) - .02, OEIL);
#else
    r = plus(r, length(q - OEIL_C) - OEIL_R, OEIL);
#endif
    if (c < .15) {
        float g1, g2;
        float d1 = dents(p, 1., g1), d2 = dents(p, -1., g2);
        float irr = .008 * bruit(p * 22.);
        r = plus(r, min(g1, g2) + irr, GENCIVE);
        r = plus(r, min(d1, d2), DENT);
        // fond de gorge et langue
        vec3 l = p - vec3(.03 * sin(p.z * 7.), bas() - demi() * .52, .30);
        l.y -= .10 * sin(clamp(l.z * 3.2 + .8, 0., 3.1)) * (.6 + ouvre);
        float lg = ell(l, vec3(large() * .55, .075, QUI == 2 ? .72 : .40));
        lg += .018 * exp(-pow(l.x / .02, 2.)) + .006 * bruit(p * 40.);
        r = plus(r, lg * .7, LANGUE);
    }
#if QUI == 5
    if (p.y > -2.4) {
        float ouv = smoothstep(.0, .9, p.y);
        float d = min(meches(p, 26., .94 - .1 * ouv, .020, 1.), min(meches(p, 38., 1.0 - .1 * ouv, .013, 5.), meches(p, 17., 1.05 - .1 * ouv, .024, 9.)));
        float trou = 1. - smoothstep(.10, .30, abs(p.x + .10 + .08 * sin(p.y * 3.)));   // le visage paraît entre les mèches
        trou = max(trou, .75 * (1. - smoothstep(.0, .12, abs(abs(p.x) - .33))) * smoothstep(-.25, .0, p.y));
        d += trou * .05 * step(0., p.z);
#ifndef CORPS   // en jeu, de vraies mèches les remplacent
        r = plus(r, d * .55, CHEVEU);
#endif
        float cal = ell(p - vec3(0., .52, -.18), vec3(.86, .88, 1.0)) + .02 * sin(atan(p.x, p.z) * 90. + 5. * bruit(p * 3.));
        r = plus(r, max(cal, .78 - p.y - .35 * abs(p.x)) * .7, CHEVEU);
    }
#elif QUI == 4
    {
        float cal = ell(p - vec3(0., .50, -.22), vec3(.87, .90, .98)) + .022 * sin(p.x * 95. + 6. * bruit(p * 4.));
        r = plus(r, max(cal, .74 - p.y - .55 * abs(p.x)) * .7, CHEVEU);
        float toit = .42 * smoothstep(.45, 1.25, p.y); float d = min(meches(p, 30., .93 - toit, .009, 2.), meches(p, 21., .99 - toit, .010, 7.));
        d += .06 * (1. - smoothstep(.42, .66, abs(p.x))) * step(0., p.z) * step(h1(floor(atan(p.x, p.z + .1) * 30. + .5)), .86);
#ifndef CORPS
        r = plus(r, max(d, p.y - 1.2) * .55, CHEVEU);
#endif
        // lunettes rondes, tordues
        vec3 l = vec3(abs(p.x) - .315, p.y - .13 - .05 * p.x, p.z - .90 + .30 * p.x * p.x);
        float m = length(vec2(length(l.xy) - .205, l.z)) - .014;
        m = min(m, caps(vec3(abs(p.x), p.yz), vec3(0., .17, .94), vec3(.12, .16, .90), .012, .012));
        m = min(m, caps(vec3(abs(p.x), p.yz), vec3(.52, .15, .82), vec3(.82, .10, .0), .012, .012));
#ifndef CORPS
        r = plus(r, m, METAL);
#endif
    }
#elif QUI == 1 || QUI == 3
    {
        // bonnet et bourrelet de fourrure
        vec3 b = p - vec3(0., .78, -.12); b.yz *= rot(.16);
        float cone = length(vec2(b.x + .12 * b.y * b.y, b.z)) - .88 * (1. - .52 * clamp(b.y, 0., 1.6));
        cone = max(cone, -b.y) + .035 * sin(b.y * 9. + 3. * bruit(p * 2.)) + .012 * fbm3(p * 9.);
#ifdef CORPS
        cone = smax(cone, b.y - 1.72, .1);
#endif
        r = plus(r, cone * .6, FEUTRE);
        float an = atan(b.x, b.z);
        float bo = length(vec2((length(b.xz * vec2(1., .97)) - .87), b.y * .85)) - .135;
        bo += .045 * fbm3(p * 9.) + .020 * bruit(p * vec3(34., 22., 34.));
        r = plus(r, bo * .6, QUI == 1 ? FOURRURE : FEUTRE + 5.);
    }
#endif
#if QUI == 1
    {
        // barbe sale, en paquets, et moustache
        float o = ouvre * HAUT;
        vec3 b = p - vec3(0., -.95 - o * 1.05, .22);
        float d = ell(b, vec3(.66, .78, .50));
        d = smin(d, caps(q, vec3(.72, .0, .06), vec3(.52, -.8 - o, .20), .13, .2), .2);
        d = smax(d, -(c - .07), .09);
        float mo = caps(q, vec3(.07, -.27, .86), vec3(.42, -.42 - o * .35, .60), .065, .085);
        d = smin(d, mo, .05);
        float a = atan(p.x, p.z + .2);
        float paquet = bruit(vec3(a * 6. + .4 * sin(p.y * 4.), p.y * 1.1, 3.));
        float brin = sin(a * 120. + 9. * bruit(vec3(a * 5., p.y * 3., 1.)) + p.x * 20.);
        d += .07 * paquet + .012 * brin + .010 * bruit(vec3(a * 60., p.y * 5., 2.));
        r = plus(r, d * .5, CHEVEU);
        // sourcils
        float s = caps(q, vec3(.09, .30, .87), vec3(.54, .50, .62), .055, .04) + .05 * bruit(p * vec3(30., 12., 20.));
        r = plus(r, s * .6, CHEVEU);
    }
#endif
#if QUI == 2
    {
        // cornes annelées
        vec3 k = q - vec3(.40, .80, .34); k.xy *= rot(.42);
        float t = clamp(k.y / 1.1, 0., 1.);
        vec3 ax = vec3(.10 * t + .45 * t * t, 0., -.30 * t * t + .1 * t);
        float R = .20 * (1. - .75 * t);
        float d = length(k.xz - ax.xz) - R - .014 * sin(k.y * 42.);
        d = max(d, max(-k.y - .15, k.y - 1.15));
#ifndef CORPS
        r = plus(r, d * .6, CORNE);
#endif
        // crinière
        float a = atan(p.x, p.z + .2);
        float f = ell(p - vec3(0., .1, -.50), vec3(1.0, 1.25, .80)) + .10 * bruit(vec3(a * 14., p.y * 2.2, 1.)) + .025 * sin(a * 110. + p.y * 9.);
        r = plus(r, f * .45, CHEVEU);
        float barb = ell(p - vec3(0., -1.35 - ouvre * HAUT * 1.3, .34), vec3(.22, .42, .16)) + .05 * bruit(vec3(p.x * 22., p.y * 3., p.z * 22.));
        r = plus(r, barb * .5, CHEVEU);
    }
#endif
    return r;
}

float detail(vec3 p, float m) { // relief fin, pour la lumière seulement
    vec3 g = gauchir(p);
    float d = scene(p).x;
    if (m == PEAU) d += .0020 * bruit(g * 70.) + .0050 * fbm3(g * 17.) + .0011 * bruit(g * 150.);
    else if (m == FEUTRE) d += .006 * bruit(g * 80.);
    else if (m == GENCIVE || m == LANGUE) d += .004 * bruit(g * 50.);
    else if (m == CORNE) d += .008 * bruit(g * vec3(50., 14., 50.));
    else if (m == DENT) d += .0015 * bruit(g * vec3(60., 12., 60.));
    return d;
}
vec3 normale(vec3 p, float m) {
    vec2 e = vec2(1, -1) * .0022;
    return normalize(e.xyy * detail(p + e.xyy, m) + e.yyx * detail(p + e.yyx, m) + e.yxy * detail(p + e.yxy, m) + e.xxx * detail(p + e.xxx, m));
}
float marche(vec3 ro, vec3 rd, out float m) {
    float t = max(0., length(ro) - 3.4);
    m = 0.;
    for (int i = 0; i < 210; i++) {
        vec2 h = scene(ro + rd * t);
        if (h.x < .0006 * t) { m = h.y; return t; }
        t += h.x * .62;
        if (t > 9.) break;
    }
    return -1.;
}
float ombre(vec3 p, vec3 l, float maxi) {
    float r = 1., t = .02;
    for (int i = 0; i < 34; i++) {
        float h = scene(p + l * t).x;
        r = min(r, 9. * h / t);
        t += clamp(h * .8, .014, .12);
        if (r < .01 || t > maxi) break;
    }
    return clamp(r, 0., 1.);
}
float creux(vec3 p, vec3 n) {
    float o = 0., s = 1.;
    for (int i = 0; i < 6; i++) { float h = .012 + .055 * float(i); o += (h - scene(p + n * h).x) * s; s *= .78; }
    return clamp(1. - 2.1 * o, 0., 1.);
}
float veine(vec3 p) { return smoothstep(.055, .0, abs(fbm3(p))) ; }

void matiere(vec3 p, float m, vec3 n, out vec3 col, out float brille, out float rude, out float chair, out vec3 emet) {
    vec3 g = gauchir(p); vec3 q = vec3(abs(g.x), g.yz);
    float c = cavite(g);
    float t1 = fbm(g * 3.1 + 2.), t2 = fbm(g * 8. + 5.), t3 = fbm(g * 1.4 + 11.);
    emet = vec3(0.); brille = .35; rude = 30.; chair = 0.; col = vec3(.5);
    // du sang autour de la bouche, qui a coulé
    float coule = bruit(vec3(g.x * 26. + .8 * sin(g.y * 5.), g.y * .7, 3.)) + .35 * bruit(vec3(g.x * 60., g.y * 1.5, 8.));
    float sang = smoothstep(.06, -.05, c - .30 * t2 - .10 * t1 - .01) * .95;
    float chute = g.y - (bas() - demi() * .5);
    sang = max(sang, smoothstep(.30, .55, coule + .30 - abs(g.x) * .9 + chute * .22) * smoothstep(.12, -.12, chute) * step(0., g.z));
    if (m == PEAU) {
        chair = 1.; vec2 v = q.xy - OEIL_C.xy; float dv = length(v);
        float cerne = smoothstep(.40, .16, dv);
#if QUI == 0
        col = vec3(.60, .57, .52) + .13 * t1; col = mix(col, vec3(.33, .30, .36), .6 * smoothstep(.0, .5, t3 + .2));
        col = mix(col, vec3(.05, .035, .04), .93 * smoothstep(.36, .17, dv)); col = mix(col, vec3(.20, .13, .19), .55 * veine(g * 3.3));
        col = mix(col, vec3(.10, .05, .05), .85 * smoothstep(.05, .0, abs(fbm3(g * 2.6 + 9.))));
        brille = .30;
#elif QUI == 1
        col = vec3(.44, .335, .285) + .16 * t1; col = mix(col, vec3(.30, .075, .065), smoothstep(.34, .0, length(g - vec3(0., -.12, 1.0))) * .9);
        col = mix(col, vec3(.33, .11, .10), .55 * smoothstep(.34, .05, length(q - vec3(.44, -.12, .62)))); col = mix(col, vec3(.35, .06, .09), .6 * veine(g * 5.) * smoothstep(.3, -.1, g.y));
        col = mix(col, vec3(.035, .012, .015), .97 * smoothstep(.36, .20, dv)); col = mix(col, vec3(.16, .13, .12), .5 * smoothstep(-.05, .4, t3)); brille = .5;
#elif QUI == 2
        col = vec3(.135, .095, .085) + .09 * t1; col = mix(col, vec3(.16, .03, .025), .5 * smoothstep(.0, .4, t3)); col = mix(col, vec3(.17, .10, .09), smoothstep(.45, .1, length(g - vec3(0., -.1, 1.25)))); col *= .55 + .9 * smoothstep(-.3, .5, bruit(vec3(g.x * 70. + 6. * t1, g.y * 14., g.z * 14.))); col = mix(col, vec3(.03), .7 * cerne); brille = .7;
#elif QUI == 3
        col = vec3(.56, .52, .44) + .11 * t1; col = mix(col, vec3(.38, .40, .30), .5 * smoothstep(-.1, .4, t3)); col = mix(col, vec3(.22, .10, .14), .85 * cerne);
        col = mix(col, vec3(.50, .16, .13), .5 * smoothstep(.2, .0, length(g - vec3(0., -.1, 1.05)))); col = mix(col, vec3(.25, .20, .32), .4 * veine(g * 4.)); brille = .45;
#elif QUI == 4
        col = vec3(.60, .51, .44) + .12 * t1; col = mix(col, vec3(.36, .27, .20), .75 * smoothstep(.22, .5, t2 + .12)); col = mix(col, vec3(.25, .12, .16), .8 * cerne);
        col = mix(col, vec3(.26, .20, .36), .5 * veine(g * 4.4)); brille = .32;
#else
        col = vec3(.40, .47, .47) + .12 * t1; col = mix(col, vec3(.20, .27, .24), .7 * smoothstep(.0, .45, t3 + .1)); col = mix(col, vec3(.13, .12, .20), .85 * cerne);
        col = mix(col, vec3(.12, .15, .28), .75 * veine(g * 3.6)); col = mix(col, vec3(.30, .16, .24), .4 * smoothstep(.2, .5, t2)); brille = 1.25; rude = 55.;
#endif
        float levre = smoothstep(.085, .02, c);
        col = mix(col, QUI == 5 ? vec3(.12, .10, .20) : vec3(.13, .045, .045), .75 * levre);
        col = mix(col, vec3(.10, .012, .012), smoothstep(.0, -.05, c) );
        float s = sang * (QUI == 5 ? .25 : 1.);
        col = mix(col, vec3(.085, .004, .004) * (.7 + .8 * t2), .94 * s); brille = mix(brille, 1.7, s); rude = mix(rude, 70., s);
        col *= 1. - .35 * smoothstep(.0, .5, -t2);
    } else if (m == DENT) {
        float racine = smoothstep(.14, .02, abs(abs(g.y - bas()) - demi() * .78));
        col = mix(vec3(.66, .57, .38), vec3(.30, .19, .07), clamp(.45 * racine + .55 * smoothstep(-.1, .5, t2), 0., 1.));
        col = mix(col, vec3(.05, .03, .02), .85 * smoothstep(.25, .42, bruit(g * 9. + 3.)));
        col = mix(col, vec3(.26, .01, .01), .75 * smoothstep(-.12, .32, t2 + .5 * racine - .22)); brille = 1.5; rude = 90.; chair = .35;
    } else if (m == GENCIVE) { col = mix(vec3(.15, .022, .025), vec3(.04, .008, .012), smoothstep(-.1, .4, t2)); brille = 1.9; rude = 80.; chair = .7;
    } else if (m == LANGUE) { col = mix(vec3(.19, .04, .045), vec3(.05, .012, .02), smoothstep(-.2, .4, t2)); brille = 1.7; rude = 60.; chair = .8;
    } else if (m == OEIL) {
        float s = sign(g.x); vec3 o = normalize(q - OEIL_C); vec3 dir = normalize(vec3(regard.x * s + (QUI == 3 ? -.05 : -.02), regard.y, 1.));
        if (QUI == 1) col *= .0; if (QUI == 4) dir = normalize(vec3(.1 * s, .62, .7));
        float a = acos(clamp(dot(o, dir), -1., 1.));
        float rouge = smoothstep(.10, .0, abs(fbm3(o * 7. + s))) * smoothstep(.45, 1.1, a);
        col = mix(QUI == 1 ? vec3(.10, .03, .025) : vec3(.36, .31, .24), vec3(.17, .012, .012), clamp(rouge * .95 + smoothstep(.45, 1.15, a) * .85, 0., 1.));
        float iris = QUI == 3 ? .17 : QUI == 2 ? .8 : .40, pup = QUI == 3 ? .07 : .10;
        float fib = bruit(vec3(atan(o.x - dir.x, o.y - dir.y) * 9., a * 7., 2.));
        vec3 ci = QUI == 1 ? vec3(.62, .66, .64) : QUI == 2 ? vec3(.75, .36, .03) : QUI == 3 ? vec3(.10, .09, .03) : vec3(.52, .56, .56);
        col = mix(col, ci * (.65 + .5 * fib), smoothstep(iris + .02, iris - .02, a)); col = mix(col, col * .2, smoothstep(.06, .0, abs(a - iris)));
#if QUI == 2
        float pu = max(abs(dot(o - dir, vec3(0, 1, 0))) - .10, abs(dot(o - dir, vec3(1, 0, 0))) - .38);
        col = mix(col, vec3(.004), smoothstep(.03, -.02, pu)); emet = ci * .12 * smoothstep(iris, iris - .2, a) * step(0., pu);
#elif QUI == 4
        col = mix(col, vec3(.44, .41, .34), .5);
#elif QUI == 5
        col = mix(col, vec3(.42, .48, .48), .72); col = mix(col, vec3(.25, .30, .32), .55 * smoothstep(pup + .06, pup, a));
#else
        col = mix(col, vec3(.004), smoothstep(pup + .015, pup - .01, a));
#endif
        brille = 3.2; rude = 260.; chair = .3;
#if QUI == 0
        col = vec3(1.); emet = vec3(3.); 
#endif
    } else if (m == CHEVEU) {
        float a = atan(g.x, g.z + .15); float br = .5 + .5 * sin(a * 150. + 12. * bruit(vec3(a * 7., g.y * 2., 1.)));
#if QUI == 1
        col = mix(vec3(.27, .24, .19), vec3(.44, .40, .33), br); col = mix(col, vec3(.26, .19, .12), .7 * smoothstep(-.1, .4, t1));
        float s = smoothstep(.30, .02, c + .55 * t2 + .2 * t1); col = mix(col, vec3(.075, .006, .005), .93 * max(s, sang)); col *= .62; brille = .35;
#elif QUI == 2
        col = mix(vec3(.018, .014, .012), vec3(.085, .062, .05), br); brille = .5;
#elif QUI == 4
        col = mix(vec3(.30, .28, .26), vec3(.56, .53, .50), br); brille = .5;
#else
        col = mix(vec3(.006, .007, .009), vec3(.024, .026, .03), br); brille = 1.9; rude = 45.;
#endif
    } else if (m == FEUTRE) { col = (QUI == 1 ? vec3(.62, .035, .03) : vec3(.06, .30, .10)) * (1. + .6 * t2) ; col = mix(col, vec3(.05, .03, .02), .65 * smoothstep(.0, .45, t1)); brille = .08;
    } else if (m == FOURRURE) { col = mix(vec3(.60, .56, .48), vec3(.30, .23, .15), smoothstep(-.2, .4, t1)); col = mix(col, vec3(.20, .01, .01), .9 * smoothstep(.12, .3, t3 + .1 * t2)); brille = .08;
    } else if (m == FEUTRE + 5.) { col = vec3(.16, .15, .13) * (1. + .7 * t2); col = mix(col, vec3(.07, .006, .005), .85 * smoothstep(.0, .25, t3)); brille = .08;
    } else if (m == CORNE) { col = mix(vec3(.10, .075, .055), vec3(.30, .24, .17), smoothstep(-.3, .4, t2 + .4 * sin(g.y * 42.))); brille = .6; rude = 40.;
    } else if (m == METAL) { col = vec3(.42, .30, .12); brille = 3.; rude = 80.; }
}

vec3 rayon(vec2 f) {
    vec2 u = (f - .5 * taille) / taille.y;
    vec3 ro = vec3(0., 0., pres), rd = normalize(vec3(u, -1.55));
    vec3 pivot = vec3(0., HAUTEUR - ouvre * HAUT * .42, 0.);
    mat2 rz = rot(pose.z), rx = rot(pose.y), ry = rot(pose.x);
    #define T(v) v.xy *= rz; v.yz *= rx; v.xz *= ry;
    T(ro) T(rd)
    vec3 l1 = vec3(-.55, -.95, 2.5), l2 = vec3(1.5, 1.2, -1.1), l3 = vec3(-1.9, .5, -.6);
    T(l1) T(l2) T(l3)
    float m; float t = marche(ro + pivot, rd, m);
    if (m == 0.) return vec3(0.);
    vec3 p = ro + pivot + rd * t; vec3 n = normale(p, m);
    vec3 col, em; float br, ru, ch; matiere(p, m, n, col, br, ru, ch, em);
    float ao = creux(p, n);
    vec3 L = l1 + pivot - p; float dist = length(L); L /= dist;
    float s = ombre(p + n * .006, L, min(dist, 2.2));
    float nl = dot(n, L);
    vec3 dif = vec3(max(nl, 0.) * s);
    // la lumière traverse un peu la peau : le terminateur rougit
    dif += ch * vec3(.17, .035, .022) * smoothstep(-.45, .35, nl) * (1. - max(nl, 0.)) * (.35 + .65 * s);
    vec3 h = normalize(L - rd); float fr = .04 + .96 * pow(1. - max(dot(h, -rd), 0.), 5.);
    float sp = pow(max(dot(n, h), 0.), ru) * (ru + 8.) / 25. * fr * br * 2.6 * s * step(0., nl);
    if (m == CHEVEU) { vec3 ta = normalize(vec3(0., 1., 0.) - n * n.y); float th = dot(ta, h); sp = pow(sqrt(max(0., 1. - th * th)), 60.) * .022 * br * s; }
    vec3 lum = vec3(1.0, .93, .82) * 6.2 / (dist * dist);
    vec3 c = (col * dif + sp) * lum;
    vec3 K = normalize(l2 + pivot - p); c += (col * .8 + .10 * br) * pow(max(dot(n, K), 0.), 1.5) * vec3(.22, .34, .55) * 1.1 * ombre(p + n * .01, K, 1.);
    K = normalize(l3 + pivot - p); c += (col * .8 + .08 * br) * pow(max(dot(n, K), 0.), 1.5) * vec3(.55, .07, .04) * .9;
    c += col * (.035 + .02 * n.y) * vec3(.7, .85, 1.);
    c *= mix(.12, 1., ao);
    if (cavite(gauchir(p)) < 0. && m != DENT) c *= smoothstep(-.35, .62, p.z) ; // la gorge se perd dans le noir
    return c + em;
}

void main() {
    vec3 s = vec3(0.);
    for (int i = 0; i < AA; i++) for (int j = 0; j < AA; j++) s += min(rayon(gl_FragCoord.xy + coin + (vec2(i, j) + .25) / float(AA) - .25), vec3(4.));
    s /= float(AA * AA);
    s = s * (2.51 * s + .03) / (s * (2.43 * s + .59) + .14);
    sortie = vec4(pow(clamp(s, 0., 1.), vec3(1. / 2.2)), 1.);
}
