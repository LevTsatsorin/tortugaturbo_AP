package com.example.tortugaturbo;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.annotation.SuppressLint;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.firestore.ListenerRegistration;
import com.mapbox.geojson.Point;
import com.mapbox.maps.CameraOptions;
import com.mapbox.maps.EdgeInsets;
import com.mapbox.maps.MapView;
import com.mapbox.maps.Style;
import com.mapbox.maps.extension.localization.StyleInterfaceExtensionKt;
import com.mapbox.maps.extension.style.layers.properties.generated.IconAnchor;
import com.mapbox.maps.plugin.annotation.AnnotationPlugin;
import com.mapbox.maps.plugin.annotation.AnnotationsUtils;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotation;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationManager;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationManagerKt;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationOptions;
import com.mapbox.maps.plugin.annotation.generated.PolylineAnnotationManager;
import com.mapbox.maps.plugin.annotation.generated.PolylineAnnotationManagerKt;
import com.mapbox.maps.plugin.annotation.generated.PolylineAnnotationOptions;
import com.mapbox.maps.plugin.scalebar.ScaleBarUtils;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import kotlin.Unit;

public class EnvioDetalleActivity extends AppCompatActivity {

    private static final Locale AR = new Locale("es", "AR");

    private String tracking;
    private Envio envio;
    private ListenerRegistration escucha;
    private ListenerRegistration escuchaSesion;
    private Bitmap qr;
    private boolean ocupado;
    private boolean eliminando;
    private AlertDialog dialogo;
    private MaterialToolbar toolbar;
    private Chip chipEstado;
    private LinearProgressIndicator progreso;
    private TextView textoPaso;
    private TextView textoRuta;
    private TextView textoServicio;
    private TextView textoProximo;
    private TextView textoEtiqueta;
    private ImageView imagenQr;
    private LinearLayout timeline;
    private View cardAcciones;
    private View filaOperador;
    private Button botonEditar;
    private Button botonCancelar;
    private Button botonEliminar;
    private Button botonPausar;
    private Button botonAvanzar;
    private View cardMapa;
    private MapView mapa;
    private PointAnnotationManager marcadores;
    private PolylineAnnotationManager lineas;
    private PointAnnotation paquete;
    private String rutaMapa;
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable tic = new Runnable() {
        @Override
        public void run() {
            if (isFinishing() || isDestroyed() || envio == null) {
                return;
            }
            moverPaquete();
            programarTic();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
        if (Sesion.actual() == null) {
            startActivity(new Intent(this, LoginActivity.class).putExtra("ENVIO_ID", getIntent().getStringExtra("ENVIO_ID")));
            finish();
            return;
        }
        tracking = getIntent().getStringExtra("ENVIO_ID");
        if (tracking == null || tracking.isEmpty()) {
            finish();
            return;
        }
        setContentView(R.layout.activity_envio_detalle);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        toolbar = findViewById(R.id.detalleTracking);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setTitle(tracking);
        chipEstado = findViewById(R.id.detalleEstado);
        progreso = findViewById(R.id.detalleProgreso);
        textoPaso = findViewById(R.id.detallePaso);
        textoRuta = findViewById(R.id.detalleRuta);
        textoServicio = findViewById(R.id.detalleServicioPrecio);
        textoProximo = findViewById(R.id.detalleProximo);
        textoEtiqueta = findViewById(R.id.detalleEtiquetaTracking);
        imagenQr = findViewById(R.id.detalleQr);
        timeline = findViewById(R.id.detalleTimeline);
        cardAcciones = findViewById(R.id.cardAcciones);
        filaOperador = findViewById(R.id.filaOperador);
        botonEditar = findViewById(R.id.botonEditar);
        botonCancelar = findViewById(R.id.botonCancelar);
        botonEliminar = findViewById(R.id.botonEliminar);
        botonPausar = findViewById(R.id.botonPausar);
        botonAvanzar = findViewById(R.id.botonAvanzar);
        prepararMapa();
        textoEtiqueta.setText(tracking);
        botonEditar.setOnClickListener(v -> startActivity(new Intent(this, EnvioFormActivity.class)
                .putExtra("ENVIO_ID", tracking)));
        botonCancelar.setOnClickListener(v -> confirmarCancelar());
        botonEliminar.setOnClickListener(v -> confirmarEliminar());
        botonPausar.setOnClickListener(v -> enviar(r -> {
            if (envio.isPausado()) {
                EnviosFirestore.reanudar(envio, r);
            } else {
                EnviosFirestore.pausar(envio, r);
            }
        }, envio.isPausado() ? R.string.detalle_reanudado : R.string.detalle_pausado));
        botonAvanzar.setOnClickListener(v -> enviar(r -> EnviosFirestore.avanzar(envio, r), R.string.detalle_avanzado));
        generarQr();
    }

    @SuppressLint("ClickableViewAccessibility")
    private void prepararMapa() {
        cardMapa = findViewById(R.id.cardMapa);
        mapa = findViewById(R.id.detalleMapa);
        mapa.getMapboxMap().loadStyle(Style.DARK, estilo -> StyleInterfaceExtensionKt.localizeLabels(estilo, AR));
        ScaleBarUtils.getScaleBar(mapa).setEnabled(false);
        AnnotationPlugin anotaciones = AnnotationsUtils.getAnnotations(mapa);
        lineas = PolylineAnnotationManagerKt.createPolylineAnnotationManager(anotaciones, null);
        marcadores = PointAnnotationManagerKt.createPointAnnotationManager(anotaciones, null);
        mapa.setOnTouchListener((v, ev) -> {
            int accion = ev.getActionMasked();
            if (accion == MotionEvent.ACTION_DOWN) {
                v.getParent().requestDisallowInterceptTouchEvent(true);
            } else if (accion == MotionEvent.ACTION_UP || accion == MotionEvent.ACTION_CANCEL) {
                v.getParent().requestDisallowInterceptTouchEvent(false);
            }
            return false;
        });
    }

    private void mostrarMapa(Envio e) {
        Ciudad origen;
        Ciudad destino;
        try {
            origen = Ciudad.valueOf(e.getOrigen());
            destino = Ciudad.valueOf(e.getDestino());
        } catch (IllegalArgumentException | NullPointerException ex) {
            cardMapa.setVisibility(View.GONE);
            return;
        }
        cardMapa.setVisibility(View.VISIBLE);
        String ruta = origen.name() + ">" + destino.name();
        if (!ruta.equals(rutaMapa)) {
            rutaMapa = ruta;
            marcadores.deleteAll();
            lineas.deleteAll();
            paquete = null;
            Point a = Point.fromLngLat(origen.getLng(), origen.getLat());
            Point b = Point.fromLngLat(destino.getLng(), destino.getLat());
            List<Point> puntos = Arrays.asList(a, b);
            lineas.create(new PolylineAnnotationOptions().withPoints(puntos)
                    .withLineColor(ContextCompat.getColor(this, R.color.turbo_naranja)).withLineWidth(4.0));
            marcadores.create(new PointAnnotationOptions().withPoint(a).withIconAnchor(IconAnchor.BOTTOM)
                    .withIconImage(icono(R.drawable.ic_place, R.color.tortuga_verde)));
            marcadores.create(new PointAnnotationOptions().withPoint(b).withIconAnchor(IconAnchor.BOTTOM)
                    .withIconImage(icono(R.drawable.ic_place, R.color.turbo_amarillo)));
            double borde = 48 * getResources().getDisplayMetrics().density;
            mapa.getMapboxMap().cameraForCoordinates(puntos, new CameraOptions.Builder().build(),
                    new EdgeInsets(borde, borde, borde, borde), null, null, camara -> {
                        if (!isFinishing() && !isDestroyed()) {
                            mapa.getMapboxMap().setCamera(camara);
                        }
                        return Unit.INSTANCE;
                    });
        }
        moverPaquete();
        programarTic();
    }

    private void moverPaquete() {
        double[] p = PosicionEnvio.calcular(envio, System.currentTimeMillis());
        if (p == null) {
            if (paquete != null) {
                marcadores.delete(paquete);
                paquete = null;
            }
            return;
        }
        Point punto = Point.fromLngLat(p[1], p[0]);
        if (paquete == null) {
            paquete = marcadores.create(new PointAnnotationOptions().withPoint(punto)
                    .withIconImage(insignia()));
        } else {
            paquete.setPoint(punto);
            marcadores.update(paquete);
        }
    }

    private void programarTic() {
        reloj.removeCallbacks(tic);
        if (envio != null && PosicionEnvio.enMovimiento(envio)) {
            reloj.postDelayed(tic, 1000);
        }
    }

    private Bitmap icono(int dibujo, int color) {
        Drawable d = ContextCompat.getDrawable(this, dibujo).mutate();
        d.setTint(ContextCompat.getColor(this, color));
        return dibujar(d, 32);
    }

    private Bitmap insignia() {
        return dibujar(ContextCompat.getDrawable(this, R.drawable.ic_marcador_paquete), 44);
    }

    private Bitmap dibujar(Drawable d, int dp) {
        int lado = Math.round(dp * getResources().getDisplayMetrics().density);
        Bitmap b = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, lado, lado);
        d.draw(new Canvas(b));
        return b;
    }

    private void generarQr() {
        AppExecutors.background().execute(() -> {
            Bitmap bitmap = QrGenerator.generar(tracking, 512);
            AppExecutors.main().post(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                qr = bitmap;
                imagenQr.setImageBitmap(qr);
            });
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (tracking == null || Sesion.actual() == null) {
            return;
        }
        if (envio != null) {
            moverPaquete();
            programarTic();
        }
        escuchaSesion = Sesion.vigilar(this, () -> {
            if (envio != null) {
                mostrar(envio);
            }
        });
        escucha = EnviosFirestore.escuchar(tracking, new Resultado<Envio>() {
            @Override
            public void ok(Envio e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (e == null) {
                    Toast.makeText(EnvioDetalleActivity.this, eliminando ? R.string.detalle_eliminado_ok : R.string.detalle_eliminado, Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                envio = e;
                mostrar(e);
            }

            @Override
            public void error(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(EnvioDetalleActivity.this, UsuariosFirestore.mensajeError(EnvioDetalleActivity.this, e), Toast.LENGTH_LONG).show();
                finish();
            }
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        reloj.removeCallbacks(tic);
        cerrarDialogo();
        if (escuchaSesion != null) {
            escuchaSesion.remove();
            escuchaSesion = null;
        }
        if (escucha != null) {
            escucha.remove();
            escucha = null;
        }
    }

    private void cerrarDialogo() {
        if (dialogo != null) {
            dialogo.dismiss();
            dialogo = null;
        }
    }

    private void mostrar(Envio e) {
        EstadoEnvio estado;
        try {
            estado = e.getEstadoEnum();
        } catch (IllegalArgumentException ex) {
            estado = null;
        }
        if (estado == null) {
            cardAcciones.setVisibility(View.GONE);
            return;
        }
        if (estado.esFinal()) {
            cerrarDialogo();
        }
        int color = ContextCompat.getColor(this, estado.getColor());
        chipEstado.setText(estado.getEtiqueta());
        chipEstado.setChipBackgroundColor(ColorStateList.valueOf(color));
        boolean cancelado = estado == EstadoEnvio.CANCELADO;
        int paso = estado.getPaso();
        progreso.setProgress(paso);
        progreso.setIndicatorColor(ContextCompat.getColor(this, cancelado ? R.color.estado_cancelado : R.color.white));
        textoPaso.setText(getString(R.string.detalle_paso, paso));

        textoRuta.setText(getString(R.string.detalle_ruta,
                Notificador.etiquetaCiudad(this, e.getOrigen()), Notificador.etiquetaCiudad(this, e.getDestino()),
                NumberFormat.getIntegerInstance(AR).format(e.getDistanciaKm())));
        NumberFormat moneda = NumberFormat.getCurrencyInstance(AR);
        moneda.setMaximumFractionDigits(0);
        String servicio = "";
        try {
            servicio = getString(e.getServicioEnum().getEtiqueta());
        } catch (IllegalArgumentException | NullPointerException ex) {
        }
        textoServicio.setText(getString(R.string.detalle_servicio_precio, servicio, moneda.format(e.getPrecio()),
                getResources().getQuantityString(R.plurals.detalle_dias, e.getDiasEstimados(), e.getDiasEstimados())));

        String proximo = Notificador.textoProximo(this, e, estado);
        textoProximo.setVisibility(proximo == null ? View.GONE : View.VISIBLE);
        textoProximo.setText(proximo);

        mostrarMapa(e);
        mostrarTimeline(e);
        aplicarBotones(e, estado);
    }

    private void mostrarTimeline(Envio e) {
        timeline.removeAllViews();
        List<EventoEnvio> eventos = e.getEventos();
        if (eventos == null) {
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(this);
        SimpleDateFormat formato = new SimpleDateFormat("dd/MM HH:mm", AR);
        for (int i = eventos.size() - 1; i >= 0; i--) {
            EventoEnvio ev = eventos.get(i);
            View fila = inflater.inflate(R.layout.item_evento, timeline, false);
            ((TextView) fila.findViewById(R.id.eventoFecha)).setText(ev.getFecha() == null ? "" : formato.format(ev.getFecha().toDate()));
            ((TextView) fila.findViewById(R.id.eventoTexto)).setText(Notificador.textoEvento(this, e, ev));
            TextView ciudad = fila.findViewById(R.id.eventoCiudad);
            String etiqueta = Notificador.etiquetaCiudad(this, ev.getCiudad());
            ciudad.setVisibility(etiqueta == null ? View.GONE : View.VISIBLE);
            ciudad.setText(etiqueta);
            if (i == eventos.size() - 1) {
                fila.findViewById(R.id.eventoPunto).setBackgroundTintList(
                        ColorStateList.valueOf(ContextCompat.getColor(this, R.color.turbo_naranja)));
            }
            timeline.addView(fila);
        }
    }

    private void aplicarBotones(Envio e, EstadoEnvio estado) {
        Usuario u = Sesion.actual();
        boolean duenio = u != null && e.getClienteUid() != null && e.getClienteUid().equals(u.getUid());
        boolean oper = Sesion.esOperador();
        boolean fin = estado.esFinal();
        boolean cancelable = !fin && (oper || duenio);
        boolean eliminable = oper || (duenio && (estado == EstadoEnvio.CREADO
                || estado == EstadoEnvio.ENTREGADO || estado == EstadoEnvio.CANCELADO));
        boolean editable = EnvioFormActivity.puedeEditar(estado, oper, duenio);
        botonEditar.setVisibility(editable ? View.VISIBLE : View.GONE);
        botonCancelar.setVisibility(cancelable ? View.VISIBLE : View.GONE);
        botonEliminar.setVisibility(eliminable ? View.VISIBLE : View.GONE);
        boolean pausable = oper && !fin;
        filaOperador.setVisibility(pausable ? View.VISIBLE : View.GONE);
        botonPausar.setText(e.isPausado() ? R.string.detalle_reanudar : R.string.detalle_pausar);
        botonAvanzar.setVisibility(e.isPausado() ? View.GONE : View.VISIBLE);
        cardAcciones.setVisibility(editable || cancelable || eliminable || pausable ? View.VISIBLE : View.GONE);
        habilitar();
    }

    private void habilitar() {
        botonEditar.setEnabled(!ocupado);
        botonCancelar.setEnabled(!ocupado);
        botonEliminar.setEnabled(!ocupado);
        botonPausar.setEnabled(!ocupado);
        botonAvanzar.setEnabled(!ocupado);
    }

    private void enviar(Consumer<Resultado<Void>> escritura, int aviso) {
        enviar(escritura, aviso, null);
    }

    private void enviar(Consumer<Resultado<Void>> escritura, int aviso, Runnable alOk) {
        if (envio == null || ocupado) {
            return;
        }
        ocupado = true;
        habilitar();
        escritura.accept(new Resultado<Void>() {
            @Override
            public void ok(Void v) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                ocupado = false;
                habilitar();
                if (alOk != null) {
                    alOk.run();
                } else {
                    Snackbar.make(findViewById(R.id.main), aviso, Snackbar.LENGTH_SHORT).show();
                }
            }

            @Override
            public void error(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                ocupado = false;
                eliminando = false;
                habilitar();
                Snackbar.make(findViewById(R.id.main), UsuariosFirestore.mensajeError(EnvioDetalleActivity.this, e), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void confirmarCancelar() {
        cerrarDialogo();
        dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.detalle_cancelar_titulo)
                .setMessage(R.string.detalle_cancelar_mensaje)
                .setNegativeButton(R.string.accion_volver, null)
                .setPositiveButton(R.string.detalle_cancelar_confirmar,
                        (d, w) -> enviar(r -> EnviosFirestore.cancelar(this, envio, r), R.string.detalle_cancelado))
                .show();
    }

    private void confirmarEliminar() {
        cerrarDialogo();
        dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.detalle_eliminar_titulo)
                .setMessage(R.string.detalle_eliminar_mensaje)
                .setNegativeButton(R.string.accion_volver, null)
                .setPositiveButton(R.string.detalle_eliminar_confirmar,
                        (d, w) -> {
                            eliminando = true;
                            enviar(r -> EnviosFirestore.eliminar(this, envio, r), R.string.detalle_eliminado_ok, () -> {
                                Toast.makeText(this, R.string.detalle_eliminado_ok, Toast.LENGTH_LONG).show();
                                finish();
                            });
                        })
                .show();
    }
}
