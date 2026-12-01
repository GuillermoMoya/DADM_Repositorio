package co.edu.unal.reto11_chef.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Datos públicos (no sensibles) del usuario que inició sesión mediante el
 * proveedor externo. La app <b>no</b> almacena contraseñas: solo conserva el
 * nombre, el correo y la foto que el proveedor devuelve tras autenticar.
 */
public class UsuarioAutenticado {

    private final String nombre;
    private final String correo;
    private final String fotoUrl;

    public UsuarioAutenticado(@Nullable String nombre,
                              @Nullable String correo,
                              @Nullable String fotoUrl) {
        this.nombre = nombre != null ? nombre : "";
        this.correo = correo != null ? correo : "";
        this.fotoUrl = fotoUrl != null ? fotoUrl : "";
    }

    @NonNull
    public String getNombre() {
        return nombre;
    }

    @NonNull
    public String getCorreo() {
        return correo;
    }

    @NonNull
    public String getFotoUrl() {
        return fotoUrl;
    }

    /** Primer nombre, útil para saludar en el chat ("¡Hola, Ana!"). */
    @NonNull
    public String getPrimerNombre() {
        if (nombre.isEmpty()) {
            return "";
        }
        int espacio = nombre.indexOf(' ');
        return espacio > 0 ? nombre.substring(0, espacio) : nombre;
    }
}
