package co.edu.unal.reto11_chef.ui;

import android.os.Build;
import android.text.Html;
import android.text.Spanned;

import androidx.annotation.NonNull;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Convierte el <b>Markdown</b> que genera el modelo (Gemini) en texto con
 * formato visible en un {@code TextView}.
 *
 * <p>No se usan librerías externas (coherente con el resto del proyecto): se
 * transforma el Markdown a un HTML sencillo y luego se aplica
 * {@link Html#fromHtml(String, int)}. Se cubren los elementos que el asistente
 * de cocina realmente utiliza:</p>
 *
 * <ul>
 *   <li>Títulos ({@code #}, {@code ##}, {@code ###}).</li>
 *   <li>Negrita ({@code **texto**} o {@code __texto__}).</li>
 *   <li>Cursiva ({@code *texto*} o {@code _texto_}).</li>
 *   <li>Listas con viñetas ({@code -}, {@code *}, {@code •}).</li>
 *   <li>Listas numeradas ({@code 1.}, {@code 2.}…).</li>
 *   <li>Saltos de línea y párrafos.</li>
 * </ul>
 */
public final class MarkdownRenderer {

    private MarkdownRenderer() {
    }

    /** Convierte el texto Markdown a {@link Spanned} listo para un TextView. */
    @NonNull
    public static Spanned render(@NonNull String markdown) {
        String html = aHtml(markdown);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            return Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT);
        }
        //noinspection deprecation
        return Html.fromHtml(html);
    }

    // ------------------------------------------------------------ conversión

    @NonNull
    private static String aHtml(@NonNull String markdown) {
        // Normaliza saltos de línea.
        String texto = markdown.replace("\r\n", "\n").replace("\r", "\n");

        String[] lineas = texto.split("\n", -1);
        StringBuilder html = new StringBuilder();

        // Estado de listas abiertas.
        boolean enUl = false;  // lista con viñetas
        boolean enOl = false;  // lista numerada

        for (String lineaCruda : lineas) {
            String linea = lineaCruda.trim();

            if (linea.isEmpty()) {
                enUl = cerrarLista(html, enUl, "ul");
                enOl = cerrarLista(html, enOl, "ol");
                html.append("<br>");
                continue;
            }

            // Títulos: #, ##, ###
            Matcher titulo = PATRON_TITULO.matcher(linea);
            if (titulo.matches()) {
                enUl = cerrarLista(html, enUl, "ul");
                enOl = cerrarLista(html, enOl, "ol");
                int nivel = titulo.group(1).length();
                String contenido = enlinea(escapar(titulo.group(2)));
                // Se simula el tamaño del título con negrita (Html no soporta
                // bien <h1>..<h3> en todos los dispositivos).
                html.append("<b>").append(contenido).append("</b><br>");
                continue;
            }

            // Lista con viñetas: -, *, •
            Matcher vineta = PATRON_VINETA.matcher(linea);
            if (vineta.matches()) {
                enOl = cerrarLista(html, enOl, "ol");
                if (!enUl) {
                    html.append("<ul>");
                    enUl = true;
                }
                html.append("<li>")
                        .append(enlinea(escapar(vineta.group(1))))
                        .append("</li>");
                continue;
            }

            // Lista numerada: 1. 2. 3.
            Matcher numero = PATRON_NUMERO.matcher(linea);
            if (numero.matches()) {
                enUl = cerrarLista(html, enUl, "ul");
                if (!enOl) {
                    html.append("<ol>");
                    enOl = true;
                }
                html.append("<li>")
                        .append(enlinea(escapar(numero.group(1))))
                        .append("</li>");
                continue;
            }

            // Párrafo normal.
            enUl = cerrarLista(html, enUl, "ul");
            enOl = cerrarLista(html, enOl, "ol");
            html.append(enlinea(escapar(linea))).append("<br>");
        }

        cerrarLista(html, enUl, "ul");
        cerrarLista(html, enOl, "ol");

        return html.toString();
    }

    /** Cierra una lista abierta y devuelve el nuevo estado (false). */
    private static boolean cerrarLista(@NonNull StringBuilder html,
                                       boolean abierta, @NonNull String tag) {
        if (abierta) {
            html.append("</").append(tag).append(">");
        }
        return false;
    }

    /**
     * Aplica el formato "en línea" (negrita, cursiva, código) sobre un texto al
     * que YA se le escaparon los caracteres HTML peligrosos.
     */
    @NonNull
    private static String enlinea(@NonNull String texto) {
        String t = texto;
        // Negrita: **texto** o __texto__
        t = PATRON_NEGRITA_1.matcher(t).replaceAll("<b>$1</b>");
        t = PATRON_NEGRITA_2.matcher(t).replaceAll("<b>$1</b>");
        // Cursiva: *texto* o _texto_
        t = PATRON_CURSIVA_1.matcher(t).replaceAll("<i>$1</i>");
        t = PATRON_CURSIVA_2.matcher(t).replaceAll("<i>$1</i>");
        // Código en línea: `texto`
        t = PATRON_CODIGO.matcher(t).replaceAll("<tt>$1</tt>");
        return t;
    }

    /** Escapa los caracteres con significado en HTML. */
    @NonNull
    private static String escapar(@NonNull String texto) {
        return texto
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    // ----------------------------------------------------------- expresiones

    private static final Pattern PATRON_TITULO =
            Pattern.compile("^(#{1,6})\\s+(.*)$");
    private static final Pattern PATRON_VINETA =
            Pattern.compile("^[-*•]\\s+(.*)$");
    private static final Pattern PATRON_NUMERO =
            Pattern.compile("^\\d+[.)]\\s+(.*)$");

    // El negrita se procesa antes que la cursiva para no romper los dobles **.
    private static final Pattern PATRON_NEGRITA_1 =
            Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern PATRON_NEGRITA_2 =
            Pattern.compile("__(.+?)__");
    private static final Pattern PATRON_CURSIVA_1 =
            Pattern.compile("\\*(.+?)\\*");
    private static final Pattern PATRON_CURSIVA_2 =
            Pattern.compile("(?<![a-zA-Z0-9])_(.+?)_(?![a-zA-Z0-9])");
    private static final Pattern PATRON_CODIGO =
            Pattern.compile("`(.+?)`");
}
