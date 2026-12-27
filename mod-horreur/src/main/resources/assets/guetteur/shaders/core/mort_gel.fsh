#version 150

// Le givre part des bords et gagne le centre ; derrière, le monde se brouille et perd ses couleurs.
// Givre : épaisseur (r), moment où il arrive (g), relief (b).

uniform sampler2D Image;
uniform sampler2D Givre;
uniform float Temps;
uniform float Format;

in vec2 uv;
out vec4 fragColor;

float h1(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float n2(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(h1(i), h1(i + vec2(1.0, 0.0)), f.x), mix(h1(i + vec2(0.0, 1.0)), h1(i + vec2(1.0)), f.x), f.y);
}

float nuage(vec2 p) {
    return n2(p) * 0.5 + n2(p * 2.1 + 3.0) * 0.27 + n2(p * 4.3 + 7.0) * 0.15 + n2(p * 8.7) * 0.08;
}

void main() {
    vec2 q = vec2(uv.x, 1.0 - uv.y);
    vec3 g = texture(Givre, q).rgb;
    float front = 1.12 * (1.0 - pow(1.0 - clamp((Temps - 0.2) / 6.5, 0.0, 1.0), 2.2));
    float pris = smoothstep(g.g - 0.02, g.g + 0.10, front);
    float glace = g.r * pris;
    vec2 e = 1.5 / vec2(textureSize(Givre, 0));
    vec2 pente = vec2(texture(Givre, q + vec2(e.x, 0.0)).b - texture(Givre, q - vec2(e.x, 0.0)).b,
                      texture(Givre, q - vec2(0.0, e.y)).b - texture(Givre, q + vec2(0.0, e.y)).b);
    vec2 vers = uv + pente * 0.030 * pris;
    // Flou : la vue se trouble avec le froid, bien plus sous la glace.
    float rayon = 0.004 * smoothstep(0.5, 4.0, Temps) + 0.014 * pris;
    float tour = h1(gl_FragCoord.xy) * 6.2832;
    vec3 c = vec3(0.0);
    for (int i = 0; i < 14; i++) {
        float r = sqrt((float(i) + 0.5) / 14.0), a = float(i) * 2.39996 + tour;
        c += texture(Image, vers + vec2(cos(a) / Format, sin(a)) * r * rayon).rgb;
    }
    c /= 14.0;
    float froid = smoothstep(0.0, 3.5, Temps);
    c = mix(c, vec3(dot(c, vec3(0.3, 0.55, 0.15))) * vec3(0.62, 0.80, 1.05), 0.88 * froid);
    c *= 1.0 - 0.45 * froid;
    // Trois respirations, de plus en plus faibles. Il n'y en a pas de quatrième.
    float buee = 0.0;
    for (int i = 0; i < 3; i++) {
        float t = Temps - 0.3 - float(i) * (1.25 + 0.25 * float(i));
        buee += smoothstep(0.0, 0.45, t) * smoothstep(1.5, 0.4, t) * (1.0 - 0.28 * float(i));
    }
    vec2 b = (uv - vec2(0.5, 0.16)) * vec2(Format, 1.0);
    c += vec3(0.42, 0.50, 0.58) * buee * smoothstep(0.62, 0.0, length(b)) * (0.45 + 0.75 * nuage(uv * vec2(Format, 1.0) * 3.0 + vec2(0.0, -Temps * 0.25)));
    // La glace accroche une lumière qui vient d'en haut à gauche.
    float jour = clamp(0.62 + dot(pente, vec2(-2.2, 2.6)), 0.0, 1.6);
    float bord = smoothstep(0.35, 1.0, length((uv - 0.5) * vec2(1.15, 1.0)) * 1.55);
    vec3 blanc = mix(vec3(0.24, 0.36, 0.50), vec3(0.80, 0.92, 1.0), clamp(jour * (0.10 + 1.15 * g.r * g.r), 0.0, 1.0));
    c = mix(c, blanc * (0.55 + 0.45 * bord), clamp(glace * (0.55 + 0.45 * bord), 0.0, 0.96));
    float eclat = step(0.9965, h1(floor(gl_FragCoord.xy / 2.0))) * smoothstep(0.55, 0.9, g.r) * pris;
    c += eclat * (0.4 + 0.6 * sin(Temps * 2.0 + h1(floor(gl_FragCoord.xy / 2.0) + 9.0) * 90.0)) * 0.55;
    // Le milieu s'assombrit : c'est là qu'on lit.
    c *= 1.0 - 0.50 * smoothstep(1.6, 4.0, Temps) * smoothstep(0.62, 0.10, length((uv - vec2(0.5, 0.45)) * vec2(1.0, 1.35)));
    c *= 1.0 - 0.25 * smoothstep(5.0, 12.0, Temps);
    fragColor = vec4(c + (h1(gl_FragCoord.xy + 5.0) - 0.5) / 128.0, 1.0);
}
