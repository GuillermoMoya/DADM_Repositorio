package co.edu.unal.reto10_webservices.data;

import androidx.annotation.NonNull;

import java.util.List;

/**
 * Resumen estadístico calculado sobre una lista de {@link CoberturaItem}.
 *
 * <p>Es el "valor agregado" de la app: además de listar los registros que
 * devuelve el servicio web, se cuenta cuántos tienen cada tecnología y se
 * calcula el porcentaje correspondiente sobre el total consultado.</p>
 */
public class Estadisticas {

    private final int total;
    private final int con2g;
    private final int con3g;
    private final int con4g;
    private final int con5g;

    private Estadisticas(int total, int con2g, int con3g, int con4g, int con5g) {
        this.total = total;
        this.con2g = con2g;
        this.con3g = con3g;
        this.con4g = con4g;
        this.con5g = con5g;
    }

    /** Recorre la lista una sola vez y acumula los conteos por tecnología. */
    @NonNull
    public static Estadisticas calcular(@NonNull List<CoberturaItem> items) {
        int c2 = 0, c3 = 0, c4 = 0, c5 = 0;
        for (CoberturaItem it : items) {
            if (it.tiene2g()) {
                c2++;
            }
            if (it.tiene3g()) {
                c3++;
            }
            if (it.tiene4g()) {
                c4++;
            }
            if (it.tiene5g()) {
                c5++;
            }
        }
        return new Estadisticas(items.size(), c2, c3, c4, c5);
    }

    public int getTotal() {
        return total;
    }

    public int getCon2g() {
        return con2g;
    }

    public int getCon3g() {
        return con3g;
    }

    public int getCon4g() {
        return con4g;
    }

    public int getCon5g() {
        return con5g;
    }

    public int porcentaje2g() {
        return porcentaje(con2g);
    }

    public int porcentaje3g() {
        return porcentaje(con3g);
    }

    public int porcentaje4g() {
        return porcentaje(con4g);
    }

    public int porcentaje5g() {
        return porcentaje(con5g);
    }

    /** Porcentaje entero (0-100) de {@code parte} respecto al total; 0 si no hay datos. */
    private int porcentaje(int parte) {
        if (total <= 0) {
            return 0;
        }
        return Math.round(parte * 100f / total);
    }
}
