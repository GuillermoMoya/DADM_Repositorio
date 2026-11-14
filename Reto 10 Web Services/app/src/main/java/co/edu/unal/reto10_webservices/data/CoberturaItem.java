package co.edu.unal.reto10_webservices.data;

import androidx.annotation.NonNull;

import org.json.JSONObject;

/**
 * Representa una fila del conjunto de datos "Cobertura móvil por tecnología,
 * departamento y municipio por proveedor" (datos.gov.co, id {@code 9mey-c8s8}).
 *
 * <p>Cada registro indica, para un operador en un centro poblado concreto, qué
 * tecnologías móviles están disponibles (2G, 3G, 4G, LTE, 5G). En el JSON esos
 * campos vienen como {@code "S"} (sí) o {@code "N"} (no).</p>
 */
public class CoberturaItem {

    private final String anio;
    private final String trimestre;
    private final String proveedor;
    private final String departamento;
    private final String municipio;
    private final String centroPoblado;
    private final boolean tiene2g;
    private final boolean tiene3g;
    private final boolean tiene4g;
    private final boolean tiene5g;

    public CoberturaItem(String anio, String trimestre, String proveedor,
                         String departamento, String municipio, String centroPoblado,
                         boolean tiene2g, boolean tiene3g, boolean tiene4g, boolean tiene5g) {
        this.anio = anio;
        this.trimestre = trimestre;
        this.proveedor = proveedor;
        this.departamento = departamento;
        this.municipio = municipio;
        this.centroPoblado = centroPoblado;
        this.tiene2g = tiene2g;
        this.tiene3g = tiene3g;
        this.tiene4g = tiene4g;
        this.tiene5g = tiene5g;
    }

    /**
     * Construye un {@link CoberturaItem} a partir de un objeto JSON devuelto por
     * el servicio web. Usa {@link JSONObject#optString} para tolerar campos
     * ausentes sin lanzar excepciones.
     *
     * <p>Nota: el campo de 4G viene mal escrito en el dataset original como
     * {@code "cobertuta_4g"}; se lee tal cual aparece en la fuente.</p>
     */
    @NonNull
    public static CoberturaItem fromJson(@NonNull JSONObject o) {
        return new CoberturaItem(
                o.optString("a_o", ""),
                o.optString("trimestre", ""),
                o.optString("proveedor", "").trim(),
                o.optString("departamento", "").trim(),
                o.optString("municipio", "").trim(),
                o.optString("centro_poblado", "").trim(),
                esSi(o.optString("cobertura_2g", "N")),
                esSi(o.optString("cobertura_3g", "N")),
                esSi(o.optString("cobertuta_4g", "N")),
                esSi(o.optString("cobertura_5g", "N")));
    }

    /** Interpreta el valor "S"/"N" (ignorando mayúsculas y espacios) como booleano. */
    private static boolean esSi(String valor) {
        return valor != null && valor.trim().equalsIgnoreCase("S");
    }

    public String getAnio() {
        return anio;
    }

    public String getTrimestre() {
        return trimestre;
    }

    public String getProveedor() {
        return proveedor;
    }

    public String getDepartamento() {
        return departamento;
    }

    public String getMunicipio() {
        return municipio;
    }

    public String getCentroPoblado() {
        return centroPoblado;
    }

    public boolean tiene2g() {
        return tiene2g;
    }

    public boolean tiene3g() {
        return tiene3g;
    }

    public boolean tiene4g() {
        return tiene4g;
    }

    public boolean tiene5g() {
        return tiene5g;
    }

    /** Devuelve la tecnología más alta disponible, para resaltarla en la UI. */
    @NonNull
    public String tecnologiaMaxima() {
        if (tiene5g) {
            return "5G";
        }
        if (tiene4g) {
            return "4G";
        }
        if (tiene3g) {
            return "3G";
        }
        if (tiene2g) {
            return "2G";
        }
        return "Sin cobertura";
    }
}
