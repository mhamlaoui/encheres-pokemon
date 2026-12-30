package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.Mise;
import fr.unilim.pokemon.encheres.modele.Pokemon;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;

@QuarkusTest
class FiltresTest {

    @BeforeEach
    void troisEncheres() {
        QuarkusTransaction.requiringNew().run(() -> {
            Mise.deleteAll();
            Enchere.deleteAll();
            creer("Carapuce", 300, 1, "eau");
            creer("Leviator", 3000, 2, "eau", "vol");
            Enchere salameche = creer("Salameche", 400, 3, "feu");
            salameche.mises.add(new Mise(salameche, 1L, 900)); // prix actuel : 900, plus 400
        });
    }

    /** L'ordre de la liste suit la date de fin, donc le nombre de minutes. */
    private Enchere creer(String nom, int miseAPrix, int minutes, String... types) {
        Pokemon p = Donnees.pikachu();
        p.nom = nom;
        p.miseAPrix = miseAPrix;
        p.types = List.of(types);
        return Donnees.enchere(p, OffsetDateTime.now().plusMinutes(minutes));
    }

    @Test
    void sansFiltreToutEstListe() {
        given().get("/encheres").then().statusCode(200)
                .body("pokemon.nom", contains("Carapuce", "Leviator", "Salameche"));
    }

    @Test
    void filtreParType() {
        given().queryParam("type", "Eau").get("/encheres").then()
                .body("pokemon.nom", contains("Carapuce", "Leviator"));
        given().queryParam("type", "vol").get("/encheres").then()
                .body("pokemon.nom", contains("Leviator"));
        given().queryParam("type", "").get("/encheres").then()
                .body("pokemon.nom", contains("Carapuce", "Leviator", "Salameche"));
    }

    @Test
    void lePrixEstCeluiDeLaMeilleureMise() {
        given().queryParam("prixMax", 500).get("/encheres").then()
                .body("pokemon.nom", contains("Carapuce"));
        given().queryParam("prixMin", 900).get("/encheres").then()
                .body("pokemon.nom", contains("Leviator", "Salameche"));
    }

    @Test
    void lesFiltresSeCombinent() {
        given().queryParam("type", "eau").queryParam("prixMin", 1000).queryParam("prixMax", 5000)
                .get("/encheres").then()
                .body("pokemon.nom", contains("Leviator"));
        given().queryParam("type", "feu").queryParam("prixMax", 500).get("/encheres").then()
                .statusCode(200)
                .body("$", empty());
    }
}
