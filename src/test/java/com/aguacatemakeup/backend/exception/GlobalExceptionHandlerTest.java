package com.aguacatemakeup.backend.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Verifica que cada excepción se convierta en un JSON con código y mensaje.
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @RestController
    static class ControladorDePrueba {

        @GetMapping("/prueba/datos-invalidos")
        String datosInvalidos() {
            throw new IllegalArgumentException("El correo electrónico ya está registrado.");
        }

        @GetMapping("/prueba/credenciales")
        String credenciales() {
            throw new BadCredentialsException("Correo o contraseña incorrectos.");
        }

        @GetMapping("/prueba/desactivada")
        String desactivada() {
            throw new DisabledException("La cuenta se encuentra desactivada.");
        }

        @GetMapping("/prueba/sin-rol")
        String sinRol() {
            throw new IllegalStateException("No se encontró el rol Cliente en la base de datos.");
        }

        @GetMapping("/prueba/regla-negocio")
        String reglaNegocio() {
            throw new RuntimeException("El SKU ya está registrado");
        }

        @GetMapping("/prueba/inesperado")
        String inesperado() {
            throw new NullPointerException("detalle interno que no debe mostrarse");
        }

        @GetMapping("/prueba/numero/{id}")
        String numero(@PathVariable Long id) {
            return "ok " + id;
        }
    }

    @BeforeEach
    void preparar() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ControladorDePrueba())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void datosInvalidosDevuelve400ConMensaje() throws Exception {
        mockMvc.perform(get("/prueba/datos-invalidos"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El correo electrónico ya está registrado."));
    }

    @Test
    void credencialesIncorrectasDevuelve401() throws Exception {
        mockMvc.perform(get("/prueba/credenciales"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Correo o contraseña incorrectos."));
    }

    @Test
    void cuentaDesactivadaDevuelve403() throws Exception {
        mockMvc.perform(get("/prueba/desactivada"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("La cuenta se encuentra desactivada."));
    }

    @Test
    void faltaRolClienteDevuelve500ConMensaje() throws Exception {
        mockMvc.perform(get("/prueba/sin-rol"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("No se encontró el rol Cliente en la base de datos."));
    }

    @Test
    void reglaDeNegocioDevuelve400() throws Exception {
        mockMvc.perform(get("/prueba/regla-negocio"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El SKU ya está registrado"));
    }

    @Test
    void errorInesperadoNoExponeDetalle() throws Exception {
        mockMvc.perform(get("/prueba/inesperado"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Error interno del servidor."));
    }

    @Test
    void parametroConTipoIncorrectoDevuelve400() throws Exception {
        mockMvc.perform(get("/prueba/numero/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }
}
