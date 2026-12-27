#version 150

// Le ciel complet : air, étoiles, Voie lactée, lune, soleil, puis aurores et nuages. Dessiné seulement là où rien ne le cache.

uniform sampler2D Bruit;
uniform sampler2D Ciel;
uniform sampler2D Voiles;
uniform mat4 VersMonde;
uniform vec3 Soleil;
uniform float Lune;
uniform float Phase;
uniform float Secondes;
uniform float Force;
uniform float Nuages;

in vec2 uv;
out vec4 fragColor;

float n2(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return textureLod(Bruit, (i + f + 0.5) / 256.0, 0.0).r;
}

float n3(vec3 p) {
    float z = floor(p.z), f = fract(p.z);
    return mix(n2(p.xy + z * vec2(37.0, 17.0)), n2(p.xy + (z + 1.0) * vec2(37.0, 17.0)), f * f * (3.0 - 2.0 * f));
}

vec4 tirer(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    vec4 v = vec4(q, q.x + q.y);
    return fract((v.xxyz + v.yzzw) * v.zywx);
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
    return l;
}

vec3 filtre(float y) {
    float masse = 1.0 / (max(y, 0.0) + 0.045);
    return exp(-vec3(0.040, 0.135, 0.27) * masse);
}

// Une étoile au plus par case, sur les six faces d'un cube qui tourne avec la voûte.
vec3 etoiles(vec3 d, float cases, float rares, float pixel, float hauteur, float nuit) {
    vec3 a = abs(d);
    vec2 p;
    float face;
    if (a.x > a.y && a.x > a.z) {
        p = d.yz / a.x; face = d.x > 0.0 ? 0.0 : 1.0;
    } else if (a.y > a.z) {
        p = d.xz / a.y; face = d.y > 0.0 ? 2.0 : 3.0;
    } else {
        p = d.xy / a.z; face = d.z > 0.0 ? 4.0 : 5.0;
    }
    float grand = max(a.x, max(a.y, a.z));
    vec2 q = (p * 0.5 + 0.5) * cases;
    vec4 h = tirer(floor(q) + face * 131.0 + cases);
    if (h.x > rares) {
        return vec3(0.0);
    }
    vec2 e = fract(q) - (0.25 + 0.5 * h.yz);
    float loin = length(e) * 2.0 / cases * grand;
    float rang = h.x / rares;
    // Peu de très brillantes, beaucoup de faibles ; les plus brillantes s'allument les premières au crépuscule.
    float eclat = 0.10 + 1.9 * pow(1.0 - rang, 7.0) + 0.35 * (1.0 - rang);
    eclat *= smoothstep(0.75 * rang, 0.75 * rang + 0.25, nuit);
    float taille = max(pixel * 0.75, 0.00075);
    float point = exp(-loin * loin / (taille * taille)) + 0.05 * pow(1.0 - rang, 4.0) * exp(-loin / (taille * 3.2));
    // L'air qui bouge les fait scintiller, surtout près de l'horizon.
    float allure = 2.5 + 5.0 * h.w;
    float tremble = 0.5 + 0.5 * sin(Secondes * allure + h.y * 40.0) * sin(Secondes * allure * 0.63 + h.z * 40.0);
    eclat *= mix(1.0, 0.35 + 1.1 * tremble, mix(0.75, 0.40, clamp(hauteur * 1.6, 0.0, 1.0)));
    vec3 teinte = mix(vec3(1.0, 0.70, 0.45), vec3(0.62, 0.76, 1.0), smoothstep(0.08, 0.62, h.w));
    return mix(teinte, vec3(1.0), 0.35) * eclat * point;
}

float mer(vec2 p, vec2 centre, vec2 taille) {
    return smoothstep(1.18, 0.72, length((p - centre) / taille));
}

float rayons(vec2 p, vec2 centre, float portee) {
    vec2 v = p - centre;
    float d = length(v);
    float a = atan(v.y, v.x);
    return exp(-d / portee) * (0.35 + 0.65 * smoothstep(0.45, 0.8, n2(vec2(a * 3.2 + 20.0, d * 2.0)))) + smoothstep(0.035, 0.015, d);
}

// Les vraies mers de la Lune, à leur place, aux bords rongés ; Tycho, Copernic et Kepler avec leurs éjectas clairs.
float sol(vec2 p) {
    vec2 q = p + (vec2(n2(p * 7.0 + 3.0), n2(p * 7.0 + 50.0)) - 0.5) * 0.16 + (vec2(n2(p * 19.0), n2(p * 19.0 + 31.0)) - 0.5) * 0.06;
    float m = mer(q, vec2(-0.25, 0.53), vec2(0.31, 0.28));
    m = max(m, mer(q, vec2(0.27, 0.45), vec2(0.18, 0.17)));
    m = max(m, mer(q, vec2(0.46, 0.15), vec2(0.24, 0.19)));
    m = max(m, mer(q, vec2(0.80, 0.29), vec2(0.085, 0.11)));
    m = max(m, 0.85 * mer(q, vec2(0.71, -0.07), vec2(0.13, 0.20)));
    m = max(m, 0.80 * mer(q, vec2(0.53, -0.27), vec2(0.09, 0.09)));
    m = max(m, 0.95 * mer(q, vec2(-0.72, 0.24), vec2(0.20, 0.42)));
    m = max(m, 0.80 * mer(q, vec2(-0.45, 0.02), vec2(0.26, 0.17)));
    m = max(m, 0.90 * mer(q, vec2(-0.60, -0.40), vec2(0.11, 0.11)));
    m = max(m, 0.80 * mer(q, vec2(-0.26, -0.33), vec2(0.23, 0.17)));
    m = max(m, 0.65 * mer(q, vec2(0.02, 0.83), vec2(0.42, 0.055)));
    m = max(m, 0.70 * mer(q, vec2(0.06, 0.22), vec2(0.09, 0.08)));
    float grain = n2(p * 17.0) * 0.5 + n2(p * 39.0) * 0.3 + n2(p * 80.0) * 0.2;
    float s = mix(0.86, 0.40, m * (0.82 + 0.36 * n2(p * 9.0))) + (grain - 0.5) * 0.22;
    s += 0.34 * rayons(p, vec2(-0.14, -0.68), 0.30) + 0.24 * rayons(p, vec2(-0.33, 0.17), 0.09) + 0.20 * rayons(p, vec2(-0.60, 0.14), 0.07);
    return clamp(s, 0.1, 1.15);
}

float relief(vec2 p) {
    float h = 0.0;
    for (int k = 0; k < 3; k++) {
        float ech = 4.0 + float(k) * 5.0;
        vec2 q = p * ech + float(k) * 17.0;
        vec2 i = floor(q);
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                vec4 a = tirer(i + vec2(x, y));
                float d = length(q - i - vec2(x, y) - a.xy) / (0.12 + 0.30 * a.z * a.z);
                h += (smoothstep(1.25, 1.0, d) * smoothstep(0.55, 1.0, d) - 0.55 * smoothstep(1.0, 0.3, d)) * (0.12 + 0.3 * a.z * a.z) / ech * step(a.w, 0.6);
            }
        }
    }
    return h;
}

void main() {
    vec4 h4 = VersMonde * vec4(uv * 2.0 - 1.0, 1.0, 1.0);
    vec3 r = normalize(h4.xyz / h4.w);
    float pixel = length(fwidth(r)) * 0.7;
    vec3 l = air(r);
    // Sous un ciel couvert, même l'horizon est gris.
    float couvert = smoothstep(0.55, 0.95, Nuages);
    vec3 zenith_ = textureLod(Ciel, vec2(0.5, 0.75), 0.0).rgb;
    l = mix(l, vec3(dot(mix(l, zenith_, 0.75), vec3(0.3, 0.5, 0.2))) * vec3(0.90, 0.95, 1.0), couvert * 0.92);
    vec4 voiles = texture(Voiles, uv);
    float nuit = smoothstep(0.02, -0.30, Soleil.y);
    vec3 fond = vec3(0.0);
    vec3 lune = -Soleil;
    float ml = dot(r, lune);
    const float RL = 0.055;
    vec3 axe = vec3(0.0, 0.0, 1.0);
    vec3 cote = normalize(cross(lune, axe));
    vec2 pl = vec2(dot(r, cote), dot(r, axe)) / RL;
    float bord = length(pl);
    bool disque = ml > 0.0 && bord < 1.0;

    if (r.y > -0.01 && nuit > 0.0) {
        float leve = smoothstep(-0.01, 0.16, r.y);
        // La voûte tourne avec le soleil, autour du même axe, un peu penché.
        vec3 d = vec3(dot(r, Soleil), dot(r, vec3(-Soleil.y, Soleil.x, 0.0)), r.z);
        d.yz = mat2(0.86, 0.51, -0.51, 0.86) * d.yz;
        if (!disque) {
            fond += etoiles(d, 46.0, 0.34, pixel, r.y, nuit) * 2.6;
            fond += etoiles(d.yzx, 120.0, 0.20, pixel, r.y, nuit) * 1.0;
            fond += etoiles(d.zxy, 260.0, 0.34, pixel, r.y, nuit) * 0.24;
            // La Voie lactée, avec ses nuages de poussière.
            float lat = dot(d, normalize(vec3(0.42, 0.55, 0.72)));
            float bande = exp(-lat * lat * 16.0);
            if (bande > 0.01) {
                float gaz = n3(d * 5.0 + 3.0) * 0.55 + n3(d * 12.0) * 0.3 + n3(d * 27.0) * 0.15;
                float poussiere = smoothstep(0.42, 0.66, n3(d * 4.0 + 31.0) * 0.6 + n3(d * 10.0 + 7.0) * 0.4) * exp(-lat * lat * 70.0);
                float lait = bande * (0.25 + 1.3 * gaz * gaz) * (1.0 - 0.8 * poussiere);
                fond += mix(vec3(0.55, 0.62, 0.95), vec3(1.0, 0.82, 0.66), exp(-lat * lat * 60.0) * 0.6) * lait * 0.19 * nuit;
                fond += etoiles(d.xzy, 420.0, 0.5 * bande, pixel, r.y, nuit) * 0.30;
            }
            // Une étoile filante de temps en temps.
            float tour = floor(Secondes / 9.0);
            vec4 f = tirer(vec2(tour, 7.0));
            float t = fract(Secondes / 9.0) * 9.0 - f.w * 7.0;
            if (t > 0.0 && t < 0.9) {
                vec3 de = normalize(vec3(f.x * 2.0 - 1.0, 0.45 + 0.5 * f.y, f.z * 2.0 - 1.0));
                vec3 sens = normalize(cross(de, vec3(f.z - 0.5, 0.2, f.x - 0.5)));
                sens *= sens.y > 0.0 ? -1.0 : 1.0;
                vec3 v = r - de - sens * t * 0.55;
                float long_ = -dot(v, sens);
                float large = length(v + sens * long_);
                fond += vec3(0.85, 0.95, 1.0) * exp(-large * large / (pixel * pixel * 1.6)) * step(0.0, long_) * exp(-long_ * 14.0) * sin(t / 0.9 * 3.1416) * 1.6;
            }
        }
        // La pleine lune noie les plus faibles.
        fond *= leve * (1.0 - 0.45 * Lune * smoothstep(-0.05, 0.3, lune.y)) * (1.0 - 0.6 * Lune * exp(-bord * 0.12));
    }

    if (lune.y > -0.08 && ml > 0.0) {
        vec3 teinte = filtre(lune.y) / filtre(1.0) * vec3(1.0, 0.97, 0.90);
        float soir = mix(0.42, 1.0, nuit);
        if (bord < 1.03) {
            vec2 q = pl;
            float z = sqrt(max(0.0, 1.0 - dot(q, q)));
            vec2 carte = q / (0.55 + 0.45 * z);
            float e = max(0.03, pixel / RL * 1.5);
            float h0 = relief(carte);
            vec2 pente = vec2(relief(carte + vec2(e, 0.0)) - h0, relief(carte + vec2(0.0, e)) - h0) / e;
            vec3 n = normalize(vec3(q - pente * 0.16, z + 0.02));
            // Phase 0 : pleine lune, éclairée de face ; 4 : nouvelle lune, éclairée de dos.
            vec3 eclairage = vec3(-sin(Phase), 0.0, cos(Phase));
            float clair = smoothstep(-0.02, 0.30, dot(n, eclairage)) * smoothstep(-0.10, 0.14, dot(vec3(q, z), eclairage)) * (0.72 + 0.28 * max(0.0, dot(n, eclairage)));
            vec3 pierre = sol(q) * teinte * (clair * 1.25 + 0.016);
            fond = mix(fond, pierre * soir, smoothstep(1.0 + pixel / RL, 1.0 - pixel / RL, bord));
        }
        float halo = max(0.0, bord - 1.0);
        fond += teinte * Lune * soir * smoothstep(-0.08, 0.0, lune.y) * (0.16 * exp(-halo * 1.1) + 0.05 * exp(-halo * 0.22));
    }

    if (Soleil.y > -0.12) {
        float ms = dot(r, Soleil);
        // Près de l'horizon l'air l'aplatit.
        vec3 v = r - Soleil;
        float bas = smoothstep(0.20, 0.0, Soleil.y);
        v.y *= 1.0 + 0.22 * bas;
        float rs = length(v) / (0.021 + 0.010 * bas);
        vec3 teinte = filtre(Soleil.y) * smoothstep(-0.12, -0.02, Soleil.y);
        if (ms > 0.0) {
            float creux = sqrt(max(0.0, 1.0 - rs * rs));
            float bordure = smoothstep(1.03, 0.96, rs);
            teinte *= 1.0 - 0.97 * couvert;
            fond += teinte * mix(vec3(1.0, 0.82, 0.62), vec3(1.0), creux) * bordure * mix(60.0, 9.0, bas) * smoothstep(-0.004, 0.004, r.y);
            float f = max(0.0, rs - 1.0);
            fond += teinte * (1.5 * exp(-f * 1.1) + 0.40 * exp(-f * 0.22) + 0.10 * exp(-f * 0.055)) * smoothstep(-0.05, 0.01, r.y);
        }
    }

    if (r.y < 0.0) {
        // Du haut de la montagne, une mer de nuages.
        vec3 astre = Soleil.y > -0.10 ? Soleil : -Soleil;
        vec3 direct = Soleil.y > -0.10 ? filtre(Soleil.y) * smoothstep(-0.10, 0.06, Soleil.y) * 0.9 : filtre(-Soleil.y) * vec3(0.55, 0.65, 0.85) * 0.12 * Lune;
        direct *= 1.0 - 0.9 * smoothstep(0.55, 0.95, Nuages);
        vec2 p = r.xz / (0.05 - r.y) * 0.75 + Secondes * vec2(0.004, 0.002);
        float n = n2(p) * 0.5 + n2(p * 2.3 + 7.0) * 0.28 + n2(p * 5.1) * 0.15 + n2(p * 11.0) * 0.07;
        vec2 b = p + normalize(astre.xz + 1e-3) * 0.22;
        float n1 = n2(b) * 0.5 + n2(b * 2.3 + 7.0) * 0.28 + n2(b * 5.1) * 0.15 + n2(b * 11.0) * 0.07;
        float relief_ = clamp(0.5 + (n - n1) * 2.6, 0.0, 1.0);
        vec3 zenith = textureLod(Ciel, vec2(0.5, 0.8), 0.0).rgb;
        vec3 mer = zenith * (0.45 + 0.9 * n) + direct * relief_ * (0.35 + 0.65 * max(0.0, astre.y));
        l = mix(l, mer, smoothstep(0.015, 0.22, -r.y) * 0.85);
    }

    vec3 c = (l + fond) * voiles.a + voiles.rgb;
    // Un nuage devant le soleil s'illumine au lieu de le couper net.
    c = 1.0 - exp(-c * 1.25);
    c = pow(c, vec3(1.0 / 1.35));
    float g = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    fragColor = vec4(c + (g - 0.5) / 255.0, Force);
}
