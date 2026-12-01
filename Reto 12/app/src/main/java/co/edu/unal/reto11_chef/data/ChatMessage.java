package co.edu.unal.reto11_chef.data;

import androidx.annotation.NonNull;

/**
 * Representa un mensaje dentro de la conversación con el asistente de cocina.
 *
 * <p>Un mensaje tiene un {@link Rol} (quién lo escribió) y un texto. La lista de
 * mensajes se usa tanto para pintar la conversación en pantalla como para
 * construir el historial que se envía a Gemini (memoria de la conversación).</p>
 */
public class ChatMessage {

    /** Quién emitió el mensaje. */
    public enum Rol {
        /** Mensaje escrito por la persona usuaria. */
        USUARIO,
        /** Respuesta generada por el asistente (Gemini). */
        ASISTENTE
    }

    private final Rol rol;
    private String texto;

    public ChatMessage(@NonNull Rol rol, @NonNull String texto) {
        this.rol = rol;
        this.texto = texto;
    }

    @NonNull
    public Rol getRol() {
        return rol;
    }

    @NonNull
    public String getTexto() {
        return texto;
    }

    public void setTexto(@NonNull String texto) {
        this.texto = texto;
    }

    public boolean esUsuario() {
        return rol == Rol.USUARIO;
    }
}
