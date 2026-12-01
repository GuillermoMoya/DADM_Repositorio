package co.edu.unal.reto11_chef;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import co.edu.unal.reto11_chef.auth.AuthManager;
import co.edu.unal.reto11_chef.auth.UsuarioAutenticado;

/**
 * Pantalla de inicio de sesión (Reto 12).
 *
 * <p>Delegamos la autenticación en Google a través de Firebase. La app no pide
 * ni guarda contraseñas: al tocar "Continuar con Google" el sistema muestra la
 * hoja de cuentas de Google, que es quien solicita las credenciales. Según el
 * resultado se muestra un mensaje de éxito o de fallo.</p>
 *
 * <p>Si ya existe una sesión activa, se salta directamente al chat.</p>
 */
public class LoginActivity extends AppCompatActivity {

    private AuthManager authManager;
    private LinearLayout botonGoogle;
    private ProgressBar progreso;
    private TextView mensajeEstado;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        authManager = new AuthManager(this);

        // Si ya hay sesión, entrar directo al chat.
        if (authManager.haySesionActiva()) {
            irAlChat();
            return;
        }

        setContentView(R.layout.activity_login);

        botonGoogle = findViewById(R.id.boton_google);
        progreso = findViewById(R.id.progreso);
        mensajeEstado = findViewById(R.id.mensaje_estado);

        botonGoogle.setOnClickListener(v -> iniciarLogin());
    }

    private void iniciarLogin() {
        mostrarCargando(true);
        authManager.iniciarSesionConGoogle(this, new AuthManager.LoginCallback() {
            @Override
            public void onSuccess(@NonNull UsuarioAutenticado usuario) {
                mostrarCargando(false);
                String nombre = usuario.getPrimerNombre().isEmpty()
                        ? usuario.getCorreo()
                        : usuario.getPrimerNombre();
                mostrarMensaje(getString(R.string.login_exito, nombre), true);
                // Pequeña pausa para que se vea el mensaje de éxito y luego entrar.
                mensajeEstado.postDelayed(LoginActivity.this::irAlChat, 900);
            }

            @Override
            public void onError(@NonNull String mensaje) {
                mostrarCargando(false);
                mostrarMensaje(getString(R.string.login_fallo, mensaje), false);
            }
        });
    }

    private void mostrarCargando(boolean cargando) {
        progreso.setVisibility(cargando ? View.VISIBLE : View.GONE);
        botonGoogle.setEnabled(!cargando);
        botonGoogle.setAlpha(cargando ? 0.5f : 1f);
        if (cargando) {
            mostrarMensaje(getString(R.string.login_cargando), true);
        }
    }

    private void mostrarMensaje(@NonNull String texto, boolean positivo) {
        mensajeEstado.setVisibility(View.VISIBLE);
        mensajeEstado.setText(texto);
        mensajeEstado.setTextColor(positivo
                ? getColor(R.color.accent_green)
                : Color.parseColor("#C62828"));
    }

    private void irAlChat() {
        Intent intent = new Intent(this, MainActivity.class);
        startActivity(intent);
        finish();
    }
}
