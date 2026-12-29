package fr.unilim.pokemon.encheres.rest.dto;

import fr.unilim.pokemon.encheres.modele.Mise;

import java.time.OffsetDateTime;

public record MiseDTO(Long id, Long utilisateurId, int montant, OffsetDateTime date) {

    public static MiseDTO de(Mise mise) {
        return mise == null ? null : new MiseDTO(mise.id, mise.utilisateurId, mise.montant, mise.date);
    }
}
