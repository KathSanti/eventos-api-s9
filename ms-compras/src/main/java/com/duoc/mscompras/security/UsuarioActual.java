package com.duoc.mscompras.security;

import java.util.List;

import org.springframework.security.oauth2.jwt.Jwt;

// Usuario actual extraído del token de Entra ID

public record UsuarioActual(String id, List<String> roles) {

    public static final String ADMIN = "ADMIN";
    public static final String CLIENTE = "CLIENTE";

    public static UsuarioActual desde(Jwt jwt) {
        String oid = jwt.getClaimAsString("oid");
        String id = (oid != null) ? oid : jwt.getSubject();

        List<String> roles = jwt.getClaimAsStringList("roles");
        return new UsuarioActual(id, roles != null ? List.copyOf(roles) : List.of());
    }

    public boolean esAdmin() {
        return roles.contains(ADMIN);
    }
}
