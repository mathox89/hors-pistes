#version 150

// L'assassin dans le noir : ses yeux d'abord, puis ce qu'une lueur mourante laisse voir de lui.

uniform sampler2D Ferme;
uniform sampler2D Ouvert;
uniform float Temps;
uniform float Format;
uniform float Ax, Ay, Bx, By;    // ses yeux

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
    vec2 p = vec2((uv.x - 0.735) * Format, 0.5 - uv.y);
    float taille = 1.12 + 0.05 * smoothstep(0.0, 14.0, Temps) + 0.006 * sin(Temps * 1.5);
    vec2 q = p / taille + vec2(0.485, 0.47);
    q += vec2(sin(Temps * 0.7), cos(Temps * 0.53)) * 0.002;
    vec2 cadre = smoothstep(vec2(0.0), vec2(0.06), q) * smoothstep(vec2(1.0), vec2(0.94), q);
    float bouche = smoothstep(5.5, 8.5, Temps);
    vec3 c = mix(texture(Ferme, q).rgb, texture(Ouvert, q).rgb, bouche) * cadre.x * cadre.y;
    // Les yeux de l'image ouverte ne sont pas à la même place : ils glissent avec le fondu.
    float da = length((q - vec2(Ax, Ay)) * vec2(1.0, 1.25)), db = length((q - vec2(Bx, By)) * vec2(1.0, 1.25));
    float pres = min(da, db);
    float ouvre = smoothstep(0.35, 0.75, Temps) * (1.0 - smoothstep(0.0, 0.05, 0.05 - abs(Temps - 1.35)) * 0.95);
    float yeux = smoothstep(0.075, 0.02, pres) * ouvre;
    // Une lumière basse, qui vient d'en dessous et vacille.
    float feu = 0.86 + 0.14 * n2(vec2(Temps * 5.0, 1.0));
    float lampe = smoothstep(1.6, 4.5, Temps) * feu * mix(0.55, 1.05, smoothstep(0.2, 0.95, q.y)) * (1.0 - 0.45 * smoothstep(0.52, 0.75, q.x));
    vec3 vu = pow(c, vec3(1.25)) * lampe * vec3(0.95, 0.80, 0.72) + pow(c, vec3(1.5)) * yeux * 1.6;
    // Son souffle devant lui, et le noir qui bouge.
    float air = nuage(vec2(uv.x * Format * 2.2 - Temps * 0.05, uv.y * 2.2 - Temps * 0.09));
    float souffle = smoothstep(0.42, 0.85, air) * exp(-3.0 * length(p - vec2(-0.12, 0.30))) * (0.5 + 0.5 * sin(Temps * 1.5));
    vu += vec3(0.10, 0.11, 0.13) * souffle * lampe + vec3(0.020, 0.012, 0.012) * air * smoothstep(0.5, 3.0, Temps);
    vu *= smoothstep(-0.02, 0.30, uv.x * 0.6 + 0.02) * 0.4 + 0.6;
    vu += (h1(gl_FragCoord.xy + fract(Temps) * 91.0) - 0.5) * 0.022;
    fragColor = vec4(max(vu, 0.0), 1.0);
}
