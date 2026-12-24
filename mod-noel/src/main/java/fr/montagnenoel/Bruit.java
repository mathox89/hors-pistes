package fr.montagnenoel;

/** Bruit de Perlin sans état, donc utilisable depuis plusieurs fils à la fois. */
final class Bruit {
    private Bruit() {
    }

    static int hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1440662683;
        h = (h ^ (h >>> 13)) * 1274126177;
        h = (h ^ (h >>> 15)) * 0x5bd1e995;
        return h ^ (h >>> 16);
    }

    /** Valeur aléatoire fixe dans [0, 1[ pour ces coordonnées. */
    static double alea(int x, int y, int z) {
        return (hash(x, y, z) >>> 8) / (double) (1 << 24);
    }

    private static double lisser(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static double grad2(int graine, int x, int z, double dx, double dz) {
        int h = hash(x, graine, z) & 7;
        double u = h < 4 ? dx : dz;
        double v = h < 4 ? dz : dx;
        return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v * 0.5 : -v * 0.5);
    }

    /** Bruit 2D, environ dans [-1, 1]. */
    static double b2(int graine, double x, double z) {
        int xi = (int) Math.floor(x);
        int zi = (int) Math.floor(z);
        double fx = x - xi;
        double fz = z - zi;
        double u = lisser(fx);
        double v = lisser(fz);
        double a = grad2(graine, xi, zi, fx, fz);
        double b = grad2(graine, xi + 1, zi, fx - 1, fz);
        double c = grad2(graine, xi, zi + 1, fx, fz - 1);
        double d = grad2(graine, xi + 1, zi + 1, fx - 1, fz - 1);
        return 1.35 * (a + u * (b - a) + v * (c + u * (d - c) - a - u * (b - a)));
    }

    private static double grad3(int h, double x, double y, double z) {
        h &= 15;
        double u = h < 8 ? x : y;
        double v = h < 4 ? y : h == 12 || h == 14 ? x : z;
        return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
    }

    static double b3(int graine, double x, double y, double z) {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        int zi = (int) Math.floor(z);
        double fx = x - xi;
        double fy = y - yi;
        double fz = z - zi;
        double u = lisser(fx);
        double v = lisser(fy);
        double w = lisser(fz);
        double[] c = new double[2];
        for (int k = 0; k < 2; k++) {
            double a = grad3(hash(xi, yi + graine * 57, zi + k), fx, fy, fz - k);
            double b = grad3(hash(xi + 1, yi + graine * 57, zi + k), fx - 1, fy, fz - k);
            double d = grad3(hash(xi, yi + 1 + graine * 57, zi + k), fx, fy - 1, fz - k);
            double e = grad3(hash(xi + 1, yi + 1 + graine * 57, zi + k), fx - 1, fy - 1, fz - k);
            c[k] = a + u * (b - a) + v * (d + u * (e - d) - a - u * (b - a));
        }
        return c[0] + w * (c[1] - c[0]);
    }

    static double fractal(int graine, double x, double z, int octaves) {
        double somme = 0;
        double amplitude = 0.5;
        for (int i = 0; i < octaves; i++) {
            somme += amplitude * b2(graine + i, x, z);
            x = x * 2.03 + 17.3;
            z = z * 2.03 - 9.1;
            amplitude *= 0.5;
        }
        return somme;
    }

    /** Fractale en crêtes : arêtes vives et vallons, comme un massif érodé. Dans [0, 1] environ. */
    static double cretes(int graine, double x, double z, int octaves) {
        double somme = 0;
        double amplitude = 0.55;
        double poids = 1;
        for (int i = 0; i < octaves; i++) {
            double n = 1 - Math.abs(b2(graine + i, x, z));
            n *= n * poids;
            somme += n * amplitude;
            poids = Math.min(1, n * 1.6);
            // Rotation entre octaves pour casser les alignements sur la grille.
            double nx = (x * 0.8 - z * 0.6) * 2.07 + 5.2;
            z = (x * 0.6 + z * 0.8) * 2.07 - 3.7;
            x = nx;
            amplitude *= 0.47;
        }
        return somme;
    }

    static double rampe(double bas, double haut, double v) {
        double t = Math.max(0, Math.min(1, (v - bas) / (haut - bas)));
        return t * t * (3 - 2 * t);
    }
}
