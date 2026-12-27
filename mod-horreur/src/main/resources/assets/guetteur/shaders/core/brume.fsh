#version 150

// Brume en volume, calculée en demi-résolution : lumière diffusée vers l'œil (rgb) et ce qui reste du décor (a).

#define LUMIERES 24
#define PAS 14
#define FIN 200.0

uniform sampler2D Profondeur;
uniform sampler2D Bruit;
uniform sampler2D Ciel;
uniform vec3 Soleil;
uniform float Eclair;
uniform float Beau;          // 1 par ciel dégagé : la brume prend la couleur de l'air
uniform mat4 VersMonde;      // écran -> monde, relatif à la caméra
uniform mat4 VersEcran;
uniform vec3 Derive;         // caméra + vent, pour le bruit
uniform float Sol;           // hauteur du sol par rapport à la caméra
uniform float Densite;
uniform vec3 Ambiance;
uniform vec3 Astre;          // direction du soleil ou de la lune
uniform vec3 CouleurAstre;
uniform vec3 Regard;
uniform vec3 Torche;         // place de la lampe torche, relative à la caméra
uniform float ForceTorche;
uniform vec4 Lampes[LUMIERES];     // position relative, puissance
uniform vec3 Couleurs[LUMIERES];

in vec2 uv;
out vec4 fragColor;

float bruit(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec2 ab = textureLod(Bruit, (i.xz + vec2(37.0, 17.0) * i.y + f.xz + 0.5) / 256.0, 0.0).rg;
    return mix(ab.x, ab.y, f.y);
}

vec3 air(vec3 r) {
    float cote = Soleil.x >= 0.0 ? 1.0 : -1.0;
    float a = acos(clamp(r.x * cote / max(1e-4, length(r.xz)), -1.0, 1.0)) / 3.14159265;
    vec3 l = textureLod(Ciel, vec2(a, sqrt(clamp(r.y, 0.0, 1.0))), 0.0).rgb;
    if (r.y < 0.0) {
        // Sous l'horizon, une brume plus sombre que le ciel.
        vec3 haut = textureLod(Ciel, vec2(a, 0.62), 0.0).rgb;
        l = mix(l, haut * 0.85 + dot(l, vec3(0.05)), smoothstep(0.0, 0.30, -r.y));
    }
    return pow(1.0 - exp(-l * 1.25), vec3(1.0 / 1.35));
}

float densite(vec3 p) {
    float haut = max(0.0, p.y - Sol - 1.5);
    vec3 q = (p + Derive) * 0.07;
    float n = bruit(q) * 0.65 + bruit(q * 2.0) * 0.35;
    // Des nappes : par endroits un voile léger, ailleurs un mur.
    return Densite * exp(-haut / 13.0) * (0.5 + 1.6 * smoothstep(0.28, 0.78, n));
}

float faisceau(vec3 p) {
    vec3 v = p - Torche;
    float d = length(v);
    return smoothstep(0.86, 0.985, dot(v / max(d, 0.01), Regard)) / (1.0 + 0.035 * d * d) * smoothstep(0.3, 2.5, d);
}

// Part de ciel visible en remontant vers l'astre : les troncs et les toits découpent des rayons.
float rayons() {
    vec4 e = VersEcran * vec4(Astre * 100.0, 1.0);
    if (e.w <= 0.0) {
        return 0.6;
    }
    vec2 but = e.xy / e.w * 0.5 + 0.5;
    vec2 pas = (but - uv) / 16.0;
    float g = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float s = 0.0;
    for (int i = 0; i < 16; i++) {
        vec2 q = uv + pas * (float(i) + g);
        s += clamp(q, 0.0, 1.0) == q ? step(0.99999, textureLod(Profondeur, q, 0.0).r) : 0.6;
    }
    return s / 16.0;
}

void main() {
    float z = texture(Profondeur, uv).r;
    vec4 h = VersMonde * vec4(vec3(uv, z) * 2.0 - 1.0, 1.0);
    vec3 r = h.xyz / h.w;
    float loin = length(r);
    r /= loin;
    loin = z >= 1.0 ? FIN : min(loin, FIN);

    float mu = dot(r, Astre);
    float phase = 0.25 + 0.55 * pow(max(0.0, 0.5 + 0.5 * mu), 6.0) + 0.9 * pow(max(0.0, mu), 48.0);
    vec3 source = mix(Ambiance, air(r), Beau) + CouleurAstre * phase * rayons() + vec3(0.42, 0.46, 0.58) * Eclair;

    // Un décalage différent à chaque point, lissé ensuite par l'agrandissement.
    float g = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float reste = 1.0, avant = 0.0;
    vec3 lueur = vec3(0.0);
    for (int i = 0; i < PAS; i++) {
        float a = (float(i) + 1.0) / float(PAS);
        float t = loin * a * a;
        float dt = t - avant;
        vec3 p = r * (avant + dt * g);
        float garde = exp(-densite(p) * dt);
        lueur += reste * (1.0 - garde) * (source + vec3(1.0, 0.93, 0.80) * faisceau(p) * ForceTorche * 0.75);
        reste *= garde;
        avant = t;
    }

    // Halo de chaque lampe : intégrale exacte de sa lumière le long du regard, jusqu'au premier obstacle.
    float moyenne = -log(max(reste, 1e-4)) / loin;
    for (int i = 0; i < LUMIERES; i++) {
        vec4 l = Lampes[i];
        if (l.w <= 0.0) {
            continue;
        }
        float b = dot(l.xyz, r);
        float carre = max(0.0, dot(l.xyz, l.xyz) - b * b);
        float s = sqrt(carre + 0.3);
        float portee = 1.0 - smoothstep(16.0, 100.0, carre);
        if (portee <= 0.0) {
            continue;
        }
        float airs = (atan((loin - b) / s) + atan(b / s)) / s;
        float ou = clamp(b, 0.0, loin);
        lueur += Couleurs[i] * l.w * airs * portee * (densite(r * ou) * 0.35 + Densite * 0.5 + 0.008) * exp(-moyenne * 0.8 * ou);
    }
    fragColor = vec4(lueur, reste);
}
