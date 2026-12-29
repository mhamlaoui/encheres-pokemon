package fr.unilim.pokemon.encheres.rest.dto;

import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.Pokemon;

import java.util.List;

/** Ce que les autres services voient d'un Pokémon : tout, sauf sa valeur réelle. */
public record PokemonEnVenteDTO(Long id, int pokedexId, String nom, String description, List<String> types,
                                List<StatDTO> stats, int miseAPrix, String imageUrl) {

    public static PokemonEnVenteDTO de(Enchere enchere) {
        Pokemon p = enchere.pokemon;
        List<StatDTO> stats = p.stats.stream().map(s -> new StatDTO(s.nom, s.valeur)).toList();
        return new PokemonEnVenteDTO(p.id, p.pokedexId, p.nom, p.description, List.copyOf(p.types),
                stats, enchere.miseAPrix, p.imageUrl);
    }
}
