package co.edu.unal.reto10_webservices.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import co.edu.unal.reto10_webservices.R;
import co.edu.unal.reto10_webservices.data.CoberturaItem;

/**
 * Adaptador que muestra cada {@link CoberturaItem} como una tarjeta con el
 * centro poblado, el operador y chips de colores para las tecnologías
 * disponibles (2G/3G/4G/5G).
 */
public class CoberturaAdapter extends RecyclerView.Adapter<CoberturaAdapter.ViewHolder> {

    private final List<CoberturaItem> items = new ArrayList<>();

    /** Reemplaza el contenido de la lista y refresca la vista. */
    public void actualizar(@NonNull List<CoberturaItem> nuevos) {
        items.clear();
        items.addAll(nuevos);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_cobertura, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        h.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    /** Mantiene las referencias a las vistas de una tarjeta. */
    static class ViewHolder extends RecyclerView.ViewHolder {

        private final TextView centroPoblado;
        private final TextView ubicacion;
        private final TextView proveedor;
        private final TextView tecMax;
        private final TextView chip2g;
        private final TextView chip3g;
        private final TextView chip4g;
        private final TextView chip5g;

        ViewHolder(@NonNull View v) {
            super(v);
            centroPoblado = v.findViewById(R.id.textCentroPoblado);
            ubicacion = v.findViewById(R.id.textUbicacion);
            proveedor = v.findViewById(R.id.textProveedor);
            tecMax = v.findViewById(R.id.textTecMax);
            chip2g = v.findViewById(R.id.chip2g);
            chip3g = v.findViewById(R.id.chip3g);
            chip4g = v.findViewById(R.id.chip4g);
            chip5g = v.findViewById(R.id.chip5g);
        }

        void bind(@NonNull CoberturaItem item) {
            Context ctx = itemView.getContext();

            String nombre = item.getCentroPoblado().isEmpty()
                    ? item.getMunicipio() : item.getCentroPoblado();
            centroPoblado.setText(nombre);
            ubicacion.setText(item.getMunicipio() + " · " + item.getDepartamento());
            proveedor.setText(item.getProveedor());

            tecMax.setText(item.tecnologiaMaxima());
            tecMax.setBackgroundTintList(ContextCompat.getColorStateList(
                    ctx, colorDeTecnologia(item)));

            pintarChip(chip2g, item.tiene2g());
            pintarChip(chip3g, item.tiene3g());
            pintarChip(chip4g, item.tiene4g());
            pintarChip(chip5g, item.tiene5g());
        }

        /** Verde si la tecnología está disponible, gris si no. */
        private void pintarChip(@NonNull TextView chip, boolean disponible) {
            int color = disponible ? R.color.disponible : R.color.no_disponible;
            chip.setBackgroundTintList(ContextCompat.getColorStateList(
                    chip.getContext(), color));
            chip.setAlpha(disponible ? 1f : 0.55f);
        }

        /** Color del chip resumen según la tecnología más alta del registro. */
        private int colorDeTecnologia(@NonNull CoberturaItem item) {
            if (item.tiene5g()) {
                return R.color.tech_5g;
            }
            if (item.tiene4g()) {
                return R.color.tech_4g;
            }
            if (item.tiene3g()) {
                return R.color.tech_3g;
            }
            if (item.tiene2g()) {
                return R.color.tech_2g;
            }
            return R.color.tech_none;
        }
    }
}
