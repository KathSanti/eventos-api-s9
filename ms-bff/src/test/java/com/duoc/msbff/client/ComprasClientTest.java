package com.duoc.msbff.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

// El BFF llamando a ms-compras, sin un ms-compras real (MockRestServiceServer hace de servidor falso)
class ComprasClientTest {

    private MockRestServiceServer msComprasFalso;
    private ComprasClient cliente;

    @BeforeEach
    void preparar() {
        RestClient.Builder builder = RestClient.builder();
        msComprasFalso = MockRestServiceServer.bindTo(builder).build();
        cliente = new ComprasClient(builder, "http://ms-compras:8081");

        // Simula que Ana inició sesión: su token queda en el contexto de seguridad
        Jwt token = Jwt.withTokenValue("token-de-ana").header("alg", "none").claim("sub", "ana").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(token));
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void reenviaElTokenDelUsuarioAMsCompras() {
        msComprasFalso.expect(requestTo("http://ms-compras:8081/api/compras"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-de-ana"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThat(cliente.misCompras().getBody()).isEqualTo("[]");
        msComprasFalso.verify();
    }

    @Test
    void comprarEnviaElJsonTalCual() {
        String compra = "{\"nombreEvento\":\"Rock Fest\",\"cantidad\":2}";
        msComprasFalso.expect(requestTo("http://ms-compras:8081/api/compras"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body("{\"numeroResumen\":15}"));

        assertThat(cliente.comprar(compra).getStatusCode()).isEqualTo(HttpStatus.CREATED);   // 201
        msComprasFalso.verify();
    }

    @Test
    void siMsComprasRespondeErrorElBffRecibeElMismoCodigo() {
        msComprasFalso.expect(requestTo("http://ms-compras:8081/api/compras"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON).body("{\"mensaje\":\"El evento no existe\"}"));

        assertThatThrownBy(() -> cliente.comprar("{}"))
                .isInstanceOf(HttpClientErrorException.NotFound.class);   // el GlobalExceptionHandler lo devuelve como 404
    }
}