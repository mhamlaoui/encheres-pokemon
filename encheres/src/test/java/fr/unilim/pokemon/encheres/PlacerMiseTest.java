package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.client.UtilisateurClient;
import fr.unilim.pokemon.encheres.client.UtilisateurInfo;
import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.Mise;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.ws.rs.NotFoundException;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

@QuarkusTest
class PlacerMiseTest {

    static final long SACHA = 1;
    static final long ONDINE = 2;
    static final long INCONNU = 99;

    @InjectMock
    @RestClient
    UtilisateurClient utilisateurs;

    Long enchereId;

    @BeforeEach
    void preparer() {
        Mockito.when(utilisateurs.getUtilisateur(SACHA)).thenReturn(new UtilisateurInfo(SACHA, "Sacha", 1000));
        Mockito.when(utilisateurs.getUtilisateur(ONDINE)).thenReturn(new UtilisateurInfo(ONDINE, "Ondine", 1000));
        Mockito.when(utilisateurs.getUtilisateur(INCONNU)).thenThrow(new NotFoundException());
        enchereId = nouvelleEnchere();
    }

    /** Enchère ouverte, mise à prix 500. */
    private Long nouvelleEnchere() {
        return QuarkusTransaction.requiringNew().call(() -> {
            Enchere e = Donnees.enchere(Donnees.pikachu(), OffsetDateTime.now().plusMinutes(5));
            e.miseAPrix = 500;
            return e.id;
        });
    }

    private void modifier(Consumer<Enchere> modification) {
        QuarkusTransaction.requiringNew().run(() -> modification.accept(Enchere.findById(enchereId)));
    }

    private ValidatableResponse miser(Long enchere, long utilisateurId, int montant) {
        return given().contentType("application/json")
                .body("{\"utilisateurId\": " + utilisateurId + ", \"montant\": " + montant + "}")
                .post("/encheres/" + enchere + "/mises").then();
    }

    private void refus(ValidatableResponse reponse, String raison) {
        reponse.statusCode(400).contentType("application/problem+json").body("detail", containsString(raison));
        assertEquals(0, nombreDeMises(), "une mise refusée ne doit pas être enregistrée");
    }

    private long nombreDeMises() {
        return QuarkusTransaction.requiringNew().call(() -> Mise.count("enchere.id", enchereId));
    }

    @Test
    void miseAcceptee() {
        miser(enchereId, SACHA, 500).statusCode(201)
                .body("id", notNullValue())
                .body("utilisateurId", is(1))
                .body("montant", is(500))
                .body("date", notNullValue());
        miser(enchereId, ONDINE, 501).statusCode(201);

        assertEquals(2, nombreDeMises());
    }

    @Test
    void onPeutMiserSurPlusieursEncheresAuDelaDeSonSolde() {
        miser(enchereId, SACHA, 800).statusCode(201);
        miser(nouvelleEnchere(), SACHA, 800).statusCode(201);
    }

    @Test
    void refusSousLaMiseAPrix() {
        refus(miser(enchereId, SACHA, 499), "au moins 500");
    }

    @Test
    void refusSiLaMiseNeDepassePasLaMeilleure() {
        miser(enchereId, SACHA, 600).statusCode(201);

        miser(enchereId, ONDINE, 600).statusCode(400).body("detail", containsString("dépasser 600"));
        assertEquals(1, nombreDeMises());
    }

    @Test
    void refusSiFondsInsuffisants() {
        refus(miser(enchereId, SACHA, 1001), "Fonds insuffisants");
    }

    @Test
    void refusSiEnchereTerminee() {
        modifier(e -> e.dateFin = OffsetDateTime.now().minusSeconds(1));
        refus(miser(enchereId, SACHA, 600), "terminée");
    }

    @Test
    void refusSiEnchereDejaPayee() {
        modifier(e -> e.statut = StatutEnchere.PAYEE);
        refus(miser(enchereId, SACHA, 600), "terminée");
    }

    @Test
    void refusSurSonProprePokemon() {
        modifier(e -> e.vendeurId = SACHA);
        refus(miser(enchereId, SACHA, 600), "votre propre");
    }

    @Test
    void refusSiUtilisateurInconnu() {
        refus(miser(enchereId, INCONNU, 600), "n'existe pas");
    }

    @Test
    void refusSiMontantAbsent() {
        refus(given().contentType("application/json").body("{\"utilisateurId\": 1}")
                .post("/encheres/" + enchereId + "/mises").then(), "montant positif");
    }

    @Test
    void enchereInconnue() {
        miser(999999L, SACHA, 600).statusCode(404);
    }

    @RepeatedTest(10) // une course ne se voit pas à tous les coups
    void misesEgalesEnMemeTempsUneSeulePasse() {
        // La barrière retient les 20 demandes, puis les libère toutes en même temps
        CyclicBarrier barriere = new CyclicBarrier(20);
        Mockito.when(utilisateurs.getUtilisateur(SACHA)).thenAnswer(appel -> {
            barriere.await(10, TimeUnit.SECONDS);
            return new UtilisateurInfo(SACHA, "Sacha", 1000);
        });

        ExecutorService joueurs = Executors.newFixedThreadPool(20);
        List<CompletableFuture<Integer>> appels = IntStream.range(0, 20)
                .mapToObj(i -> CompletableFuture.supplyAsync(
                        () -> miser(enchereId, SACHA, 700).extract().statusCode(), joueurs))
                .toList();

        long acceptees = appels.stream().map(CompletableFuture::join).filter(code -> code == 201).count();
        joueurs.shutdown();
        assertEquals(1, acceptees);
        assertEquals(1, nombreDeMises());
    }
}
