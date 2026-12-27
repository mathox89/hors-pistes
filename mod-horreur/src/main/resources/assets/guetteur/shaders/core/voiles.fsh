#version 150

// Ce qui flotte dans le ciel, en demi-résolution : aurores boréales, puis nuages devant. a = ce qu'ils laissent passer.

uniform sampler2D Bruit;
uniform sampler2D Ciel;
uniform sampler2D Profondeur;
uniform mat4 VersMonde;
uniform vec3 Soleil;
uniform float Lune;
uniform float Nuages;
uniform float Aurore;
uniform float Eclair;
uniform float Secondes;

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

float hasard() {
    return fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
}

vec3 air(vec3 r) {
    float cote = Soleil.x >= 0.0 ? 1.0 : -1.0;
    float a = acos(clamp(r.x * cote / max(1e-4, length(r.xz)), -1.0, 1.0)) / 3.14159265;
    return textureLod(Ciel, vec2(a, sqrt(clamp(r.y, 0.0, 1.0))), 0.0).rgb;
}

// Lumière d'un astre après sa traversée de l'air : blanche en haut, orange puis rouge à l'horizon.
vec3 filtre(float y) {
    float masse = 1.0 / (max(y, 0.0) + 0.045);
    return exp(-vec3(0.040, 0.135, 0.27) * masse) * smoothstep(-0.12, 0.02, y);
}

// Un long rideau qui ondule : une ligne de crête du bruit, tordue par un autre.
vec2 rideau(vec2 p) {
    float t = Secondes * 0.028;
    vec2 q = p * 0.42;
    q += (vec2(n2(p * 0.55 + t * 1.3), n2(p * 0.55 + 41.0 - t)) - 0.5) * 1.5;
    q += (vec2(n2(p * 1.9 - t * 3.1), n2(p * 1.9 + 23.0 + t * 2.7)) - 0.5) * 0.34;
    float crete = abs(n2(vec2(q.x * 0.45 + 7.0, q.y * 1.25 + t)) - 0.5);
    float trait = exp(-crete * 22.0) + 0.35 * exp(-crete * 7.0);
    // Les rayons verticaux glissent le long du rideau.
    float raies = 0.45 + 0.9 * n2(vec2(q.x * 9.0 + t * 9.0, q.y * 2.0)) * n2(vec2(q.x * 23.0 - t * 13.0, 5.0)) * 2.0;
    float zones = mix(0.38, 1.0, smoothstep(0.22, 0.58, n2(p * 0.23 + vec2(t * 0.5, 11.0))));
    return vec2(trait * zones, raies);
}

vec3 aurores(vec3 r) {
    if (Aurore <= 0.0 || r.y < 0.03) {
        return vec3(0.0);
    }
    vec3 somme = vec3(0.0);
    float g = hasard();
    for (int i = 0; i < 34; i++) {
        float h = (float(i) + g) / 34.0;
        h *= h;
        vec2 p = r.xz * (1.0 + h * 1.5) / (r.y + 0.10);
        vec2 v = rideau(p);
        float force = v.x * mix(1.0, v.y, smoothstep(0.0, 0.25, h)) * smoothstep(0.0, 0.025, h) * exp(-h * 3.1);
        vec3 teinte = mix(vec3(0.10, 1.0, 0.42), vec3(0.08, 0.72, 0.70), smoothstep(0.08, 0.35, h));
        teinte = mix(teinte, vec3(0.55, 0.16, 0.85), smoothstep(0.28, 0.75, h));
        teinte += vec3(0.75, 0.05, 0.35) * smoothstep(0.035, 0.0, h);
        somme += teinte * force * (0.02 + 2.0 * sqrt(h)) / 34.0;
    }
    return somme * Aurore * 4.2 * smoothstep(0.03, 0.22, r.y);
}

float masse(vec3 p, float h) {
    vec3 q = vec3(p.xz * 0.9 + Secondes * vec2(0.010, 0.004), h * 1.6);
    float n = n3(q) * 0.52 + n3(q * 2.1 + 9.0) * 0.27 + n3(q * 4.4 + 21.0) * 0.14 + n3(q * 9.3) * 0.07;
    float seuil = mix(0.72, 0.16, Nuages);
    float forme = smoothstep(0.0, 0.18, h) * smoothstep(1.0, 0.45, h);
    return smoothstep(seuil, seuil + 0.22, n * (0.72 + 0.28 * forme)) * forme;
}

// Derrière un mur ou une montagne, inutile de calculer des nuages.
bool cache() {
    vec2 e = 0.75 / vec2(textureSize(Profondeur, 0)) * max(1.0, fwidth(uv.x) * float(textureSize(Profondeur, 0).x));
    float z = textureLod(Profondeur, uv, 0.0).r;
    z = max(z, max(textureLod(Profondeur, uv + e, 0.0).r, textureLod(Profondeur, uv - e, 0.0).r));
    e.x = -e.x;
    z = max(z, max(textureLod(Profondeur, uv + e, 0.0).r, textureLod(Profondeur, uv - e, 0.0).r));
    return z < 1.0;
}

void main() {
    if (cache()) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    vec4 h4 = VersMonde * vec4(uv * 2.0 - 1.0, 1.0, 1.0);
    vec3 r = normalize(h4.xyz / h4.w);
    vec3 lueur = aurores(r);
    float reste = 1.0;
    if (r.y > 0.012) {
        vec3 astre = Soleil.y > -0.10 ? Soleil : -Soleil;
        vec3 direct = Soleil.y > -0.10 ? filtre(Soleil.y) * 2.6 : filtre(-Soleil.y) * vec3(0.55, 0.65, 0.85) * 0.075 * Lune;
        direct *= 1.0 - 0.82 * smoothstep(0.55, 1.0, Nuages);
        vec3 ombre = air(vec3(0.02, 0.9, 0.42)) * 0.75 + air(normalize(vec3(r.x, 0.12, r.z))) * 0.35 + vec3(0.004, 0.005, 0.007);
        ombre += vec3(0.02, 0.12, 0.06) * Aurore * 0.35;
        // Un ciel couvert est gris : le bleu s'y perd.
        ombre = mix(ombre, vec3(dot(ombre, vec3(0.3, 0.5, 0.2))) * vec3(0.86, 0.92, 1.0), smoothstep(0.35, 0.9, Nuages));
        float mu = dot(r, astre);
        float phase = 0.35 + 0.9 * pow(max(0.0, mu), 8.0) + 2.2 * pow(max(0.0, mu), 90.0);
        vec3 eclat = vec3(0.75, 0.80, 1.0) * Eclair * (0.4 + 1.6 * pow(n2(r.xz * 3.0 + floor(Secondes * 0.4) * 7.0), 3.0));

        // Voiles d'altitude, étirés par le vent.
        vec2 c = r.xz / (r.y + 0.12) * 0.8 + Secondes * 0.0012;
        float cirrus = n2(c * vec2(1.1, 4.2) + n2(c * 2.0) * 1.4) * 0.6 + n2(c * vec2(3.7, 13.0) + 3.0) * 0.4;
        cirrus = smoothstep(0.52, 0.95, cirrus) * 0.42 * (1.0 - 0.6 * Nuages) * smoothstep(0.02, 0.2, r.y);
        lueur = lueur * (1.0 - cirrus * 0.4) + (direct * (0.18 + 0.5 * phase) + ombre * 0.6) * cirrus;
        reste *= 1.0 - cirrus * 0.75;

        vec3 corps = vec3(0.0);
        float passe = 1.0;
        float g = hasard();
        for (int i = 0; i < 12 && passe > 0.03; i++) {
            float h = (float(i) + g) / 12.0;
            vec3 p = r * (1.0 + h * 0.38) / (r.y + 0.05) * 1.25;
            float d = masse(p, h);
            if (d <= 0.0) {
                continue;
            }
            float devant = masse(p + astre * 0.10, h + astre.y * 0.16) + masse(p + astre * 0.26, h + astre.y * 0.40);
            float clair = exp(-devant * 1.5) * (0.55 + 0.45 * (1.0 - exp(-d * 4.0)));
            float garde = exp(-d * 0.62 / (0.35 + 0.65 * r.y));
            vec3 teinte = direct * clair * phase + ombre * (0.55 + 0.45 * h) + eclat;
            corps += passe * (1.0 - garde) * teinte;
            passe *= garde;
        }
        // Au loin, les nuages se fondent dans l'air.
        float fond = smoothstep(0.012, 0.16, r.y);
        float opaque = (1.0 - passe) * fond;
        lueur = lueur * (1.0 - opaque) + corps * fond;
        reste *= 1.0 - opaque;
    }
    fragColor = vec4(lueur, reste);
}
