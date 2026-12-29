package fr.unilim.pokemon.encheres.service;

import fr.unilim.pokemon.encheres.client.PokemonInfo;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.concurrent.ThreadLocalRandom;

/** Calcule les prix d'un Pokémon. */
@ApplicationScoped
public class Estimation {

    /** Plus le total des statistiques est élevé, plus la valeur grimpe vite : 20 x (total / 100)^4. */
    public int valeurReelle(PokemonInfo pokemon) {
        int total = pokemon.stats().stream().mapToInt(PokemonInfo.Stat::valeur).sum();
        return (int) Math.round(20 * Math.pow(total / 100.0, 4));
    }

    /** Prix de départ tiré au hasard entre -40 % et +40 % de la valeur réelle. */
    public int miseAPrix(int valeurReelle) {
        double coefficient = ThreadLocalRandom.current().nextDouble(0.6, 1.4);
        return (int) Math.round(valeurReelle * coefficient);
    }
}
