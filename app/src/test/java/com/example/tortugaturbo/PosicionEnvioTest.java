package com.example.tortugaturbo;

import static com.example.tortugaturbo.Ciudad.*;
import static com.example.tortugaturbo.PosicionEnvio.*;
import static org.junit.Assert.*;

import org.junit.Test;

public class PosicionEnvioTest {
    @Test public void fraccionMitad() { assertEquals(0.5, fraccion(1000, 3000, 2000), 0.0); }
    @Test public void fraccionRecortada() { assertEquals(0.0, fraccion(1000, 3000, 0), 0.0); assertEquals(1.0, fraccion(1000, 3000, 9000), 0.0); }
    @Test public void fraccionFinInvalido() { assertEquals(1.0, fraccion(1000, 1000, 500), 0.0); }
    @Test public void puntoExtremos() {
        assertArrayEquals(new double[]{-34.6037, -58.3816}, punto(BUENOS_AIRES, USHUAIA, 0), 1e-9);
        assertArrayEquals(new double[]{-54.8019, -68.3030}, punto(BUENOS_AIRES, USHUAIA, 1), 1e-9);
    }
    @Test public void puntoMitadMercator() {
        double[] p = punto(BUENOS_AIRES, USHUAIA, 0.5);
        assertEquals(-63.3423, p[1], 1e-9);
        assertTrue(p[0] < -34.6037 && p[0] > -54.8019);
        assertTrue(Math.abs(p[0] - (-44.7028)) > 0.1);
    }
}
