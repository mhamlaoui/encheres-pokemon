package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.client.PokemonInfo;
import fr.unilim.pokemon.encheres.service.Estimation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EstimationTest {

    private final Estimation estimation = new Estimation();

    @ParameterizedTest
    @CsvSource({"195, 289", "320, 2097", "534, 16263", "600, 25920", "680, 42763"})
    void laValeurDependDuTotalDesStats(int total, int valeurAttendue) {
        PokemonInfo pokemon = new PokemonInfo(1, "Test", null, List.of(),
                List.of(new PokemonInfo.Stat("pv", total - 100), new PokemonInfo.Stat("attaque", 100)), null);

        assertEquals(valeurAttendue, estimation.valeurReelle(pokemon));
    }

    @Test
    void laMiseAPrixResteA40PourcentDeLaValeur() {
        for (int i = 0; i < 10_000; i++) {
            int prix = estimation.miseAPrix(1000);
            assertTrue(prix >= 600 && prix <= 1400, "prix : " + prix);
        }
    }
}
