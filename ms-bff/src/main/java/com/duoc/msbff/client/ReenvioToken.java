package com.duoc.msbff.client;

import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

// Token relay a cada llamada que hace el BFF le agrega el MISMO token que trajo el usuario.
// Así ms-compras y ms-resumenes saben quién es y qué rol tiene (y aplican su propia seguridad).
final class ReenvioToken {

    private ReenvioToken() {
    }

    static ClientHttpRequestInterceptor interceptor() {
        return (request, body, execution) -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth instanceof JwtAuthenticationToken jwt) {
                request.getHeaders().setBearerAuth(jwt.getToken().getTokenValue());
            }
            return execution.execute(request, body);
        };
    }
}