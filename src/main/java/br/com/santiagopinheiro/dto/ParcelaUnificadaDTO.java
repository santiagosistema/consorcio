package br.com.santiagopinheiro.dto;

import java.time.LocalDate;
import java.time.YearMonth;

public record ParcelaUnificadaDTO(
        YearMonth mesReferencia,
        String situacao,
        double valorSomado,
        LocalDate dataPagamento
) {
}
