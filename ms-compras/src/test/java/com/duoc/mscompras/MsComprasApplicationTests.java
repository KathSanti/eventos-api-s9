package com.duoc.mscompras;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// Revisa que la aplicación completa levante (con H2 y valores falsos de Entra ID)
@SpringBootTest
@ActiveProfiles("test")
class MsComprasApplicationTests {

    @Test
    void contextLoads() {
    }
}
