package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.Mise;
import fr.unilim.pokemon.encheres.modele.Pokemon;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static io.restassured.RestAssured.when;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;

@QuarkusTest
class HistoriqueTest {

    private Long creerEnchere(int... montants) {
        return QuarkusTransaction.requiringNew().call(() -> {
            Enchere e = Donnees.enchere(Donnees.pikachu(), OffsetDateTime.now().plusMinutes(5));
            for (int i = 0; i < montants.length; i++) {
                e.mises.add(new Mise(e, (long) (i + 1), montants[i]));
            }
            return e.id;
        });
    }

    @Test
    void lesMisesSontDansLOrdre() {
        Long id = creerEnchere(2000, 2150, 2600);

        when().get("/encheres/" + id + "/mises").then()
                .statusCode(200)
                .body("montant", contains(2000, 2150, 2600))
                .body("utilisateurId", contains(1, 2, 3));
    }

    @Test
    void uneEnchereSansMiseAUnHistoriqueVide() {
        when().get("/encheres/" + creerEnchere() + "/mises").then()
                .statusCode(200)
                .body("$", empty());
    }

    @Test
    void lesMisesDUneEnchereInconnueDonnent404() {
        when().get("/encheres/999999/mises").then()
                .statusCode(404)
                .body("detail", containsString("999999"));
    }

    @Test
    void unPokemonGardeToutesSesEncheres() {
        creerEnchere(2000); // celle d'un autre Pokémon ne doit pas apparaître
        Long[] ids = QuarkusTransaction.requiringNew().call(() -> {
            Pokemon pokemon = Donnees.pikachu();
            Enchere ancienne = Donnees.enchere(pokemon, OffsetDateTime.now().minusDays(1));
            ancienne.statut = StatutEnchere.PAYEE;
            Enchere actuelle = Donnees.enchere(pokemon, OffsetDateTime.now().plusMinutes(5));
            return new Long[]{pokemon.id, ancienne.id, actuelle.id};
        });

        when().get("/pokemons/" + ids[0] + "/encheres").then()
                .statusCode(200)
                .body("id", contains(ids[1].intValue(), ids[2].intValue()))
                .body("statut", contains("PAYEE", "EN_COURS"));
    }

    @Test
    void lesEncheresDUnPokemonInconnuDonnent404() {
        when().get("/pokemons/999999/encheres").then()
                .statusCode(404)
                .body("detail", containsString("999999"));
    }
}
