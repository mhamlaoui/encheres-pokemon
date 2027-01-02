package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.client.NouveauMouvement;
import fr.unilim.pokemon.encheres.client.UtilisateurClient;
import fr.unilim.pokemon.encheres.modele.EtatPokemon;
import fr.unilim.pokemon.encheres.modele.Pokemon;
import fr.unilim.pokemon.encheres.service.PokemonService;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.ProcessingException;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;

@QuarkusTest
class ReventeTest {

    static final long SACHA = 1;
    static final long ONDINE = 2;

    @InjectMock
    @RestClient
    UtilisateurClient utilisateurs;

    @Inject
    PokemonService pokemons;

    Long pokemonId;

    /** Sacha possède un Pikachu disponible, qui vaut 2097. */
    @BeforeEach
    void preparer() {
        QuarkusTransaction.requiringNew().run(() -> Pokemon.update("proprietaireId = null"));
        pokemonId = creer(EtatPokemon.DISPONIBLE);
    }

    private Long creer(EtatPokemon etat) {
        return QuarkusTransaction.requiringNew().call(() -> {
            Pokemon p = Donnees.pikachu();
            p.proprietaireId = SACHA;
            p.etat = etat;
            p.persist();
            return p.id;
        });
    }

    private ValidatableResponse vendre(Long pokemon, long utilisateurId) {
        return given().contentType("application/json").body("{\"utilisateurId\": " + utilisateurId + "}")
                .post("/pokemons/" + pokemon + "/vente").then();
    }

    private Pokemon relire() {
        return QuarkusTransaction.requiringNew().call(() -> Pokemon.findById(pokemonId));
    }

    private void verifierVersement(int fois) {
        Mockito.verify(utilisateurs, Mockito.times(fois)).enregistrerMouvement(SACHA,
                new NouveauMouvement("revente-" + pokemonId, 2097, "Revente de Pikachu"));
    }

    @Test
    void leJoueurRecoitLaValeurReelleSansQuElleSoitAffichee() {
        String reponse = vendre(pokemonId, SACHA).statusCode(204).extract().asString();

        verifierVersement(1);
        assertFalse(reponse.contains("2097"));
        assertEquals(EtatPokemon.VENDU, relire().etat);
        assertNull(relire().proprietaireId);
    }

    @Test
    void onNePeutPasVendreDeuxFois() {
        vendre(pokemonId, SACHA).statusCode(204);
        vendre(pokemonId, SACHA).statusCode(409);
        verifierVersement(1);
    }

    @Test
    void dixVentesEnMemeTempsUnSeulVersement() {
        List<CompletableFuture<Integer>> appels = IntStream.range(0, 10)
                .mapToObj(i -> CompletableFuture.supplyAsync(() -> vendre(pokemonId, SACHA).extract().statusCode()))
                .toList();

        assertEquals(1, appels.stream().map(CompletableFuture::join).filter(code -> code == 204).count());
        verifierVersement(1);
    }

    @Test
    void ventesRefusees() {
        vendre(pokemonId, ONDINE).statusCode(403);
        vendre(999999L, SACHA).statusCode(404);
        vendre(creer(EtatPokemon.EN_VENTE), SACHA).statusCode(409);
        vendre(creer(EtatPokemon.EN_ENTRAINEMENT), SACHA).statusCode(409);
        given().contentType("application/json").body("{}")
                .post("/pokemons/" + pokemonId + "/vente").then().statusCode(400);
        Mockito.verify(utilisateurs, Mockito.never()).enregistrerMouvement(any(), any());
    }

    @Test
    void siUtilisateursEstArreteLArgentEstVersePlusTard() {
        Mockito.doThrow(new ProcessingException("connexion refusée")).when(utilisateurs)
                .enregistrerMouvement(anyLong(), any());
        vendre(pokemonId, SACHA).statusCode(503).body("detail", containsString("retardé"));
        assertEquals(EtatPokemon.VENDU, relire().etat);

        Mockito.doNothing().when(utilisateurs).enregistrerMouvement(anyLong(), any());
        pokemons.verserLesReventesEnRetard();
        pokemons.verserLesReventesEnRetard(); // plus rien à faire
        verifierVersement(2); // l'essai raté, puis le bon
        assertNull(relire().proprietaireId);
    }

    @Test
    void unJoueurSupprimeNeBloquePasLaReprise() {
        Mockito.doThrow(new NotFoundException()).when(utilisateurs).enregistrerMouvement(anyLong(), any());
        vendre(pokemonId, SACHA).statusCode(204);
        assertNull(relire().proprietaireId);
    }

    @Test
    void laCollectionNeContientPasLesPokemonVendus() {
        String reponse = given().queryParam("proprietaireId", SACHA).get("/pokemons").then().statusCode(200)
                .body("id", contains(pokemonId.intValue()))
                .body("etat", contains("DISPONIBLE"))
                .extract().asString();
        assertFalse(reponse.contains("valeurReelle"));

        vendre(pokemonId, SACHA).statusCode(204);
        given().queryParam("proprietaireId", SACHA).get("/pokemons").then().body("$", empty());
        given().get("/pokemons").then().statusCode(400);
    }
}
