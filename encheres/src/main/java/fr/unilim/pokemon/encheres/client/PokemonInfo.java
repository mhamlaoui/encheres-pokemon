package fr.unilim.pokemon.encheres.client;

import java.util.List;

/** Réponse du service Catalogue. */
public record PokemonInfo(int pokedexId, String nom, String description, List<String> types,
                          List<Stat> stats, String imageUrl) {

    public record Stat(String nom, int valeur) {
    }
}
