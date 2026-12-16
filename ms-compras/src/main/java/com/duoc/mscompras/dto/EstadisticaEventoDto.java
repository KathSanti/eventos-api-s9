package com.duoc.mscompras.dto;

import java.math.BigDecimal;

public record EstadisticaEventoDto(
        String evento,
        long totalCompras,
        long entradasVendidas,
        BigDecimal ingresosTotales) {}