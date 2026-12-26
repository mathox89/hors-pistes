#version 150

// Image finale : les lampes modèlent les surfaces, puis la brume se pose par-dessus.

#define LUMIERES 24

uniform sampler2D Profondeur;
uniform sampler2D Image;
uniform sampler2D Bruit;     // ici, la brume en demi-résolution
uniform mat4 VersMonde;
uniform vec3 Regard;
uniform vec3 Torche;
uniform float ForceTorche;
uniform float Force;
uniform vec4 Lampes[LUMIERES];
uniform vec3 Couleurs[LUMIERES];

in vec2 uv;
out vec4 fragColor;

vec3 lieu(vec2 q) {
    vec4 h = VersMonde * vec4(vec3(q, textureLod(Profondeur, q, 0.0).r) * 2.0 - 1.0, 1.0);
    return h.xyz / h.w;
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
    if (z < 1.0 && loin < 72.0) {
        vec2 e = 1.0 / vec2(textureSize(Profondeur, 0));
        vec3 dx = proche(lieu(uv + vec2(e.x, 0.0)) - p, p - lieu(uv - vec2(e.x, 0.0)));
        vec3 dy = proche(lieu(uv + vec2(0.0, e.y)) - p, p - lieu(uv - vec2(0.0, e.y)));
        vec3 n = normalize(cross(dx, dy));
        n *= dot(n, p) > 0.0 ? -1.0 : 1.0;
        vec3 recu = vec3(0.0);
        for (int i = 0; i < LUMIERES; i++) {
            vec4 l = Lampes[i];
            vec3 v = l.xyz - p;
            float d2 = dot(v, v);
            if (l.w <= 0.0 || d2 > 144.0) {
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
        // La lumière du jeu est plate : un peu moins d'elle, beaucoup plus de relief près des lampes.
        c = base * (0.86 + recu * 1.15);
    }

    // Agrandissement de la brume sans qu'elle bave autour des silhouettes.
    vec2 pas = 1.0 / vec2(textureSize(Bruit, 0));
    vec4 brume = vec4(0.0);
    float total = 0.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 q = uv + vec2(x, y) * pas;
            float ecart = abs(length(lieu(q)) - loin) / (0.25 + 0.04 * loin);
            float poids = (z >= 1.0 ? 1.0 : exp(-ecart * ecart)) + 1e-4;
            brume += texture(Bruit, q) * poids;
            total += poids;
        }
    }
    brume /= total;
    // Une ampoule perce la brume bien plus loin que ce qu'elle éclaire.
    float ampoule = smoothstep(0.55, 0.9, base.r) * smoothstep(0.18, 0.4, base.r - base.b);
    c = c * mix(brume.a, sqrt(brume.a), ampoule) + brume.rgb;

    // Les hautes lumières s'arrondissent au lieu de brûler ; un grain invisible évite les bandes dans le noir.
    c = mix(c, 0.7 + 0.3 * (1.0 - exp(-(c - 0.7) / 0.3)), step(0.7, c));
    float g = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    fragColor = vec4(mix(base, c, Force) + (g - 0.5) / 255.0, 1.0);
}
