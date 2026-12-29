package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.Mise;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static io.restassured.RestAssured.get;
import static io.restassured.RestAssured.when;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertFalse;

@QuarkusTest
class EnchereResourceTest {

    private Long creer(OffsetDateTime dateFin, StatutEnchere statut, int... montants) {
        return QuarkusTransaction.requiringNew().call(() -> {
            Enchere e = Donnees.enchere(Donnees.pikachu(), dateFin);
            e.statut = statut;
            for (int montant : montants) {
                e.mises.add(new Mise(e, 1L, montant));
            }
            return e.id;
        });
    }

    @Test
    void detailDUneEnchere() {
        Long id = creer(OffsetDateTime.now().plusMinutes(5), StatutEnchere.EN_COURS, 2100, 2300);

        when().get("/encheres/" + id).then()
                .statusCode(200)
                .body("id", is(id.intValue()))
                .body("statut", is("EN_COURS"))
                .body("pokemon.nom", is("Pikachu"))
                .body("pokemon.miseAPrix", is(2000))
                .body("pokemon.stats[1].valeur", is(55))
                .body("meilleureMise.montant", is(2300));
    }

    @Test
    void uneEnchereSansMiseNAPasDeMeilleureMise() {
        Long id = creer(OffsetDateTime.now().plusMinutes(5), StatutEnchere.EN_COURS);

        assertFalse(get("/encheres/" + id).asString().contains("meilleureMise"));
    }

    @Test
    void seulesLesEncheresOuvertesSontListees() {
        Long ouverte = creer(OffsetDateTime.now().plusMinutes(5), StatutEnchere.EN_COURS);
        Long expiree = creer(OffsetDateTime.now().minusMinutes(1), StatutEnchere.EN_COURS);
        Long payee = creer(OffsetDateTime.now().minusMinutes(1), StatutEnchere.PAYEE);

        when().get("/encheres").then()
                .statusCode(200)
                .body("id", hasItem(ouverte.intValue()))
                .body("id", not(hasItem(expiree.intValue())))
                .body("id", not(hasItem(payee.intValue())));
    }

    @Test
    void uneEnchereInconnueDonneUnProbleme404() {
        when().get("/encheres/999999").then()
                .statusCode(404)
                .contentType("application/problem+json")
                .body("status", is(404))
                .body("title", is("Not Found"))
                .body("detail", containsString("999999"));
    }

    @Test
    void laValeurReelleNeSortJamais() {
        Long id = creer(OffsetDateTime.now().plusMinutes(5), StatutEnchere.EN_COURS, 2100);
        QuarkusTransaction.requiringNew().run(() -> {
            Enchere e = Enchere.findById(id);
            e.pokemon.valeurReelle = 1234567890; // nombre reconnaissable
        });

        String reponses = get("/encheres").asString() + get("/encheres/" + id).asString();
        assertFalse(reponses.contains("valeurReelle"));
        assertFalse(reponses.contains("1234567890"));
    }
}
