package co.edu.unal.reto10_webservices.data;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Cliente del servicio web (SODA API) del Catálogo de Datos Colombiano para el
 * conjunto "Cobertura móvil por tecnología, departamento y municipio por
 * proveedor" (id {@code 9mey-c8s8}).
 *
 * <p>Realiza una petición GET al endpoint, procesa el resultado JSON con el
 * objeto {@link JSONObject}/{@link JSONArray} del SDK de Android y entrega la
 * lista de {@link CoberturaItem} en el hilo principal mediante {@link Callback}.
 * El trabajo de red corre en un hilo de fondo.</p>
 */
public class CoberturaClient {

    private static final String TAG = "CoberturaClient";

    /** Endpoint JSON del conjunto de datos en datos.gov.co. */
    private static final String ENDPOINT =
            "https://www.datos.gov.co/resource/9mey-c8s8.json";

    /** Máximo de registros a traer por consulta (parámetro SODA {@code $limit}). */
    private static final int LIMITE = 300;

    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 30000;

    /** Resultado de la consulta, siempre invocado en el hilo principal. */
    public interface Callback {
        void onSuccess(@NonNull List<CoberturaItem> items);

        void onError(@NonNull Exception error);
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    /**
     * Busca registros de cobertura cuyo municipio contenga el texto indicado.
     *
     * @param municipio texto del municipio a buscar (coincidencia parcial, sin
     *                  distinguir mayúsculas ni tildes del usuario)
     * @param callback  entrega el resultado en el hilo principal
     */
    public void buscarPorMunicipio(@NonNull String municipio, @NonNull Callback callback) {
        final String termino = municipio.trim();
        executor.execute(() -> {
            try {
                String url = construirUrl(termino);
                String json = get(url);
                List<CoberturaItem> items = parse(json);
                mainHandler.post(() -> callback.onSuccess(items));
            } catch (Exception e) {
                Log.e(TAG, "Fallo consultando el servicio web", e);
                mainHandler.post(() -> callback.onError(e));
            }
        });
    }

    // ----------------------------------------------------------- construcción

    /**
     * Arma la URL con los parámetros SODA. Se usa un filtro {@code $where} con
     * {@code like} sobre el municipio en mayúsculas para lograr coincidencias
     * parciales y tolerantes a mayúsculas. {@link Uri.Builder} se encarga de
     * codificar correctamente espacios y símbolos.
     */
    @NonNull
    private String construirUrl(@NonNull String municipio) {
        Uri.Builder builder = Uri.parse(ENDPOINT).buildUpon();
        builder.appendQueryParameter("$limit", String.valueOf(LIMITE));
        builder.appendQueryParameter("$order", "proveedor");
        if (!municipio.isEmpty()) {
            String seguro = municipio.replace("'", "''");
            builder.appendQueryParameter("$where",
                    "upper(municipio) like upper('%" + seguro + "%')");
        }
        return builder.build().toString();
    }

    private String get(@NonNull String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        try {
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("Accept", "application/json");

            int code = conn.getResponseCode();
            InputStream in = code >= 200 && code < 400
                    ? conn.getInputStream() : conn.getErrorStream();
            String response = readAll(in);

            if (code < 200 || code >= 400) {
                throw new IllegalStateException("HTTP " + code + ": " + response);
            }
            return response;
        } finally {
            conn.disconnect();
        }
    }

    private String readAll(InputStream in) throws Exception {
        if (in == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------- parseo

    /**
     * Convierte la respuesta JSON (un arreglo de objetos) en una lista de
     * {@link CoberturaItem}, usando el objeto JSON del SDK de Android.
     */
    private List<CoberturaItem> parse(@NonNull String json) throws Exception {
        List<CoberturaItem> items = new ArrayList<>();
        JSONArray array = new JSONArray(json);
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o != null) {
                items.add(CoberturaItem.fromJson(o));
            }
        }
        return items;
    }

    /** Libera el executor. Llamar en {@code onDestroy}. */
    public void shutdown() {
        executor.shutdownNow();
    }
}
