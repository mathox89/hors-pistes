#version 150

// Couleur de l'air dans toutes les directions, calculée comme la vraie : la lumière traverse l'atmosphère, le bleu
// s'y disperse d'abord, l'ozone garde le bleu du crépuscule. Une petite image suffit, tout y est doux.
// En abscisse l'angle avec le soleil (la lune est toujours à l'opposé), en ordonnée la hauteur.

#define PAS 20
#define PAS_LUMIERE 6
#define TERRE 6360.0
#define AIR 6440.0

uniform vec3 Soleil;
uniform float Lune;

in vec2 uv;
out vec4 fragColor;

const vec3 RAYLEIGH = vec3(5.8, 13.5, 33.1) * 1e-3;
const float MIE = 5.0e-3;
const vec3 OZONE = vec3(0.65, 1.88, 0.085) * 1e-3;

float sortie(vec3 p, vec3 d, float rayon) {
    float b = dot(p, d);
    float q = b * b - dot(p, p) + rayon * rayon;
    return q < 0.0 ? -1.0 : -b + sqrt(q);
}

vec3 couches(vec3 p) {
    float h = max(0.0, length(p) - TERRE);
    return vec3(exp(-h / 8.0), exp(-h / 1.2), max(0.0, 1.0 - abs(h - 25.0) / 15.0));
}

vec3 perte(vec3 c) {
    return RAYLEIGH * c.x + MIE * 1.1 * c.y + OZONE * c.z;
}

vec3 disperser(vec3 r, vec3 astre) {
    vec3 p = vec3(0.0, TERRE + 1.0, 0.0);
    float loin = sortie(p, r, AIR);
    float mu = dot(r, astre);
    float pr = 0.0597 * (1.0 + mu * mu);
    float g = 0.78;
    float pm = 0.1194 * (1.0 - g * g) * (1.0 + mu * mu) / ((2.0 + g * g) * pow(1.0 + g * g - 2.0 * g * mu, 1.5));
    vec3 somme = vec3(0.0), chemin = vec3(0.0);
    float avant = 0.0;
    for (int i = 0; i < PAS; i++) {
        float a = (float(i) + 1.0) / float(PAS);
        float t = loin * a * a;
        float dt = t - avant;
        vec3 q = p + r * (avant + dt * 0.5);
        avant = t;
        vec3 c = couches(q);
        chemin += perte(c) * dt;
        float fuite = sortie(q, astre, AIR);
        vec3 vers = vec3(0.0);
        for (int j = 0; j < PAS_LUMIERE; j++) {
            vers += perte(couches(q + astre * fuite * (float(j) + 0.5) / float(PAS_LUMIERE)));
        }
        vers *= fuite / float(PAS_LUMIERE);
        // L'ombre de la Terre monte doucement après le coucher.
        float bas = dot(q, astre);
        float ras = sqrt(max(0.0, dot(q, q) - bas * bas));
        float jour = bas > 0.0 ? 1.0 : smoothstep(TERRE - 6.0, TERRE + 12.0, ras);
        vec3 recu = exp(-chemin - vers) * jour;
        somme += recu * (RAYLEIGH * c.x * (pr + 0.035) + MIE * c.y * (pm + 0.02)) * dt;
    }
    return somme;
}

void main() {
    float a = uv.x * 3.14159265;
    float y = uv.y * uv.y;
    float plat = sqrt(1.0 - y * y);
    float cote = Soleil.x >= 0.0 ? 1.0 : -1.0;
    vec3 r = vec3(cos(a) * plat * cote, y, sin(a) * plat);
    // L'œil s'habitue : le crépuscule paraît bien plus clair qu'il ne l'est, et tire vers le rose.
    float couchant = exp(-Soleil.y * Soleil.y * 40.0);
    vec3 jour = disperser(r, Soleil) * 24.0 * (1.0 + 7.0 * smoothstep(0.03, -0.16, Soleil.y));
    jour = mix(jour, vec3(dot(jour, vec3(0.35, 0.5, 0.15))), 0.22 * couchant) * mix(vec3(1.0), vec3(1.10, 0.84, 1.12), couchant);
    vec3 l = jour + disperser(r, -Soleil) * vec3(0.55, 0.62, 0.8) * 0.16 * Lune;
    // Même sans lune, le ciel n'est jamais tout à fait noir.
    l += vec3(0.0060, 0.0095, 0.0200) * (1.0 + 0.8 * (1.0 - y));
    fragColor = vec4(l, 1.0);
}
