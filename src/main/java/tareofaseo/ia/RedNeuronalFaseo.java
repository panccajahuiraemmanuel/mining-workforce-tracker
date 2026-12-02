package tareofaseo.ia;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Perceptrón multicapa: entradas → capa oculta ReLU → softmax de faseos. Entrenado con Adam, regularización L2
 * y pesos por clase (para que Mov. Tierras no aplaste a los frentes chicos). Versión Java de la clase numpy.
 */
public class RedNeuronalFaseo {

    /** Métrica de una época de entrenamiento. */
    public record Epoca(int numero, double perdida, double precisionValidacion) {
    }

    private final int nIn;
    private final int nOut;
    private final int oculta;
    private final double lr;
    private final double l2;
    private final float[] w1;
    private final float[] b1;
    private final float[] w2;
    private final float[] b2;
    private final float[][] m;
    private final float[][] v;
    private int t;

    public RedNeuronalFaseo(int nIn, int nOut, int oculta, double lr, double l2, long semilla) {
        this.nIn = nIn;
        this.nOut = nOut;
        this.oculta = oculta;
        this.lr = lr;
        this.l2 = l2;
        Random rnd = new Random(semilla);
        w1 = new float[nIn * oculta];
        double s1 = Math.sqrt(2.0 / Math.max(nIn, 1));
        for (int i = 0; i < w1.length; i++) {
            w1[i] = (float) (rnd.nextGaussian() * s1);
        }
        b1 = new float[oculta];
        w2 = new float[oculta * nOut];
        double s2 = Math.sqrt(1.0 / oculta);
        for (int i = 0; i < w2.length; i++) {
            w2[i] = (float) (rnd.nextGaussian() * s2);
        }
        b2 = new float[nOut];
        float[][] p = parametros();
        m = new float[p.length][];
        v = new float[p.length][];
        for (int i = 0; i < p.length; i++) {
            m[i] = new float[p[i].length];
            v[i] = new float[p[i].length];
        }
    }

    public RedNeuronalFaseo(int nIn, int nOut, int oculta, long semilla) {
        this(nIn, nOut, oculta, 0.01, 1e-4, semilla);
    }

    private float[][] parametros() {
        return new float[][]{w1, b1, w2, b2};
    }

    /** Pre-activación h de la capa oculta para una fila dispersa. */
    private double[] oculta(MatrizDispersa.Fila x) {
        double[] h = new double[oculta];
        for (int j = 0; j < oculta; j++) {
            h[j] = b1[j];
        }
        for (int k = 0; k < x.indices.length; k++) {
            int base = x.indices[k] * oculta;
            float val = x.valores[k];
            for (int j = 0; j < oculta; j++) {
                h[j] += val * w1[base + j];
            }
        }
        return h;
    }

    /** Softmax de salida a partir de la activación a. */
    private double[] salida(double[] a) {
        double[] z = new double[nOut];
        double max = Double.NEGATIVE_INFINITY;
        for (int c = 0; c < nOut; c++) {
            double s = b2[c];
            for (int j = 0; j < oculta; j++) {
                s += a[j] * w2[j * nOut + c];
            }
            z[c] = s;
            max = Math.max(max, s);
        }
        double sum = 0;
        for (int c = 0; c < nOut; c++) {
            z[c] = Math.exp(z[c] - max);
            sum += z[c];
        }
        for (int c = 0; c < nOut; c++) {
            z[c] /= sum;
        }
        return z;
    }

    public List<Epoca> entrenar(MatrizDispersa x, int[] y, float[] w, int epocas, int lote, long semilla,
                                MatrizDispersa xVal, int[] yVal) {
        Random rnd = new Random(semilla);
        int n = x.getFilas();
        double wTotal = 0;
        for (float wi : w) {
            wTotal += wi;
        }
        List<Epoca> hist = new ArrayList<>();
        int[] orden = new int[n];
        for (int ep = 0; ep < epocas; ep++) {
            for (int i = 0; i < n; i++) {
                orden[i] = i;
            }
            for (int i = n - 1; i > 0; i--) {
                int k = rnd.nextInt(i + 1);
                int tmp = orden[i];
                orden[i] = orden[k];
                orden[k] = tmp;
            }
            double perdida = 0;
            for (int s = 0; s < n; s += lote) {
                perdida += paso(x, y, w, orden, s, Math.min(n, s + lote));
            }
            double prec = Double.NaN;
            if (xVal != null && xVal.getFilas() > 0) {
                double[][] p = predecir(xVal);
                int ok = 0;
                for (int i = 0; i < p.length; i++) {
                    if (argmax(p[i]) == yVal[i]) {
                        ok++;
                    }
                }
                prec = ok / (double) p.length;
            }
            hist.add(new Epoca(ep + 1, perdida / wTotal, prec));
        }
        return hist;
    }

    /** Un paso de Adam sobre el lote orden[desde..hasta). Devuelve la pérdida ponderada del lote. */
    private double paso(MatrizDispersa x, int[] y, float[] w, int[] orden, int desde, int hasta) {
        double sw = 0;
        for (int i = desde; i < hasta; i++) {
            sw += w[orden[i]];
        }
        if (sw == 0) {
            sw = 1.0;
        }
        float[] gW1 = new float[w1.length];
        float[] gB1 = new float[oculta];
        float[] gW2 = new float[w2.length];
        float[] gB2 = new float[nOut];
        double perdida = 0;
        for (int i = desde; i < hasta; i++) {
            int fila = orden[i];
            MatrizDispersa.Fila xi = x.fila(fila);
            double[] h = oculta(xi);
            double[] a = new double[oculta];
            for (int j = 0; j < oculta; j++) {
                a[j] = Math.max(h[j], 0.0);
            }
            double[] p = salida(a);
            perdida += -w[fila] * Math.log(p[y[fila]] + 1e-9);
            double escala = w[fila] / sw;
            double[] g = new double[nOut];
            for (int c = 0; c < nOut; c++) {
                g[c] = (p[c] - (c == y[fila] ? 1.0 : 0.0)) * escala;
                gB2[c] += (float) g[c];
            }
            double[] dh = new double[oculta];
            for (int j = 0; j < oculta; j++) {
                double acc = 0;
                int base = j * nOut;
                for (int c = 0; c < nOut; c++) {
                    gW2[base + c] += (float) (a[j] * g[c]);
                    acc += g[c] * w2[base + c];
                }
                dh[j] = h[j] > 0 ? acc : 0.0;
                gB1[j] += (float) dh[j];
            }
            for (int k = 0; k < xi.indices.length; k++) {
                int base = xi.indices[k] * oculta;
                float val = xi.valores[k];
                for (int j = 0; j < oculta; j++) {
                    gW1[base + j] += (float) (val * dh[j]);
                }
            }
        }
        for (int i = 0; i < w1.length; i++) {
            gW1[i] += (float) (l2 * w1[i]);
        }
        for (int i = 0; i < w2.length; i++) {
            gW2[i] += (float) (l2 * w2[i]);
        }
        t++;
        float[][] params = parametros();
        float[][] grads = {gW1, gB1, gW2, gB2};
        double c1 = 1 - Math.pow(0.9, t);
        double c2 = 1 - Math.pow(0.999, t);
        for (int k = 0; k < params.length; k++) {
            float[] prm = params[k];
            float[] gr = grads[k];
            float[] mk = m[k];
            float[] vk = v[k];
            for (int i = 0; i < prm.length; i++) {
                mk[i] = 0.9f * mk[i] + 0.1f * gr[i];
                vk[i] = 0.999f * vk[i] + 0.001f * gr[i] * gr[i];
                double mh = mk[i] / c1;
                double vh = vk[i] / c2;
                prm[i] -= (float) (lr * mh / (Math.sqrt(vh) + 1e-8));
            }
        }
        return perdida;
    }

    /** Probabilidad de cada clase para cada fila. */
    public double[][] predecir(MatrizDispersa x) {
        double[][] out = new double[x.getFilas()][];
        for (int i = 0; i < out.length; i++) {
            double[] h = oculta(x.fila(i));
            for (int j = 0; j < oculta; j++) {
                h[j] = Math.max(h[j], 0.0);
            }
            out[i] = salida(h);
        }
        return out;
    }

    public static int argmax(double[] v) {
        int best = 0;
        for (int i = 1; i < v.length; i++) {
            if (v[i] > v[best]) {
                best = i;
            }
        }
        return best;
    }

    public int getEntradas() {
        return nIn;
    }
}
