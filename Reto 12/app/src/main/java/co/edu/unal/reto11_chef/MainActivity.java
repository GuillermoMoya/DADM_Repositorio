package co.edu.unal.reto11_chef;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.inputmethod.InputMethodManager;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import android.content.Intent;

import co.edu.unal.reto11_chef.auth.AuthManager;
import co.edu.unal.reto11_chef.auth.UsuarioAutenticado;
import co.edu.unal.reto11_chef.data.ChatMessage;
import co.edu.unal.reto11_chef.data.GeminiClient;
import co.edu.unal.reto11_chef.ui.ChatAdapter;

/**
 * Pantalla principal de <b>Chef IA</b>: un chatbot asistente de cocina que se
 * integra con el modelo de IA generativa Google Gemini.
 *
 * <p>Muestra una conversación de ejemplo precargada, permite escribir mensajes,
 * los envía a Gemini junto con el historial (memoria de la conversación) y
 * pinta la respuesta. El trabajo de red lo realiza {@link GeminiClient} en un
 * hilo de fondo; las actualizaciones de interfaz se publican en el hilo
 * principal mediante un {@link Handler}.</p>
 *
 * <p>El estado de la conversación se conserva ante recreaciones de la actividad
 * (p. ej. rotación) con {@code onSaveInstanceState}, pero no se persiste entre
 * ejecuciones.</p>
 */
public class MainActivity extends AppCompatActivity {

    private static final String ESTADO_ROLES = "estado_roles";
    private static final String ESTADO_TEXTOS = "estado_textos";

    private final List<ChatMessage> mensajes = new ArrayList<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private ChatAdapter adapter;
    private RecyclerView lista;
    private EditText campoMensaje;
    private ImageButton botonEnviar;
    private View sugerencias;
    private GeminiClient geminiClient;
    private AuthManager authManager;

    private boolean esperandoRespuesta = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        geminiClient = new GeminiClient();
        authManager = new AuthManager(this);

        // Guardia de sesión: si no hay usuario autenticado, volver al login.
        if (!authManager.haySesionActiva()) {
            volverAlLogin();
            return;
        }

        lista = findViewById(R.id.lista_mensajes);
        campoMensaje = findViewById(R.id.campo_mensaje);
        botonEnviar = findViewById(R.id.boton_enviar);
        sugerencias = findViewById(R.id.sugerencias_scroll);

        // Saluda a la persona por su nombre en el subtítulo de la cabecera.
        TextView subtitulo = findViewById(R.id.subtitulo_header);
        UsuarioAutenticado usuario = authManager.getUsuarioActual();
        if (usuario != null && !usuario.getPrimerNombre().isEmpty()) {
            subtitulo.setText(getString(R.string.saludo_chat, usuario.getPrimerNombre()));
        }

        // Botón de cerrar sesión.
        ImageButton botonCerrarSesion = findViewById(R.id.boton_cerrar_sesion);
        botonCerrarSesion.setOnClickListener(v -> cerrarSesion());

        adapter = new ChatAdapter(mensajes);
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        lista.setLayoutManager(layoutManager);
        lista.setAdapter(adapter);

        if (savedInstanceState != null) {
            restaurarConversacion(savedInstanceState);
        } else {
            cargarLobby();
        }

        botonEnviar.setOnClickListener(v -> enviarMensaje(null));
        configurarSugerencias();
    }

    /**
     * Carga el "lobby": un mensaje de bienvenida del asistente que explica dónde
     * está el usuario, qué puede hacer y cómo empezar. No es una conversación de
     * ejemplo, sino la presentación de la app.
     */
    private void cargarLobby() {
        mensajes.add(new ChatMessage(ChatMessage.Rol.ASISTENTE,
                getString(R.string.bienvenida)));
        adapter.notifyDataSetChanged();
        irAlFinal();
    }

    /** Asocia cada chip de sugerencia con el envío de su texto. */
    private void configurarSugerencias() {
        int[] ids = {R.id.sugerencia_1, R.id.sugerencia_2, R.id.sugerencia_3};
        for (int id : ids) {
            TextView chip = findViewById(id);
            chip.setOnClickListener(v -> {
                String texto = quitarEmojis(((TextView) v).getText().toString());
                enviarMensaje(texto);
            });
        }
    }

    /** Las sugerencias llevan emojis al final; se limpian antes de enviarlas. */
    private String quitarEmojis(@NonNull String texto) {
        // Elimina símbolos (So), formato (Cf), no asignados (Cn) y pares
        // suplentes de emojis en planos superiores.
        return texto.replaceAll("[\\p{So}\\p{Cf}\\p{Cn}\\uD800-\\uDFFF]", "").trim();
    }

    /**
     * Envía un mensaje al asistente. Si {@code textoSugerido} es nulo, toma el
     * texto del campo de entrada; si no, usa el texto de la sugerencia tocada.
     */
    private void enviarMensaje(String textoSugerido) {
        if (esperandoRespuesta) {
            return;
        }
        String texto = textoSugerido != null
                ? textoSugerido
                : campoMensaje.getText().toString().trim();
        if (TextUtils.isEmpty(texto)) {
            return;
        }

        // Una vez empieza la conversación, ocultamos las sugerencias.
        ocultarSugerencias();

        // Agrega el mensaje del usuario.
        mensajes.add(new ChatMessage(ChatMessage.Rol.USUARIO, texto));
        adapter.notifyItemInserted(mensajes.size() - 1);
        campoMensaje.setText("");
        ocultarTeclado();

        // Muestra el indicador de "escribiendo…".
        esperandoRespuesta = true;
        botonEnviar.setEnabled(false);
        adapter.setEscribiendo(true);
        irAlFinal();

        // Llama a Gemini con el historial completo (memoria).
        List<ChatMessage> historial = new ArrayList<>(mensajes);
        geminiClient.generarRespuesta(historial, new GeminiClient.Callback() {
            @Override
            public void onSuccess(@NonNull String respuesta) {
                mainHandler.post(() -> {
                    terminarEspera();
                    mensajes.add(new ChatMessage(ChatMessage.Rol.ASISTENTE, respuesta));
                    adapter.notifyItemInserted(mensajes.size() - 1);
                    irAlFinal();
                });
            }

            @Override
            public void onError(@NonNull Exception error) {
                mainHandler.post(() -> {
                    terminarEspera();
                    String msg = error.getMessage();
                    Toast.makeText(MainActivity.this,
                            msg != null ? msg : getString(R.string.error_sin_internet),
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void terminarEspera() {
        esperandoRespuesta = false;
        botonEnviar.setEnabled(true);
        adapter.setEscribiendo(false);
    }

    private void ocultarSugerencias() {
        if (sugerencias != null) {
            sugerencias.setVisibility(View.GONE);
        }
    }

    private void irAlFinal() {
        lista.post(() -> {
            int total = adapter.getItemCount();
            if (total > 0) {
                lista.smoothScrollToPosition(total - 1);
            }
        });
    }

    private void ocultarTeclado() {
        InputMethodManager imm =
                (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && campoMensaje != null) {
            imm.hideSoftInputFromWindow(campoMensaje.getWindowToken(), 0);
        }
    }

    // ------------------------------------------------- estado ante recreación

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        String[] roles = new String[mensajes.size()];
        String[] textos = new String[mensajes.size()];
        for (int i = 0; i < mensajes.size(); i++) {
            roles[i] = mensajes.get(i).getRol().name();
            textos[i] = mensajes.get(i).getTexto();
        }
        outState.putStringArray(ESTADO_ROLES, roles);
        outState.putStringArray(ESTADO_TEXTOS, textos);
    }

    private void restaurarConversacion(@NonNull Bundle estado) {
        String[] roles = estado.getStringArray(ESTADO_ROLES);
        String[] textos = estado.getStringArray(ESTADO_TEXTOS);
        if (roles == null || textos == null || roles.length != textos.length) {
            cargarLobby();
            return;
        }
        mensajes.clear();
        boolean hayMensajeUsuario = false;
        for (int i = 0; i < roles.length; i++) {
            ChatMessage.Rol rol = ChatMessage.Rol.valueOf(roles[i]);
            mensajes.add(new ChatMessage(rol, textos[i]));
            if (rol == ChatMessage.Rol.USUARIO) {
                hayMensajeUsuario = true;
            }
        }
        adapter.notifyDataSetChanged();
        // Si ya se había iniciado la conversación, no mostramos las sugerencias.
        if (hayMensajeUsuario) {
            ocultarSugerencias();
        }
        irAlFinal();
    }

    // --------------------------------------------------------- sesión

    /** Cierra la sesión y regresa a la pantalla de login. */
    private void cerrarSesion() {
        authManager.cerrarSesion();
        Toast.makeText(this, R.string.sesion_cerrada, Toast.LENGTH_SHORT).show();
        volverAlLogin();
    }

    private void volverAlLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (geminiClient != null) {
            geminiClient.shutdown();
        }
    }
}
