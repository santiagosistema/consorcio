package br.com.santiagopinheiro.dto;

public record CotaMeuConsorcioDTO(
        Integer numeroCota,
        String situacao,
        double percentual,
        double valor
) {
}
