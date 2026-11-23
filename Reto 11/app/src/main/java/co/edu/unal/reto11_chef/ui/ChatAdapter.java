package co.edu.unal.reto11_chef.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import co.edu.unal.reto11_chef.R;
import co.edu.unal.reto11_chef.data.ChatMessage;

/**
 * Adaptador del {@link RecyclerView} que pinta la conversación con el asistente
 * de cocina. Usa tres tipos de vista: mensaje del usuario (burbuja a la
 * derecha), mensaje del asistente (burbuja a la izquierda con avatar) y un
 * indicador de "escribiendo…" que se muestra mientras se espera la respuesta.
 */
public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TIPO_USUARIO = 0;
    private static final int TIPO_ASISTENTE = 1;
    private static final int TIPO_ESCRIBIENDO = 2;

    private final List<ChatMessage> mensajes;
    private boolean escribiendo = false;

    public ChatAdapter(@NonNull List<ChatMessage> mensajes) {
        this.mensajes = mensajes;
    }

    /** Activa o desactiva el indicador de "escribiendo…" al final de la lista. */
    public void setEscribiendo(boolean activo) {
        if (this.escribiendo == activo) {
            return;
        }
        this.escribiendo = activo;
        if (activo) {
            notifyItemInserted(getItemCount() - 1);
        } else {
            notifyItemRemoved(mensajes.size());
        }
    }

    public boolean estaEscribiendo() {
        return escribiendo;
    }

    @Override
    public int getItemViewType(int position) {
        if (escribiendo && position == mensajes.size()) {
            return TIPO_ESCRIBIENDO;
        }
        return mensajes.get(position).esUsuario() ? TIPO_USUARIO : TIPO_ASISTENTE;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        switch (viewType) {
            case TIPO_USUARIO:
                return new MensajeViewHolder(
                        inflater.inflate(R.layout.item_mensaje_usuario, parent, false));
            case TIPO_ESCRIBIENDO:
                return new EscribiendoViewHolder(
                        inflater.inflate(R.layout.item_escribiendo, parent, false));
            default:
                return new MensajeViewHolder(
                        inflater.inflate(R.layout.item_mensaje_asistente, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof MensajeViewHolder) {
            ((MensajeViewHolder) holder).bind(mensajes.get(position));
        }
        // El indicador de "escribiendo…" no necesita datos.
    }

    @Override
    public int getItemCount() {
        return mensajes.size() + (escribiendo ? 1 : 0);
    }

    /** Holder para los mensajes de usuario y de asistente. */
    static class MensajeViewHolder extends RecyclerView.ViewHolder {
        private final TextView texto;

        MensajeViewHolder(@NonNull View itemView) {
            super(itemView);
            texto = itemView.findViewById(R.id.texto_mensaje);
        }

        void bind(@NonNull ChatMessage mensaje) {
            if (mensaje.esUsuario()) {
                // El texto del usuario se muestra tal cual.
                texto.setText(mensaje.getTexto());
            } else {
                // El asistente responde en Markdown: se interpreta y da formato.
                texto.setText(MarkdownRenderer.render(mensaje.getTexto()));
            }
        }
    }

    /** Holder vacío para el indicador de "escribiendo…". */
    static class EscribiendoViewHolder extends RecyclerView.ViewHolder {
        EscribiendoViewHolder(@NonNull View itemView) {
            super(itemView);
        }
    }
}
