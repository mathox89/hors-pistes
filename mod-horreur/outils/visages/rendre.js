// Rend un visage : node rendre.js sortie.png qui largeur hauteur aa ouvre lacet tangage roulis pres rx ry
const { chromium } = require('playwright');
const fs = require('fs');
const [sortie, qui, l, h, aa, ...u] = process.argv.slice(2);
(async () => {
    const nav = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] });
    const page = await nav.newPage();
    page.on('console', m => console.log(m.text()));
    const src = fs.readFileSync(__dirname + '/visage.frag', 'utf8').replace('precision highp float;', `precision highp float;\n#define QUI ${qui}\n#define AA ${aa}`);
    await page.evaluate(([src, l, h, u]) => {
        const T = 64, c = document.createElement('canvas'); c.width = c.height = T;
        const g = c.getContext('webgl2', { preserveDrawingBuffer: true });
        const prog = g.createProgram();
        for (const [t, s] of [[g.VERTEX_SHADER, '#version 300 es\nvoid main(){vec2 p=vec2(gl_VertexID&1,gl_VertexID>>1)*4.-1.;gl_Position=vec4(p,0,1);}'], [g.FRAGMENT_SHADER, src]]) {
            const o = g.createShader(t); g.shaderSource(o, s); g.compileShader(o);
            if (!g.getShaderParameter(o, g.COMPILE_STATUS)) throw new Error(g.getShaderInfoLog(o));
            g.attachShader(prog, o);
        }
        g.linkProgram(prog); if (!g.getProgramParameter(prog, g.LINK_STATUS)) throw new Error(g.getProgramInfoLog(prog));
        g.useProgram(prog);
        const lieu = n => g.getUniformLocation(prog, n);
        g.uniform2f(lieu('taille'), l, h); g.uniform1f(lieu('ouvre'), u[0]); g.uniform3f(lieu('pose'), u[1], u[2], u[3]); g.uniform1f(lieu('pres'), u[4]); g.uniform2f(lieu('regard'), u[5], u[6]);
        window.tout = new Uint8Array(l * h * 3);
        window.carreau = (x, y) => {
            g.uniform2f(lieu('coin'), x, y); g.drawArrays(g.TRIANGLES, 0, 3);
            const b = new Uint8Array(T * T * 4); g.readPixels(0, 0, T, T, g.RGBA, g.UNSIGNED_BYTE, b);
            for (let j = 0; j < T && y + j < h; j++) for (let i = 0; i < T && x + i < l; i++) for (let k = 0; k < 3; k++) tout[((h - 1 - y - j) * l + x + i) * 3 + k] = b[(j * T + i) * 4 + k];
        };
        window.lire = () => { let s = ''; for (let i = 0; i < tout.length; i += 30000) s += String.fromCharCode.apply(null, tout.subarray(i, i + 30000)); return btoa(s); };
    }, [src, +l, +h, u.map(Number)]);
    for (let y = 0; y < h; y += 64) for (let x = 0; x < l; x += 64) await page.evaluate(([x, y]) => carreau(x, y), [x, y]);
    const brut = Buffer.from(await page.evaluate(() => lire()), 'base64');
    require('child_process').execFileSync('ffmpeg', ['-loglevel', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', `${l}x${h}`, '-i', '-', sortie], { input: brut });
    await nav.close();
})();
