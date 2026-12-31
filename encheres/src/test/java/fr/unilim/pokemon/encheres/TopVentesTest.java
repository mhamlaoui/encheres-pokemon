package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.Mise;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;

@QuarkusTest
class TopVentesTest {

    @BeforeEach
    void vider() {
        QuarkusTransaction.requiringNew().run(() -> {
            Mise.deleteAll();
            Enchere.deleteAll();
        });
    }

    private void vendre(StatutEnchere statut, int... montants) {
        QuarkusTransaction.requiringNew().run(() -> {
            for (int montant : montants) {
                Enchere e = Donnees.enchere(Donnees.pikachu(), OffsetDateTime.now().minusMinutes(1));
                e.statut = statut;
                e.gagnantId = 1L;
                e.montantDu = montant;
            }
        });
    }

    @Test
    void lesVentesPayeesDeLaPlusChereALaMoinsChere() {
        vendre(StatutEnchere.PAYEE, 700, 3000, 900);
        vendre(StatutEnchere.EN_ATTENTE_PAIEMENT, 9000); // pas encore payée, donc pas une vente
        vendre(StatutEnchere.PAIEMENT_EN_COURS, 8000);

        given().get("/encheres/ventes").then().statusCode(200)
                .body("montantDu", contains(3000, 900, 700))
                .body("statut", everyItem(is("PAYEE")));
    }

    @Test
    void cinqVentesParDefautOuLaLimiteDemandee() {
        vendre(StatutEnchere.PAYEE, 100, 200, 300, 400, 500, 600);

        given().get("/encheres/ventes").then().body("montantDu", contains(600, 500, 400, 300, 200));
        given().queryParam("limite", 2).get("/encheres/ventes").then().body("montantDu", contains(600, 500));
        given().queryParam("limite", 0).get("/encheres/ventes").then().statusCode(400);
    }

    @Test
    void aucuneVente() {
        given().get("/encheres/ventes").then().statusCode(200).body("$", empty());
    }
}
