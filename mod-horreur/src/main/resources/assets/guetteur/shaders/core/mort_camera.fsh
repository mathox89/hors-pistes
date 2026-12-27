#version 150

// Une vieille cassette : la caméra tombe, la bande se froisse, il ne reste que de la neige. Et lui, un instant.
// La clarté change en douceur : pas d'éclairs, dangereux pour les yeux sensibles.

uniform sampler2D Image;
uniform sampler2D Visage;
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

vec3 monde(vec2 q, float ecart) {
    return vec3(texture(Image, q + vec2(ecart, 0.0)).r, texture(Image, q).g, texture(Image, q - vec2(ecart, 0.0)).b);
}

void main() {
    float image = floor(Temps * 25.0);
    // Verre bombé du téléviseur.
    vec2 v = uv * 2.0 - 1.0;
    vec2 q = v * (1.0 + 0.045 * dot(v, v)) * 0.5 + 0.5;
    float hors = smoothstep(0.0, 0.012, min(min(q.x, 1.0 - q.x), min(q.y, 1.0 - q.y)));
    float mal = smoothstep(0.0, 1.5, Temps);                       // la bande souffre
    float neige = smoothstep(1.25, 1.75, Temps);                   // plus de signal
    float fin = smoothstep(2.9, 3.3, Temps);
    float ligne = floor(q.y * 270.0);
    float bande = smoothstep(0.10, 0.0, abs(fract(q.y + Temps * 0.23) - 0.5));
    float pli = (h1(vec2(ligne, image)) - 0.5) * 0.010 * mal + bande * (n2(vec2(ligne * 0.35, image)) - 0.5) * 0.16 * mal;
    pli += smoothstep(0.10, 0.0, q.y) * (n2(vec2(ligne * 0.2, image * 0.7)) - 0.35) * 0.12;
    // La caméra bascule en tombant.
    float a = -0.50 * smoothstep(0.1, 0.9, Temps) + 0.05 * exp(-3.0 * max(0.0, Temps - 0.9)) * sin(max(0.0, Temps - 0.9) * 22.0);
    vec2 p = (q - 0.5) * vec2(Format, 1.0);
    p = mat2(cos(a), sin(a), -sin(a), cos(a)) * p * (1.0 - 0.22 * smoothstep(0.1, 0.9, Temps));
    vec3 c = monde(p / vec2(Format, 1.0) + 0.5 + vec2(pli, -0.05 * smoothstep(0.1, 0.9, Temps)), 0.0035 + 0.006 * mal);
    float gris = dot(c, vec3(0.3, 0.59, 0.11));
    c = mix(vec3(gris), c, 0.55) * vec3(0.92, 1.03, 0.97) * 0.95 + 0.02;

    float grain = h1(vec2(floor(q.x * 480.0), ligne) + image * vec2(17.0, 31.0));
    float gros = n2(vec2(q.x * 60.0 + image * 7.0, ligne * 0.5 + image * 13.0));
    vec3 brouille = vec3(pow(grain, 1.6) * 0.42 + gros * 0.10) * vec3(0.92, 0.97, 1.05);
    // Son visage dans la neige, tout près de l'objectif.
    float la = smoothstep(1.7, 2.05, Temps) * smoothstep(3.0, 2.75, Temps);
    vec2 s = vec2((q.x - 0.5) * Format, 0.5 - q.y) / (1.15 + 0.35 * (Temps - 1.7)) + 0.5;
    s.x += pli * 2.0 + (h1(vec2(floor(q.y * 24.0), image)) - 0.5) * 0.03;
    vec3 lui = clamp(s, 0.0, 1.0) == s ? texture(Visage, s).rgb : vec3(0.0);
    float clair = dot(lui, vec3(0.45, 0.4, 0.15));
    brouille = mix(brouille, brouille * 0.30 + vec3(clair) * vec3(0.95, 1.0, 1.02) * (0.75 + 0.35 * grain), la * 0.92);
    c = mix(c, brouille, neige);
    // Ensuite, presque rien.
    vec3 vide = vec3(0.020, 0.024, 0.040) + vec3(0.075) * pow(grain, 5.0) + vec3(0.05) * gros * bande;
    c = mix(c, vide, fin);

    c += vec3(0.30) * step(0.985, h1(vec2(floor(q.x * 40.0), ligne + image * 7.0))) * mal * (1.0 - fin * 0.75) * bande;
    c *= 0.84 + 0.16 * sin(q.y * 270.0 * 6.2832);
    c *= 1.0 - 0.42 * dot(v * 0.72, v * 0.72);
    fragColor = vec4(max(c, 0.0) * hors, 1.0);
}
