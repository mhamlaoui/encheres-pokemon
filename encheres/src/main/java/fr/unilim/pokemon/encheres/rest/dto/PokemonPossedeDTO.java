package fr.unilim.pokemon.encheres.rest.dto;

import fr.unilim.pokemon.encheres.modele.EtatPokemon;
import fr.unilim.pokemon.encheres.modele.Pokemon;

import java.time.OffsetDateTime;
import java.util.List;

/** Un Pokémon dans la collection d'un joueur. Sa valeur réelle n'y figure pas. */
public record PokemonPossedeDTO(Long id, int pokedexId, String nom, String description, List<String> types,
                                List<StatDTO> stats, int miseAPrix, String imageUrl, Long proprietaireId,
                                EtatPokemon etat, OffsetDateTime finEntrainement) {

    public static PokemonPossedeDTO de(Pokemon p) {
        List<StatDTO> stats = p.stats.stream().map(s -> new StatDTO(s.nom, s.valeur)).toList();
        return new PokemonPossedeDTO(p.id, p.pokedexId, p.nom, p.description, List.copyOf(p.types), stats,
                p.miseAPrix, p.imageUrl, p.proprietaireId, p.etat, p.finEntrainement);
    }
}
