#version 150

// Image finale : les lampes modèlent les surfaces, puis la brume se pose par-dessus.

#define LUMIERES 24

uniform sampler2D Profondeur;
uniform sampler2D Image;
uniform sampler2D Brume;     // en demi-résolution
uniform sampler2D Bruit;
uniform sampler2D Ciel;
uniform vec3 Soleil;
uniform vec3 Astre;
uniform vec3 CouleurAstre;
uniform vec3 Camera;
uniform float Beau;
uniform float Dehors;        // part de ciel au-dessus du joueur
uniform float Aurore;
uniform float Eclair;
uniform float Mouille;
uniform float Portee;        // distance d'affichage
uniform mat4 VersMonde;
uniform vec3 Regard;
uniform vec3 Torche;
uniform float ForceTorche;
uniform float Force;
uniform vec4 Lampes[LUMIERES];
uniform vec3 Couleurs[LUMIERES];

in vec2 uv;
out vec4 fragColor;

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

float n2(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return textureLod(Bruit, (i + f + 0.5) / 256.0, 0.0).r;
}

vec3 lieu(vec2 q) {
    vec4 h = VersMonde * vec4(vec3(q, textureLod(Profondeur, q, 0.0).r) * 2.0 - 1.0, 1.0);
    return h.xyz / h.w;
}

// Distance devant la caméra : bien moins cher que de retrouver le point entier.
float profondeur(float z) {
    return 1.0 / max(1e-5, VersMonde[2][3] * (z * 2.0 - 1.0) + VersMonde[3][3]);
}

vec3 proche(vec3 a, vec3 b) {
    return dot(a, a) < dot(b, b) ? a : b;
}

void main() {
    vec3 base = texture(Image, uv).rgb;
    float z = textureLod(Profondeur, uv, 0.0).r;
    vec3 p = lieu(uv);
    float loin = length(p);
    vec3 c = base;
    if (z < 1.0) {
        vec2 e = 1.0 / vec2(textureSize(Profondeur, 0));
        vec3 dx = proche(lieu(uv + vec2(e.x, 0.0)) - p, p - lieu(uv - vec2(e.x, 0.0)));
        vec3 dy = proche(lieu(uv + vec2(0.0, e.y)) - p, p - lieu(uv - vec2(0.0, e.y)));
        vec3 n = normalize(cross(dx, dy));
        n *= dot(n, p) > 0.0 ? -1.0 : 1.0;
        vec3 recu = vec3(0.0);
        for (int i = 0; i < LUMIERES; i++) {
            vec4 l = Lampes[i];
            if (l.w <= 0.0) {
                break;
            }
            vec3 v = l.xyz - p;
            float d2 = dot(v, v);
            if (d2 > 144.0) {
                continue;
            }
            float d = sqrt(d2);
            float face = d < 0.75 ? 1.3 : max(0.0, dot(n, v / d)) * 0.9 + 0.1;
            float bord = 1.0 - d2 / 144.0;
            recu += Couleurs[i] * l.w * face * bord * bord / (0.7 + 0.16 * d2);
        }
        vec3 v = p - Torche;
        float d = length(v);
        float cone = smoothstep(0.875, 0.965, dot(v / d, Regard));
        recu += vec3(1.0, 0.93, 0.80) * ForceTorche * cone * (0.35 + 0.65 * max(0.0, dot(n, -v / d))) * 1.35 / (1.0 + 0.006 * d * d);
        // Soleil rasant, clair de lune, reflets verts de l'aurore : la neige prend la couleur du ciel.
        recu += CouleurAstre * (max(0.0, dot(n, Astre)) * 0.75 - 0.12) * Beau * Dehors;
        recu += (vec3(0.04, 0.26, 0.15) * Aurore + vec3(0.8, 0.85, 1.0) * Eclair) * (0.5 + 0.5 * n.y) * Dehors;
        // La lumière du jeu est plate : un peu moins d'elle, beaucoup plus de relief près des lampes.
        c = base * max(vec3(0.0), 0.86 + recu * 1.15);
        if (Mouille > 0.0 && n.y > 0.9) {
            // Sous la pluie, le sol fonce et reflète le ciel, par flaques.
            vec2 q = p.xz + Camera.xz;
            float flaque = smoothstep(0.42, 0.62, n2(q * 0.55) * 0.65 + n2(q * 1.7 + 5.0) * 0.35);
            vec3 r = reflect(p / max(loin, 0.01), vec3(0.0, 1.0, 0.0));
            float miroir = 0.05 + 0.95 * pow(1.0 - clamp(r.y, 0.0, 1.0), 4.0);
            c *= 1.0 - Mouille * Dehors * (0.12 + 0.18 * flaque);
            c += air(r) * miroir * flaque * 0.6 * Mouille * Dehors;
        }
        // Tout au fond, le relief se perd dans l'air au lieu d'être coupé net.
        vec3 vers = p / max(loin, 0.01);
        c = mix(c, air(vers), smoothstep(0.72, 0.98, length(p.xz) / Portee) * Beau);
    }

    // Agrandissement de la brume sans qu'elle bave autour des silhouettes.
    vec2 pas = 1.0 / vec2(textureSize(Brume, 0));
    vec4 brume = vec4(0.0);
    if (z >= 1.0) {
        for (int i = 0; i < 4; i++) {
            brume += textureLod(Brume, uv + (vec2(i & 1, i >> 1) * 1.6 - 0.8) * pas, 0.0) * 0.25;
        }
    } else {
        float ici = profondeur(z), total = 0.0;
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                vec2 q = uv + vec2(x, y) * pas;
                float ecart = abs(profondeur(textureLod(Profondeur, q, 0.0).r) - ici) / (0.25 + 0.04 * ici);
                float poids = exp(-ecart * ecart) + 1e-4;
                brume += textureLod(Brume, q, 0.0) * poids;
                total += poids;
            }
        }
        brume /= total;
    }
    // Une ampoule perce la brume bien plus loin que ce qu'elle éclaire.
    float ampoule = smoothstep(0.55, 0.9, base.r) * smoothstep(0.18, 0.4, base.r - base.b);
    c = c * mix(brume.a, sqrt(brume.a), ampoule) + brume.rgb;

    // Les hautes lumières s'arrondissent au lieu de brûler ; un grain invisible évite les bandes dans le noir.
    c = mix(c, 0.7 + 0.3 * (1.0 - exp(-(c - 0.7) / 0.3)), step(0.7, c));
    float g = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    fragColor = vec4(mix(base, c, Force) + (g - 0.5) / 255.0, 1.0);
}
