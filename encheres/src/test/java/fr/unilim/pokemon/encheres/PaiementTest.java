package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.client.NouveauMouvement;
import fr.unilim.pokemon.encheres.client.UtilisateurClient;
import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.EtatPokemon;
import fr.unilim.pokemon.encheres.modele.Mise;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;
import fr.unilim.pokemon.encheres.service.PaiementService;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.ProcessingException;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

@QuarkusTest
class PaiementTest {

    static final long SACHA = 1;
    static final long ONDINE = 2;
    static final long VENDEUR = 7;

    @InjectMock
    @RestClient
    UtilisateurClient utilisateurs;

    @Inject
    PaiementService paiements;

    Long enchereId;

    /** Sacha a gagné et doit 700 Limcoins au système. */
    @BeforeEach
    void preparer() {
        QuarkusTransaction.requiringNew().run(() -> {
            Mise.deleteAll();
            Enchere.deleteAll();
        });
        enchereId = QuarkusTransaction.requiringNew().call(() -> {
            Enchere e = Donnees.enchere(Donnees.pikachu(), OffsetDateTime.now().minusMinutes(1));
            e.statut = StatutEnchere.EN_ATTENTE_PAIEMENT;
            e.gagnantId = SACHA;
            e.montantDu = 700;
            e.echeancePaiement = OffsetDateTime.now().plusMinutes(5);
            return e.id;
        });
    }

    private void modifier(Consumer<Enchere> modification) {
        QuarkusTransaction.requiringNew().run(() -> modification.accept(Enchere.findById(enchereId)));
    }

    private Enchere relire() {
        return QuarkusTransaction.requiringNew().call(() -> Enchere.findById(enchereId));
    }

    private ValidatableResponse payer(long enchere, long utilisateurId) {
        return given().contentType("application/json").body("{\"utilisateurId\": " + utilisateurId + "}")
                .post("/encheres/" + enchere + "/paiement").then();
    }

    private NouveauMouvement debit() {
        return new NouveauMouvement("paiement-" + enchereId + "-1", -700, "Paiement de l'enchère " + enchereId);
    }

    private void aucunMouvement() {
        Mockito.verify(utilisateurs, Mockito.never()).enregistrerMouvement(any(), any());
    }

    @Test
    void leGagnantPaieEtRecoitLePokemon() {
        payer(enchereId, SACHA).statusCode(200).body("statut", is("PAYEE"));

        assertEquals(SACHA, relire().pokemon.proprietaireId);
        assertEquals(EtatPokemon.DISPONIBLE, relire().pokemon.etat);
        Mockito.verify(utilisateurs).enregistrerMouvement(SACHA, debit());
        Mockito.verifyNoMoreInteractions(utilisateurs); // le système n'est pas crédité
    }

    @Test
    void leVendeurRecoitLArgent() {
        modifier(e -> e.vendeurId = VENDEUR);
        payer(enchereId, SACHA).statusCode(200);

        Mockito.verify(utilisateurs).enregistrerMouvement(VENDEUR,
                new NouveauMouvement("vente-" + enchereId, 700, "Vente de Pikachu"));
    }

    @Test
    void unVendeurSupprimeNeBloquePasLaVente() {
        modifier(e -> e.vendeurId = VENDEUR);
        Mockito.doThrow(new NotFoundException()).when(utilisateurs).enregistrerMouvement(eq(VENDEUR), any());

        payer(enchereId, SACHA).statusCode(200).body("statut", is("PAYEE"));
    }

    @Test
    void refusSiFondsInsuffisants() {
        Mockito.doThrow(new BadRequestException()).when(utilisateurs).enregistrerMouvement(eq(SACHA), any());

        payer(enchereId, SACHA).statusCode(400).body("detail", containsString("Fonds insuffisants"));
        assertEquals(StatutEnchere.EN_ATTENTE_PAIEMENT, relire().statut);
        assertNull(relire().pokemon.proprietaireId);
    }

    @Test
    void refusSiPasLeGagnant() {
        payer(enchereId, ONDINE).statusCode(403);
        aucunMouvement();
    }

    @Test
    void refusSiLEnchereNAttendPasDePaiement() {
        modifier(e -> e.statut = StatutEnchere.EN_COURS);
        payer(enchereId, SACHA).statusCode(409);
        aucunMouvement();
    }

    @Test
    void refusSiLeDelaiEstDepasse() {
        modifier(e -> e.echeancePaiement = OffsetDateTime.now().minusSeconds(1));
        payer(enchereId, SACHA).statusCode(409).body("detail", containsString("délai"));
        aucunMouvement();
    }

    @Test
    void refusSansUtilisateurOuEnchereInconnue() {
        given().contentType("application/json").body("{}")
                .post("/encheres/" + enchereId + "/paiement").then().statusCode(400);
        payer(999999, SACHA).statusCode(404);
    }

    @Test
    void siUtilisateursNeRepondPasLePaiementResteEnCours() {
        Mockito.doThrow(new ProcessingException("délai dépassé")).when(utilisateurs)
                .enregistrerMouvement(eq(SACHA), any());

        payer(enchereId, SACHA).statusCode(503);
        assertEquals(StatutEnchere.PAIEMENT_EN_COURS, relire().statut);
        assertNull(relire().pokemon.proprietaireId);
    }

    @Test
    void dixDemandesEnMemeTempsUnSeulDebit() {
        List<CompletableFuture<Integer>> appels = IntStream.range(0, 10)
                .mapToObj(i -> CompletableFuture.supplyAsync(() -> payer(enchereId, SACHA).extract().statusCode()))
                .toList();

        assertEquals(1, appels.stream().map(CompletableFuture::join).filter(code -> code == 200).count());
        Mockito.verify(utilisateurs, Mockito.times(1)).enregistrerMouvement(any(), any());
    }

    @Test
    void unPaiementInterrompuEstRepris() {
        Mockito.doThrow(new ProcessingException("délai dépassé")).when(utilisateurs)
                .enregistrerMouvement(eq(SACHA), any());
        payer(enchereId, SACHA).statusCode(503);

        paiements.reprendre(); // toujours en panne
        assertEquals(StatutEnchere.PAIEMENT_EN_COURS, relire().statut);

        Mockito.doNothing().when(utilisateurs).enregistrerMouvement(eq(SACHA), any());
        paiements.reprendre();
        assertEquals(StatutEnchere.PAYEE, relire().statut);
        assertEquals(SACHA, relire().pokemon.proprietaireId);
        // Toujours le même operationId : même si le premier débit était passé, il n'est compté qu'une fois
        Mockito.verify(utilisateurs, Mockito.times(3)).enregistrerMouvement(SACHA, debit());
    }

    @Test
    void uneRepriseRefuseeRemetLEnchereEnAttente() {
        modifier(e -> e.statut = StatutEnchere.PAIEMENT_EN_COURS);
        Mockito.doThrow(new BadRequestException()).when(utilisateurs).enregistrerMouvement(eq(SACHA), any());

        paiements.reprendre();
        assertEquals(StatutEnchere.EN_ATTENTE_PAIEMENT, relire().statut);
    }

    @Test
    void laRepriseIgnoreUnPaiementEnTrainDeSeFaire() {
        // La reprise passe pendant que le débit du joueur est en cours
        Mockito.doAnswer(appel -> {
            paiements.reprendre();
            return null;
        }).when(utilisateurs).enregistrerMouvement(eq(SACHA), any());

        payer(enchereId, SACHA).statusCode(200);
        Mockito.verify(utilisateurs, Mockito.times(1)).enregistrerMouvement(any(), any());
    }

    @Test
    void listeDesEncheresGagnees() {
        long joueur = 1000 + enchereId; // un joueur propre à ce test
        modifier(e -> e.gagnantId = joueur);

        given().queryParam("utilisateurId", joueur).get("/encheres/gagnees").then().statusCode(200)
                .body("id", contains(enchereId.intValue()))
                .body("montantDu", contains(700));

        payer(enchereId, joueur).statusCode(200);
        given().queryParam("utilisateurId", joueur).get("/encheres/gagnees").then()
                .statusCode(200).body("$", empty());
        given().get("/encheres/gagnees").then().statusCode(400);
    }
}
