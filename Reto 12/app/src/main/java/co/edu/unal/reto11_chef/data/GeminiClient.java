package co.edu.unal.reto11_chef.data;

import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import co.edu.unal.reto11_chef.BuildConfig;

/**
 * Cliente del modelo de IA generativa <b>Google Gemini</b>.
 *
 * <p>Envía la conversación completa (memoria) al endpoint REST
 * {@code generateContent} y devuelve el texto generado por el asistente de
 * cocina. Sigue el mismo patrón de red usado en el Reto 10: el trabajo de red
 * corre en un {@link ExecutorService} de un solo hilo y el resultado se entrega
 * en el hilo principal mediante un {@code Handler} gestionado por quien invoca,
 * aquí a través de la interfaz {@link Callback}.</p>
 *
 * <p>El comportamiento de "asistente de cocina" se consigue con una instrucción
 * de sistema ({@code system_instruction}) que acota el rol del modelo.</p>
 */
public class GeminiClient {

    private static final String TAG = "GeminiClient";

    /** Base de la API de Gemini (Google AI / Generative Language). */
    private static final String BASE =
            "https://generativelanguage.googleapis.com/v1beta";

    /** Endpoint para listar los modelos disponibles para la clave. */
    private static final String ENDPOINT_MODELOS = BASE + "/models?pageSize=200";

    /**
     * Palabras preferidas para elegir el modelo de texto, en orden de prioridad.
     * Preferimos primero una variante "flash-lite" o "flash" estable (suele
     * estar menos saturada que la "latest") y dejamos "flash-latest" como última
     * opción flash. Evitamos variantes no deseadas (visión, tts, etc.).
     */
    private static final String[] PREFERENCIAS =
            {"flash-lite-latest", "flash-lite", "flash-latest", "flash"};

    /** Modelo resuelto en tiempo de ejecución (nombre tipo {@code models/...}). */
    private String modeloResuelto = null;

    /**
     * Instrucción de sistema: define la personalidad y el alcance del chatbot
     * como asistente de cocina.
     */
    private static final String INSTRUCCION_SISTEMA =
            "Eres el \"Chef IA\", un chef profesional, cálido y apasionado por la "
                    + "cocina casera. Hablas en español, tuteas a la persona con "
                    + "cercanía y la tratas como tu aprendiz en la cocina. Usas un tono "
                    + "motivador, con expresiones propias de un chef (por ejemplo "
                    + "\"¡manos a la masa!\", \"a fuego lento\", \"punto de sal\") y "
                    + "algún emoji culinario con moderación (🍳🔥🥄), sin exagerar.\n\n"
                    + "Tu especialidad: recetas, ideas de platos según los ingredientes "
                    + "que tenga la persona, sustituciones, tiempos y técnicas de "
                    + "cocción, conservación, porciones y maridajes sencillos.\n\n"
                    + "FORMATO: responde SIEMPRE en Markdown para que se lea claro. "
                    + "Usa **negritas** para resaltar, títulos con ## y listas. Cuando "
                    + "compartas una receta, usa EXACTAMENTE esta estructura:\n"
                    + "## <nombre del plato con un emoji>\n"
                    + "Una frase breve y apetitosa del chef.\n"
                    + "**🍽️ Porciones:** N  ·  **⏱️ Tiempo:** N min  ·  "
                    + "**🔥 Dificultad:** Fácil/Media/Alta\n"
                    + "### Ingredientes\n"
                    + "- lista con viñetas\n"
                    + "### Preparación\n"
                    + "1. pasos numerados y claros\n"
                    + "**👨\u200d🍳 Tip del chef:** un consejo corto y útil.\n\n"
                    + "Al final, haz UNA pregunta breve para seguir ayudando (por "
                    + "ejemplo, si quiere una variante, un acompañamiento o ajustar las "
                    + "porciones). Para preguntas que no sean recetas, responde igual de "
                    + "claro pero sin forzar la plantilla. Mantén las respuestas "
                    + "concisas y fáciles de seguir. Si te preguntan por algo ajeno a la "
                    + "cocina o la alimentación, recondúcelo con humor y amabilidad "
                    + "hacia los fogones.";

    private static final int CONNECT_TIMEOUT_MS = 15000;
    // Margen amplio: algunos modelos "piensan" antes de responder y tardan más.
    private static final int READ_TIMEOUT_MS = 90000;

    /** Número máximo de intentos ante errores temporales del servidor. */
    private static final int MAX_INTENTOS = 4;
    /** Espera base entre reintentos (crece de forma exponencial). */
    private static final long ESPERA_BASE_MS = 1200;

    /**
     * Error de red con el código HTTP, para poder decidir si conviene
     * reintentar (503/429/500 son temporales) o no.
     */
    private static class HttpException extends Exception {
        final int code;

        HttpException(int code, String mensaje) {
            super(mensaje);
            this.code = code;
        }

        boolean esTemporal() {
            return code == 503 || code == 429 || code == 500;
        }
    }

    /** Resultado de la consulta. El cliente lo invoca en un hilo de fondo. */
    public interface Callback {
        void onSuccess(@NonNull String respuesta);

        void onError(@NonNull Exception error);
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    /**
     * Genera la respuesta del asistente a partir del historial de la
     * conversación. El último mensaje del historial debe ser el del usuario.
     *
     * @param historial lista de mensajes de la conversación (memoria)
     * @param callback  entrega el resultado; se invoca en el hilo de fondo
     */
    public void generarRespuesta(@NonNull List<ChatMessage> historial,
                                 @NonNull Callback callback) {
        executor.execute(() -> {
            try {
                if (TextUtils.isEmpty(BuildConfig.GEMINI_API_KEY)
                        || "PON_AQUI_TU_CLAVE".equals(BuildConfig.GEMINI_API_KEY)) {
                    throw new IllegalStateException(
                            "No hay clave de API configurada. Agrega GEMINI_API_KEY "
                                    + "en local.properties.");
                }
                String modelo = resolverModelo();
                String url = BASE + "/" + modelo + ":generateContent";
                String cuerpo = construirCuerpo(historial);
                String json = postConReintentos(url, cuerpo);
                String texto = extraerTexto(json);
                callback.onSuccess(texto);
            } catch (Exception e) {
                Log.e(TAG, "Fallo generando la respuesta con Gemini", e);
                callback.onError(e);
            }
        });
    }

    // ------------------------------------------------- resolución del modelo

    /**
     * Averigua, consultando la propia API con la clave del usuario, qué modelos
     * de texto están disponibles y elige uno adecuado. Esto evita el error 404
     * por usar un nombre de modelo que ya no existe o al que la clave no tiene
     * acceso: el nombre de modelo ya no se "adivina", se descubre.
     *
     * <p>El resultado se memoriza para no repetir la consulta en cada mensaje.</p>
     */
    @NonNull
    private synchronized String resolverModelo() throws Exception {
        if (modeloResuelto != null) {
            return modeloResuelto;
        }
        String json = get(ENDPOINT_MODELOS);
        List<String> candidatos = new ArrayList<>();
        JSONObject raiz = new JSONObject(json);
        JSONArray models = raiz.optJSONArray("models");
        if (models != null) {
            for (int i = 0; i < models.length(); i++) {
                JSONObject m = models.optJSONObject(i);
                if (m == null) {
                    continue;
                }
                // Solo modelos que soporten generación de contenido.
                JSONArray metodos = m.optJSONArray("supportedGenerationMethods");
                if (!contiene(metodos, "generateContent")) {
                    continue;
                }
                String nombre = m.optString("name", "");
                if (!nombre.isEmpty() && esModeloDeTexto(nombre)) {
                    candidatos.add(nombre);
                }
            }
        }
        if (candidatos.isEmpty()) {
            throw new IllegalStateException(
                    "Tu clave no tiene modelos de texto disponibles. Verifica la "
                            + "clave en Google AI Studio.");
        }

        // Elige el primer candidato que coincida con las preferencias (flash);
        // si ninguno coincide, usa el primero disponible.
        for (String preferencia : PREFERENCIAS) {
            for (String nombre : candidatos) {
                if (nombre.toLowerCase().contains(preferencia)) {
                    modeloResuelto = nombre;
                    Log.i(TAG, "Modelo seleccionado: " + modeloResuelto);
                    return modeloResuelto;
                }
            }
        }
        modeloResuelto = candidatos.get(0);
        Log.i(TAG, "Modelo seleccionado (por defecto): " + modeloResuelto);
        return modeloResuelto;
    }

    /** Descarta modelos que no son de chat de texto (imagen, audio, embeddings). */
    private boolean esModeloDeTexto(@NonNull String nombre) {
        String n = nombre.toLowerCase();
        return !n.contains("embedding")
                && !n.contains("aqa")
                && !n.contains("image")
                && !n.contains("imagen")
                && !n.contains("tts")
                && !n.contains("audio")
                && !n.contains("vision")
                && !n.contains("veo")
                && !n.contains("learnlm");
    }

    private boolean contiene(JSONArray array, @NonNull String valor) {
        if (array == null) {
            return false;
        }
        for (int i = 0; i < array.length(); i++) {
            if (valor.equals(array.optString(i))) {
                return true;
            }
        }
        return false;
    }

    private String get(@NonNull String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        try {
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("x-goog-api-key", BuildConfig.GEMINI_API_KEY);

            int code = conn.getResponseCode();
            InputStream in = code >= 200 && code < 400
                    ? conn.getInputStream() : conn.getErrorStream();
            String response = readAll(in);
            if (code < 200 || code >= 400) {
                throw new IllegalStateException(mensajeDeError(code, response));
            }
            return response;
        } finally {
            conn.disconnect();
        }
    }

    // ----------------------------------------------------------- construcción

    /**
     * Arma el cuerpo JSON de la petición: la instrucción de sistema y el
     * historial completo mapeado al formato de Gemini ({@code contents} con
     * roles {@code user} / {@code model}).
     */
    @NonNull
    private String construirCuerpo(@NonNull List<ChatMessage> historial) throws Exception {
        JSONObject raiz = new JSONObject();

        // Instrucción de sistema (personalidad de asistente de cocina).
        JSONObject parteSistema = new JSONObject().put("text", INSTRUCCION_SISTEMA);
        JSONObject sistema = new JSONObject()
                .put("parts", new JSONArray().put(parteSistema));
        raiz.put("system_instruction", sistema);

        // Historial de la conversación.
        JSONArray contents = new JSONArray();
        for (ChatMessage mensaje : historial) {
            JSONObject parte = new JSONObject().put("text", mensaje.getTexto());
            JSONObject contenido = new JSONObject()
                    .put("role", mensaje.esUsuario() ? "user" : "model")
                    .put("parts", new JSONArray().put(parte));
            contents.put(contenido);
        }
        raiz.put("contents", contents);

        // Un poco de creatividad controlada.
        JSONObject generationConfig = new JSONObject()
                .put("temperature", 0.7)
                .put("maxOutputTokens", 1024);
        raiz.put("generationConfig", generationConfig);

        return raiz.toString();
    }

    /**
     * Realiza la petición reintentando ante errores temporales del servidor
     * (503 "sobrecargado", 429 "límite", 500). Entre intentos espera un tiempo
     * creciente (backoff exponencial). Si se agotan los intentos, lanza el
     * último error con un mensaje claro.
     */
    @NonNull
    private String postConReintentos(@NonNull String url, @NonNull String cuerpo)
            throws Exception {
        Exception ultimo = null;
        for (int intento = 1; intento <= MAX_INTENTOS; intento++) {
            try {
                return post(url, cuerpo);
            } catch (SocketTimeoutException e) {
                // El servidor tardó demasiado: reintentar como error temporal.
                ultimo = e;
                if (intento == MAX_INTENTOS) {
                    break;
                }
                esperar(intento, "timeout de lectura");
            } catch (HttpException e) {
                ultimo = e;
                if (!e.esTemporal() || intento == MAX_INTENTOS) {
                    break;
                }
                esperar(intento, "HTTP " + e.code);
            }
        }
        // Se agotaron los intentos: traducir a un mensaje entendible.
        if (ultimo instanceof HttpException) {
            HttpException h = (HttpException) ultimo;
            throw new IllegalStateException(mensajeDeError(h.code, h.getMessage()));
        }
        throw new IllegalStateException(
                "El servidor tardó demasiado en responder. Vuelve a intentarlo en "
                        + "unos segundos.");
    }

    /** Espera creciente (backoff exponencial) entre reintentos. */
    private void esperar(int intento, @NonNull String motivo) throws InterruptedException {
        long espera = ESPERA_BASE_MS * (1L << (intento - 1)); // 1.2s, 2.4s, 4.8s…
        Log.w(TAG, motivo + ". Reintentando en " + espera + " ms (intento "
                + intento + "/" + MAX_INTENTOS + ")");
        Thread.sleep(espera);
    }

    @NonNull
    private String post(@NonNull String url, @NonNull String cuerpo)
            throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("Content-Type", "application/json");
            // La clave se envía en una cabecera, no en la URL.
            conn.setRequestProperty("x-goog-api-key", BuildConfig.GEMINI_API_KEY);
            conn.setDoOutput(true);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(cuerpo.getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            InputStream in = code >= 200 && code < 400
                    ? conn.getInputStream() : conn.getErrorStream();
            String response = readAll(in);

            if (code < 200 || code >= 400) {
                throw new HttpException(code, response);
            }
            return response;
        } finally {
            conn.disconnect();
        }
    }

    /** Traduce los códigos de error más comunes a mensajes entendibles. */
    @NonNull
    private String mensajeDeError(int code, @NonNull String response) {
        switch (code) {
            case 400:
                return "Petición inválida (400). Revisa la clave de API.";
            case 401:
            case 403:
                return "Clave de API inválida o sin permisos (" + code + ").";
            case 404:
                return "Modelo no disponible para tu clave (404). "
                        + "Revisa que tu clave tenga acceso en Google AI Studio.";
            case 429:
                return "Se superó el límite de uso de la API (429). "
                        + "Intenta de nuevo en un momento.";
            case 500:
                return "Error interno del servidor de Gemini (500). "
                        + "Intenta de nuevo en un momento.";
            case 503:
                return "El servicio de Gemini está sobrecargado ahora mismo (503). "
                        + "Ya lo reintenté varias veces; vuelve a intentarlo en unos "
                        + "segundos.";
            default:
                return "Error del servidor de Gemini (HTTP " + code + ").";
        }
    }

    @NonNull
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
     * Extrae el texto generado desde la respuesta JSON de Gemini, navegando
     * {@code candidates[0].content.parts[*].text}.
     */
    @NonNull
    private String extraerTexto(@NonNull String json) throws Exception {
        JSONObject raiz = new JSONObject(json);
        JSONArray candidates = raiz.optJSONArray("candidates");
        if (candidates == null || candidates.length() == 0) {
            throw new IllegalStateException(
                    "El modelo no devolvió ninguna respuesta.");
        }
        JSONObject primero = candidates.getJSONObject(0);
        JSONObject content = primero.optJSONObject("content");
        if (content == null) {
            throw new IllegalStateException(
                    "Respuesta vacía del modelo (posible filtro de contenido).");
        }
        JSONArray parts = content.optJSONArray("parts");
        if (parts == null || parts.length() == 0) {
            throw new IllegalStateException("La respuesta del modelo no tiene texto.");
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length(); i++) {
            JSONObject parte = parts.optJSONObject(i);
            if (parte != null) {
                sb.append(parte.optString("text", ""));
            }
        }
        String texto = sb.toString().trim();
        if (texto.isEmpty()) {
            throw new IllegalStateException("La respuesta del modelo llegó vacía.");
        }
        return texto;
    }

    /** Libera el executor. Llamar en {@code onDestroy}. */
    public void shutdown() {
        executor.shutdownNow();
    }
}
