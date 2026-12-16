package com.duoc.msbff;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// Usa src/test/resources/application-test.properties (valores falsos)
@SpringBootTest
@ActiveProfiles("test")
class MsBffApplicationTests {

    @Test
    void contextLoads() {
    }
}