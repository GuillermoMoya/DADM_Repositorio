package co.edu.unal.reto10_webservices;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import co.edu.unal.reto10_webservices.data.CoberturaClient;
import co.edu.unal.reto10_webservices.data.CoberturaItem;
import co.edu.unal.reto10_webservices.data.Estadisticas;
import co.edu.unal.reto10_webservices.ui.CoberturaAdapter;

/**
 * Pantalla única de la app. Permite buscar un municipio, consume el servicio
 * web del Catálogo de Datos Colombiano mediante {@link CoberturaClient}, muestra
 * un resumen estadístico de la cobertura y la lista de registros devueltos.
 */
public class MainActivity extends AppCompatActivity {

    private final CoberturaClient client = new CoberturaClient();
    private final CoberturaAdapter adapter = new CoberturaAdapter();

    private EditText inputMunicipio;
    private ProgressBar progress;
    private TextView textEstado;
    private TextView textTotal;
    private LinearLayout rowPorcentajes;

    // Vistas de cada columna de estadística (2G/3G/4G/5G).
    private TextView valor2g, valor3g, valor4g, valor5g;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        inputMunicipio = findViewById(R.id.inputMunicipio);
        progress = findViewById(R.id.progress);
        textEstado = findViewById(R.id.textEstado);
        textTotal = findViewById(R.id.textTotal);
        rowPorcentajes = findViewById(R.id.rowPorcentajes);
        ImageButton btnBuscar = findViewById(R.id.btnBuscar);

        configurarEstadisticas();

        RecyclerView recycler = findViewById(R.id.recyclerResultados);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setAdapter(adapter);

        btnBuscar.setOnClickListener(v -> buscar());
        inputMunicipio.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                buscar();
                return true;
            }
            return false;
        });
    }

    /** Asocia cada columna de la tarjeta de estadísticas con su etiqueta y color. */
    private void configurarEstadisticas() {
        valor2g = prepararColumna(R.id.stat2g, R.string.etiqueta_2g, R.color.tech_2g);
        valor3g = prepararColumna(R.id.stat3g, R.string.etiqueta_3g, R.color.tech_3g);
        valor4g = prepararColumna(R.id.stat4g, R.string.etiqueta_4g, R.color.tech_4g);
        valor5g = prepararColumna(R.id.stat5g, R.string.etiqueta_5g, R.color.tech_5g);
    }

    /** Configura la etiqueta/color de una columna incluida y devuelve su TextView de valor. */
    private TextView prepararColumna(int includeId, int etiquetaRes, int colorRes) {
        View columna = findViewById(includeId);
        TextView etiqueta = columna.findViewById(R.id.statEtiqueta);
        etiqueta.setText(etiquetaRes);
        etiqueta.setBackgroundTintList(ContextCompat.getColorStateList(this, colorRes));
        return columna.findViewById(R.id.statValor);
    }

    /** Lee el texto del buscador, valida y dispara la consulta al servicio web. */
    private void buscar() {
        String municipio = inputMunicipio.getText().toString().trim();
        if (municipio.isEmpty()) {
            mostrarEstado(getString(R.string.campo_vacio));
            return;
        }
        ocultarTeclado();
        mostrarCargando();

        client.buscarPorMunicipio(municipio, new CoberturaClient.Callback() {
            @Override
            public void onSuccess(@NonNull List<CoberturaItem> items) {
                if (items.isEmpty()) {
                    adapter.actualizar(items);
                    ocultarEstadisticas();
                    mostrarEstado(getString(R.string.sin_resultados));
                    return;
                }
                adapter.actualizar(items);
                mostrarEstadisticas(Estadisticas.calcular(items));
                mostrarLista();
            }

            @Override
            public void onError(@NonNull Exception error) {
                ocultarEstadisticas();
                mostrarEstado(getString(R.string.error_red));
            }
        });
    }

    // --------------------------------------------------------- estado visual

    private void mostrarCargando() {
        progress.setVisibility(View.VISIBLE);
        textEstado.setVisibility(View.GONE);
    }

    private void mostrarLista() {
        progress.setVisibility(View.GONE);
        textEstado.setVisibility(View.GONE);
    }

    private void mostrarEstado(@NonNull String mensaje) {
        progress.setVisibility(View.GONE);
        textEstado.setVisibility(View.VISIBLE);
        textEstado.setText(mensaje);
    }

    private void mostrarEstadisticas(@NonNull Estadisticas e) {
        textTotal.setText(getString(R.string.total_registros, e.getTotal()));
        valor2g.setText(e.porcentaje2g() + "%");
        valor3g.setText(e.porcentaje3g() + "%");
        valor4g.setText(e.porcentaje4g() + "%");
        valor5g.setText(e.porcentaje5g() + "%");
        rowPorcentajes.setVisibility(View.VISIBLE);
    }

    private void ocultarEstadisticas() {
        rowPorcentajes.setVisibility(View.GONE);
        textTotal.setText(getString(R.string.estadisticas_vacio));
    }

    private void ocultarTeclado() {
        InputMethodManager imm =
                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && getCurrentFocus() != null) {
            imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        }
    }

    @Override
    protected void onDestroy() {
        client.shutdown();
        super.onDestroy();
    }
}
