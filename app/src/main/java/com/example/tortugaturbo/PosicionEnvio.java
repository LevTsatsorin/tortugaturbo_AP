package com.example.tortugaturbo;

import com.google.firebase.Timestamp;

import java.util.List;

final class PosicionEnvio {
    private PosicionEnvio() {
    }

    static double fraccion(long inicioMs, long finMs, long refMs) {
        if (finMs <= inicioMs) {
            return 1;
        }
        double f = (double) (refMs - inicioMs) / (finMs - inicioMs);
        return Math.max(0, Math.min(1, f));
    }

    static double[] punto(Ciudad origen, Ciudad destino, double f) {
        double y0 = mercator(origen.getLat());
        double y1 = mercator(destino.getLat());
        double y = y0 + (y1 - y0) * f;
        double lat = Math.toDegrees(2 * Math.atan(Math.exp(y)) - Math.PI / 2);
        double lng = origen.getLng() + (destino.getLng() - origen.getLng()) * f;
        return new double[]{lat, lng};
    }

    static double[] calcular(Envio e, long ahoraMs) {
        Ciudad o = e.getOrigen() == null ? null : valida(e.getOrigen());
        Ciudad d = e.getDestino() == null ? null : valida(e.getDestino());
        EstadoEnvio estado = e.getEstado() == null ? null : estadoValido(e.getEstado());
        if (o == null || d == null || estado == null || estado == EstadoEnvio.CANCELADO) {
            return null;
        }
        switch (estado) {
            case CREADO:
            case RETIRADO:
            case EN_CENTRO_ORIGEN:
                return punto(o, d, 0);
            case EN_TRANSITO:
                return punto(o, d, fraccionTransito(e, ahoraMs));
            default:
                return punto(o, d, 1);
        }
    }

    static boolean enMovimiento(Envio e) {
        return EstadoEnvio.EN_TRANSITO.name().equals(e.getEstado()) && !e.isPausado();
    }

    private static double fraccionTransito(Envio e, long ahoraMs) {
        Timestamp inicio = ultimaFecha(e.getEventos());
        Timestamp fin = e.getProximoPasoEn();
        if (inicio == null || fin == null) {
            return 0.5;
        }
        long ref = ahoraMs;
        if (e.isPausado()) {
            if (e.getActualizadoEn() == null) {
                return 0.5;
            }
            ref = e.getActualizadoEn().toDate().getTime();
        }
        return fraccion(inicio.toDate().getTime(), fin.toDate().getTime(), ref);
    }

    private static Timestamp ultimaFecha(List<EventoEnvio> eventos) {
        if (eventos == null || eventos.isEmpty()) {
            return null;
        }
        EventoEnvio ultimo = eventos.get(eventos.size() - 1);
        return ultimo == null ? null : ultimo.getFecha();
    }

    private static double mercator(double latGrados) {
        return Math.log(Math.tan(Math.PI / 4 + Math.toRadians(latGrados) / 2));
    }

    private static Ciudad valida(String nombre) {
        try {
            return Ciudad.valueOf(nombre);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static EstadoEnvio estadoValido(String nombre) {
        try {
            return EstadoEnvio.valueOf(nombre);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
