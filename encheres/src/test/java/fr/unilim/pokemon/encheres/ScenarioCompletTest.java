package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.client.CatalogueClient;
import fr.unilim.pokemon.encheres.client.NouveauMouvement;
import fr.unilim.pokemon.encheres.client.PokemonInfo;
import fr.unilim.pokemon.encheres.client.UtilisateurClient;
import fr.unilim.pokemon.encheres.client.UtilisateurInfo;
import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.Mise;
import fr.unilim.pokemon.encheres.service.ClotureEncheres;
import fr.unilim.pokemon.encheres.service.GenerateurEncheres;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;

/** Une partie entière : mise en vente, mises, fin, abandon, paiement, puis nouveau propriétaire. */
@QuarkusTest
class ScenarioCompletTest {

    static final long SACHA = 1;
    static final long ONDINE = 2;

    @InjectMock
    @RestClient
    CatalogueClient catalogue;

    @InjectMock
    @RestClient
    UtilisateurClient utilisateurs;

    @Inject
    GenerateurEncheres generateur;

    @Inject
    ClotureEncheres cloture;

    /** Le faux service Utilisateurs garde de vrais soldes. */
    final Map<Long, Integer> soldes = new HashMap<>(Map.of(SACHA, 1000, ONDINE, 1000));

    @BeforeEach
    void preparer() {
        QuarkusTransaction.requiringNew().run(() -> {
            Mise.deleteAll();
            Enchere.deleteAll();
        });
        Mockito.when(catalogue.tirerPokemon()).thenReturn(new PokemonInfo(129, "Magicarpe", "Il saute.",
                List.of("eau"), List.of(new PokemonInfo.Stat("pv", 200)), null));
        Mockito.when(utilisateurs.getUtilisateur(anyLong())).thenAnswer(appel -> {
            Long id = appel.getArgument(0);
            return new UtilisateurInfo(id, "Joueur " + id, soldes.get(id));
        });
        Mockito.doAnswer(appel -> {
            NouveauMouvement mouvement = appel.getArgument(1);
            int solde = soldes.get(appel.<Long>getArgument(0)) + mouvement.montant();
            if (solde < 0) {
                throw new BadRequestException();
            }
            soldes.put(appel.getArgument(0), solde);
            return null;
        }).when(utilisateurs).enregistrerMouvement(anyLong(), any());
    }

    private ValidatableResponse envoyer(String chemin, String json) {
        return given().contentType("application/json").body(json).post(chemin).then();
    }

    private void miser(int enchereId, long joueur, int montant) {
        envoyer("/encheres/" + enchereId + "/mises",
                "{\"utilisateurId\": " + joueur + ", \"montant\": " + montant + "}").statusCode(201);
    }

    private void finirLEnchere(int enchereId) {
        QuarkusTransaction.requiringNew().run(() -> {
            Enchere e = Enchere.findById((long) enchereId);
            e.dateFin = OffsetDateTime.now().minusSeconds(1);
        });
        cloture.cloturer();
    }

    @Test
    void deLaMiseEnVenteAuNouveauProprietaire() {
        // Le système met 5 Pokémon en vente
        generateur.completer();
        ValidatableResponse liste = given().get("/encheres").then().statusCode(200).body("$", hasSize(5));
        int enchere = liste.extract().path("[0].id");
        int prix = liste.extract().path("[0].pokemon.miseAPrix");
        int pokemon = liste.extract().path("[0].pokemon.id");

        // Trois mises
        miser(enchere, SACHA, prix);
        miser(enchere, ONDINE, prix + 50);
        miser(enchere, SACHA, prix + 100);
        given().get("/encheres/" + enchere + "/mises").then()
                .body("montant", contains(prix, prix + 50, prix + 100));

        // Fin : Sacha gagne, puis renonce
        finirLEnchere(enchere);
        given().get("/encheres").then().body("$", hasSize(4));
        given().queryParam("utilisateurId", SACHA).get("/encheres/gagnees").then()
                .body("id", contains(enchere)).body("montantDu", contains(prix + 100));
        envoyer("/encheres/" + enchere + "/abandon", "{\"utilisateurId\": 1}").statusCode(204);
        cloture.cloturer();

        // Ondine prend sa place et paie sa propre mise
        envoyer("/encheres/" + enchere + "/paiement", "{\"utilisateurId\": 2}")
                .statusCode(200)
                .body("statut", is("PAYEE"))
                .body("gagnantId", is(2));
        assertEquals(1000 - prix - 50, soldes.get(ONDINE));
        assertEquals(1000, soldes.get(SACHA));

        // La vente est dans l'historique, et le système remplace le Pokémon vendu
        given().get("/encheres/ventes").then().body("id", contains(enchere));
        given().get("/pokemons/" + pokemon + "/encheres").then().body("gagnantId", contains(2));
        given().queryParam("utilisateurId", ONDINE).get("/encheres/gagnees").then().body("$", empty());
        QuarkusTransaction.requiringNew().run(() -> {
            Enchere e = Enchere.findById((long) enchere);
            assertEquals(ONDINE, e.pokemon.proprietaireId);
        });
        generateur.completer();
        given().get("/encheres").then().body("$", hasSize(5));
    }
}
