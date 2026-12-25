// Interroge corps.frag : node evaluer.js qui variante. Une requête JSON par ligne sur l'entrée, une réponse par ligne ; les tableaux passent par des fichiers.
const { chromium } = require('playwright');
const fs = require('fs');
const [qui, variante] = process.argv.slice(2);
(async () => {
    const nav = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] });
    const page = await nav.newPage();
    const tete = fs.readFileSync(__dirname + '/../visages/visage.frag', 'utf8').split('vec3 rayon(vec2 f)')[0];
    const src = (tete + fs.readFileSync(__dirname + '/corps.frag', 'utf8')).replace('precision highp float;', `precision highp float;\nprecision highp int;\n#define CORPS\n#define QUI ${qui}\n#define VARIANTE ${variante}`);
    await page.evaluate(src => {
        const c = document.createElement('canvas'), g = c.getContext('webgl2');
        if (!g.getExtension('EXT_color_buffer_float')) throw new Error('textures flottantes absentes');
        const prog = g.createProgram();
        for (const [t, s] of [[g.VERTEX_SHADER, '#version 300 es\nvoid main(){vec2 p=vec2(gl_VertexID&1,gl_VertexID>>1)*4.-1.;gl_Position=vec4(p,0,1);}'], [g.FRAGMENT_SHADER, src]]) {
            const o = g.createShader(t); g.shaderSource(o, s); g.compileShader(o);
            if (!g.getShaderParameter(o, g.COMPILE_STATUS)) throw new Error(g.getShaderInfoLog(o));
            g.attachShader(prog, o);
        }
        g.linkProgram(prog); if (!g.getProgramParameter(prog, g.LINK_STATUS)) throw new Error(g.getProgramInfoLog(prog));
        g.useProgram(prog);
        const u = n => g.getUniformLocation(prog, n), L = 256;
        const texture = () => { const t = g.createTexture(); g.bindTexture(g.TEXTURE_2D, t); g.texParameteri(g.TEXTURE_2D, g.TEXTURE_MIN_FILTER, g.NEAREST); g.texParameteri(g.TEXTURE_2D, g.TEXTURE_MAG_FILTER, g.NEAREST); g.texImage2D(g.TEXTURE_2D, 0, g.RGBA32F, L, L, 0, g.RGBA, g.FLOAT, null); return t; };
        const but = texture(), P = texture(), N = texture(), fb = g.createFramebuffer();
        g.bindFramebuffer(g.FRAMEBUFFER, fb); g.framebufferTexture2D(g.FRAMEBUFFER, g.COLOR_ATTACHMENT0, g.TEXTURE_2D, but, 0);
        g.uniform1i(u('points'), 0); g.uniform1i(u('normales'), 1); g.uniform1f(u('ouvre'), .5); g.uniform2f(u('regard'), 0, 0); g.uniform2f(u('taille'), L, L);
        const coder = f => { const b = new Uint8Array(f.buffer); let s = ''; for (let i = 0; i < b.length; i += 30000) s += String.fromCharCode.apply(null, b.subarray(i, i + 30000)); return btoa(s); };
        const lire = h => { const o = new Float32Array(L * h * 4); g.readPixels(0, 0, L, h, g.RGBA, g.FLOAT, o); return o; };
        window.bloc = (x, y, z, m, n) => {
            g.uniform1i(u('mode'), 0); g.uniform3f(u('origine'), x, y, z); g.uniform1f(u('maille'), m); g.uniform1i(u('cote'), n);
            const h = Math.ceil(n * n * n / L); g.viewport(0, 0, L, h); g.drawArrays(g.TRIANGLES, 0, 3);
            const o = lire(h), r = new Float32Array(n * n * n); for (let i = 0; i < r.length; i++) r[i] = o[i * 4]; return coder(r);
        };
        window.points = (mode, p, n) => {
            const dec = s => { const b = atob(s), a = new Uint8Array(L * L * 16); for (let i = 0; i < b.length; i++) a[i] = b.charCodeAt(i); return new Float32Array(a.buffer); };
            g.uniform1i(u('mode'), mode); const a = dec(p);
            [[P, a], [N, n ? dec(n) : null]].forEach(([t, d], i) => { g.activeTexture(g.TEXTURE0 + i); g.bindTexture(g.TEXTURE_2D, t); if (d) g.texSubImage2D(g.TEXTURE_2D, 0, 0, 0, L, L, g.RGBA, g.FLOAT, d); });
            g.viewport(0, 0, L, L); g.drawArrays(g.TRIANGLES, 0, 3); return coder(lire(L));
        };
    }, src);
    console.log('pret');
    for await (const ligne of require('readline').createInterface({ input: process.stdin })) {
        const r = JSON.parse(ligne), morceaux = [];
        if (r.blocs) for (const [x, y, z] of r.blocs) morceaux.push(Buffer.from(await page.evaluate(a => bloc(...a), [x, y, z, r.maille, r.cote]), 'base64'));
        else {
            const p = fs.readFileSync(r.points), n = r.normales && fs.readFileSync(r.normales), T = 256 * 256 * 16;
            for (let i = 0; i < p.length; i += T) morceaux.push(Buffer.from(await page.evaluate(a => points(...a), [r.mode, p.subarray(i, i + T).toString('base64'), n && n.subarray(i, i + T).toString('base64')]), 'base64').subarray(0, Math.min(T, p.length - i)));
        }
        fs.writeFileSync(r.sortie, Buffer.concat(morceaux)); console.log('ok');
    }
    await nav.close();
})().catch(e => { console.log('ERREUR ' + e.message); process.exit(1); });
