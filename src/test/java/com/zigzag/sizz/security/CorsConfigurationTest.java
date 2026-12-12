package com.zigzag.sizz.security;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.cors.DefaultCorsProcessor;

import static org.assertj.core.api.Assertions.assertThat;

class CorsConfigurationTest {

    @Test
    void preflightAllowsConfiguredOriginsAndRejectsOthers() throws Exception {
        var origins = List.of("http://192.168.1.50:5173",
                "https://sizz.cozcyt.gob.mx", "https://sizz.otrodominio.local");
        var source = new SecurityConfig().corsConfigurationSource(origins);

        for (var origin : origins) {
            var request = preflight(origin);
            var response = new MockHttpServletResponse();
            assertThat(new DefaultCorsProcessor().processRequest(
                    source.getCorsConfiguration(request), request, response)).isTrue();
            assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo(origin);
            assertThat(response.getHeader("Access-Control-Allow-Credentials")).isEqualTo("true");
        }

        var request = preflight("https://untrusted.example");
        var response = new MockHttpServletResponse();
        assertThat(new DefaultCorsProcessor().processRequest(
                source.getCorsConfiguration(request), request, response)).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    private MockHttpServletRequest preflight(String origin) {
        var request = new MockHttpServletRequest("OPTIONS", "/api/auth/login");
        request.addHeader("Origin", origin);
        request.addHeader("Access-Control-Request-Method", "POST");
        request.addHeader("Access-Control-Request-Headers", "authorization,content-type");
        return request;
    }
}
