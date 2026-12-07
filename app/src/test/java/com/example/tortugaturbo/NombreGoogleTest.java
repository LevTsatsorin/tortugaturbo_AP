package com.example.tortugaturbo;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

public class NombreGoogleTest {

    @Test
    public void nombreYApellido() {
        assertArrayEquals(new String[]{"Lev", "Tsatsorin"}, LoginActivity.separarNombre("Lev Tsatsorin"));
    }

    @Test
    public void apellidoCompuestoConEspacios() {
        assertArrayEquals(new String[]{"Ana", "María López"}, LoginActivity.separarNombre("  Ana María López "));
    }

    @Test
    public void unaSolaPalabra() {
        assertArrayEquals(new String[]{"Cher", ""}, LoginActivity.separarNombre("Cher"));
    }

    @Test
    public void nulo() {
        assertArrayEquals(new String[]{"", ""}, LoginActivity.separarNombre(null));
    }
}
