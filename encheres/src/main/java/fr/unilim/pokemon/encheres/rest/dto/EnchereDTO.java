package fr.unilim.pokemon.encheres.rest.dto;

import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;

import java.time.OffsetDateTime;

public record EnchereDTO(Long id, PokemonEnVenteDTO pokemon, OffsetDateTime dateFin, MiseDTO meilleureMise,
                         StatutEnchere statut, Long vendeurId, Long gagnantId, Integer montantDu,
                         OffsetDateTime echeancePaiement) {

    public static EnchereDTO de(Enchere e) {
        return new EnchereDTO(e.id, PokemonEnVenteDTO.de(e), e.dateFin, MiseDTO.de(e.meilleureMise()),
                e.statut, e.vendeurId, e.gagnantId, e.montantDu, e.echeancePaiement);
    }
}
