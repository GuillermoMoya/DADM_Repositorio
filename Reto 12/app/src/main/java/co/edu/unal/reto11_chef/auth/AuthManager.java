package co.edu.unal.reto11_chef.auth;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

import java.util.concurrent.Executor;

import co.edu.unal.reto11_chef.BuildConfig;

/**
 * Gestiona el inicio de sesión <b>delegado</b> en Google a través de Firebase
 * Authentication.
 *
 * <p>Flujo (la app nunca ve ni almacena contraseñas):</p>
 * <ol>
 *   <li>Se pide a <b>Credential Manager</b> una credencial de Google; el sistema
 *       muestra la hoja de cuentas de Google, que es quien pide las
 *       credenciales.</li>
 *   <li>Google devuelve un <b>ID token</b> firmado.</li>
 *   <li>Ese token se cambia por una credencial de Firebase
 *       ({@link GoogleAuthProvider}) y se inicia sesión en Firebase.</li>
 * </ol>
 */
public class AuthManager {

    private static final String TAG = "AuthManager";

    /** Resultado del inicio de sesión, siempre entregado en el hilo principal. */
    public interface LoginCallback {
        void onSuccess(@NonNull UsuarioAutenticado usuario);

        void onError(@NonNull String mensaje);
    }

    private final Context context;
    private final FirebaseAuth firebaseAuth;
    private final CredentialManager credentialManager;
    private final Executor mainExecutor;

    public AuthManager(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.credentialManager = CredentialManager.create(this.context);
        this.mainExecutor = androidx.core.content.ContextCompat.getMainExecutor(this.context);
    }

    /** ¿Hay una sesión activa? */
    public boolean haySesionActiva() {
        return firebaseAuth.getCurrentUser() != null;
    }

    /** Devuelve el usuario actual o {@code null} si no hay sesión. */
    @Nullable
    public UsuarioAutenticado getUsuarioActual() {
        return aUsuario(firebaseAuth.getCurrentUser());
    }

    /**
     * Inicia el flujo de login con Google. Debe llamarse desde una
     * {@code Activity} porque el sistema necesita su contexto para mostrar la
     * hoja de selección de cuenta.
     */
    public void iniciarSesionConGoogle(@NonNull Context activityContext,
                                       @NonNull LoginCallback callback) {
        // Identificador web (OAuth) del proyecto Firebase. Lo genera Firebase al
        // habilitar Google como proveedor; se guarda en local.properties y se
        // expone mediante BuildConfig (no se sube a git).
        String webClientId = BuildConfig.DEFAULT_WEB_CLIENT_ID;
        if (webClientId == null || webClientId.isEmpty()
                || webClientId.startsWith("PON_AQUI")) {
            callback.onError("Falta configurar el Web Client ID de Google "
                    + "(DEFAULT_WEB_CLIENT_ID en local.properties).");
            return;
        }

        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                // false = permite elegir cualquier cuenta de Google del teléfono,
                // no solo las que ya usaron la app.
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        credentialManager.getCredentialAsync(
                activityContext,
                request,
                null,
                mainExecutor,
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        procesarCredencial(response, callback);
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        Log.e(TAG, "Error obteniendo credencial de Google", e);
                        callback.onError(traducirError(e));
                    }
                });
    }

    /** Extrae el ID token de la respuesta y autentica en Firebase. */
    private void procesarCredencial(@NonNull GetCredentialResponse response,
                                    @NonNull LoginCallback callback) {
        try {
            if (!(response.getCredential() instanceof androidx.credentials.CustomCredential)
                    || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                    .equals(response.getCredential().getType())) {
                callback.onError("No se recibió una credencial de Google válida.");
                return;
            }
            GoogleIdTokenCredential googleCredential =
                    GoogleIdTokenCredential.createFrom(response.getCredential().getData());
            String idToken = googleCredential.getIdToken();

            AuthCredential firebaseCredential =
                    GoogleAuthProvider.getCredential(idToken, null);
            firebaseAuth.signInWithCredential(firebaseCredential)
                    .addOnCompleteListener(mainExecutor, task -> {
                        if (task.isSuccessful()) {
                            UsuarioAutenticado usuario =
                                    aUsuario(firebaseAuth.getCurrentUser());
                            if (usuario != null) {
                                callback.onSuccess(usuario);
                            } else {
                                callback.onError("No se pudo obtener el usuario.");
                            }
                        } else {
                            String msg = task.getException() != null
                                    ? task.getException().getMessage()
                                    : "desconocido";
                            Log.e(TAG, "Firebase signInWithCredential falló: " + msg);
                            callback.onError("Falló la autenticación con Firebase.");
                        }
                    });
        } catch (Exception e) {
            Log.e(TAG, "Error procesando la credencial", e);
            callback.onError("No se pudo procesar la credencial de Google.");
        }
    }

    /** Cierra la sesión en Firebase y limpia el estado de credenciales. */
    public void cerrarSesion() {
        firebaseAuth.signOut();
        try {
            androidx.credentials.ClearCredentialStateRequest clearRequest =
                    new androidx.credentials.ClearCredentialStateRequest();
            credentialManager.clearCredentialStateAsync(
                    clearRequest,
                    null,
                    mainExecutor,
                    new CredentialManagerCallback<Void,
                            androidx.credentials.exceptions.ClearCredentialException>() {
                        @Override
                        public void onResult(Void unused) {
                            // Estado de credenciales limpiado.
                        }

                        @Override
                        public void onError(
                                @NonNull androidx.credentials.exceptions.ClearCredentialException e) {
                            Log.w(TAG, "No se pudo limpiar el estado de credenciales", e);
                        }
                    });
        } catch (Exception e) {
            Log.w(TAG, "Error al limpiar credenciales", e);
        }
    }

    @Nullable
    private UsuarioAutenticado aUsuario(@Nullable FirebaseUser user) {
        if (user == null) {
            return null;
        }
        String foto = user.getPhotoUrl() != null ? user.getPhotoUrl().toString() : null;
        return new UsuarioAutenticado(user.getDisplayName(), user.getEmail(), foto);
    }

    @NonNull
    private String traducirError(@NonNull GetCredentialException e) {
        String nombre = e.getClass().getSimpleName();
        if (nombre.contains("Cancel")) {
            return "Inicio de sesión cancelado.";
        }
        if (nombre.contains("NoCredential")) {
            return "No hay cuentas de Google disponibles en el dispositivo.";
        }
        return "No se pudo iniciar sesión con Google.";
    }
}
