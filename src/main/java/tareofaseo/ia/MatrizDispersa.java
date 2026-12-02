package tareofaseo.ia;

import java.util.ArrayList;
import java.util.List;

/**
 * Matriz de características dispersa (la mayoría son one-hot): cada fila guarda solo índices y valores
 * distintos de cero. Así el entrenamiento en Java puro es rápido sin depender de numpy.
 */
public class MatrizDispersa {

    /** Una fila dispersa. */
    public static final class Fila {
        final int[] indices;
        final float[] valores;

        Fila(int[] indices, float[] valores) {
            this.indices = indices;
            this.valores = valores;
        }

        /** Copia de la fila con el bloque [desde, hasta) puesto a cero (dropout del contexto semanal). */
        Fila sinBloque(int desde, int hasta) {
            int n = 0;
            for (int i : indices) {
                if (i < desde || i >= hasta) {
                    n++;
                }
            }
            int[] idx = new int[n];
            float[] val = new float[n];
            int k = 0;
            for (int i = 0; i < indices.length; i++) {
                if (indices[i] < desde || indices[i] >= hasta) {
                    idx[k] = indices[i];
                    val[k++] = valores[i];
                }
            }
            return new Fila(idx, val);
        }
    }

    /** Ayudante para construir una fila. */
    public static final class ConstructorFila {
        private final List<Integer> idx = new ArrayList<>();
        private final List<Float> val = new ArrayList<>();

        public void poner(int indice, double valor) {
            if (valor != 0.0) {
                idx.add(indice);
                val.add((float) valor);
            }
        }

        Fila construir() {
            int[] i = new int[idx.size()];
            float[] v = new float[val.size()];
            for (int k = 0; k < i.length; k++) {
                i[k] = idx.get(k);
                v[k] = val.get(k);
            }
            return new Fila(i, v);
        }
    }

    private final List<Fila> filas = new ArrayList<>();
    private final int columnas;
    private final int inicioContexto;
    private final int finContexto;

    public MatrizDispersa(int columnas, int inicioContexto, int finContexto) {
        this.columnas = columnas;
        this.inicioContexto = inicioContexto;
        this.finContexto = finContexto;
    }

    void agregar(Fila f) {
        filas.add(f);
    }

    Fila fila(int i) {
        return filas.get(i);
    }

    /** Apaga el contexto semanal de una fila (dropout). */
    void apagarContexto(int i) {
        filas.set(i, filas.get(i).sinBloque(inicioContexto, finContexto));
    }

    public int getFilas() {
        return filas.size();
    }

    public int getColumnas() {
        return columnas;
    }
}
