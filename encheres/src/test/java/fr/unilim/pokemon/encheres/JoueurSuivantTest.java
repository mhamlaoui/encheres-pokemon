package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.client.UtilisateurClient;
import fr.unilim.pokemon.encheres.client.UtilisateurInfo;
import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.Mise;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;
import fr.unilim.pokemon.encheres.service.ClotureEncheres;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.time.OffsetDateTime;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class JoueurSuivantTest {

    static final long SACHA = 1;
    static final long ONDINE = 2;
    static final long PIERRE = 3;

    @InjectMock
    @RestClient
    UtilisateurClient utilisateurs;

    @Inject
    ClotureEncheres cloture;

    @BeforeEach
    void preparer() {
        QuarkusTransaction.requiringNew().run(() -> {
            Mise.deleteAll();
            Enchere.deleteAll();
        });
        Mockito.when(utilisateurs.getUtilisateur(ArgumentMatchers.anyLong()))
                .thenReturn(new UtilisateurInfo(1L, "Joueur", 1000));
    }

    /** Enchère terminée : Pierre 500, Ondine 600, Sacha 550 puis 700. */
    private Long terminee() {
        Long id = QuarkusTransaction.requiringNew().call(() -> {
            Enchere e = Donnees.enchere(Donnees.pikachu(), OffsetDateTime.now().minusSeconds(1));
            e.mises.add(new Mise(e, PIERRE, 500));
            e.mises.add(new Mise(e, SACHA, 550));
            e.mises.add(new Mise(e, ONDINE, 600));
            e.mises.add(new Mise(e, SACHA, 700));
            return e.id;
        });
        cloture.cloturer();
        return id;
    }

    private ValidatableResponse demander(String action, Long enchereId, long utilisateurId) {
        return given().contentType("application/json").body("{\"utilisateurId\": " + utilisateurId + "}")
                .post("/encheres/" + enchereId + "/" + action).then();
    }

    private Enchere relire(Long id) {
        return QuarkusTransaction.requiringNew().call(() -> Enchere.findById(id));
    }

    private void verifierGagnant(Long id, long gagnantId, int montantDu) {
        assertEquals(StatutEnchere.EN_ATTENTE_PAIEMENT, relire(id).statut);
        assertEquals(gagnantId, relire(id).gagnantId);
        assertEquals(montantDu, relire(id).montantDu);
    }

    @Test
    void chaqueAbandonPasseAuJoueurSuivant() {
        Long id = terminee();
        verifierGagnant(id, SACHA, 700);

        demander("abandon", id, SACHA).statusCode(204);
        cloture.cloturer();
        verifierGagnant(id, ONDINE, 600); // Sacha ne revient pas avec sa mise de 550

        demander("abandon", id, ONDINE).statusCode(204);
        cloture.cloturer();
        verifierGagnant(id, PIERRE, 500);

        demander("abandon", id, PIERRE).statusCode(204);
        cloture.cloturer();
        assertEquals(StatutEnchere.SANS_PRENEUR, relire(id).statut);
        assertNull(relire(id).gagnantId);
    }

    @Test
    void unJoueurPeutPayerUneEnchereEtAbandonnerLAutre() {
        Long payee = terminee();
        Long abandonnee = terminee();

        demander("paiement", payee, SACHA).statusCode(200);
        demander("abandon", abandonnee, SACHA).statusCode(204);
        cloture.cloturer();

        assertEquals(StatutEnchere.PAYEE, relire(payee).statut);
        assertEquals(SACHA, relire(payee).pokemon.proprietaireId);
        verifierGagnant(abandonnee, ONDINE, 600);
    }

    @Test
    void onNePeutPlusMiserApresUnAbandon() {
        Long id = terminee();
        demander("abandon", id, SACHA).statusCode(204);

        given().contentType("application/json").body("{\"utilisateurId\": 3, \"montant\": 900}")
                .post("/encheres/" + id + "/mises").then().statusCode(400);
    }

    @Test
    void abandonsRefuses() {
        Long id = terminee();
        demander("abandon", id, ONDINE).statusCode(403);
        demander("abandon", 999999L, SACHA).statusCode(404);
        given().contentType("application/json").body("{}")
                .post("/encheres/" + id + "/abandon").then().statusCode(400);

        demander("paiement", id, SACHA).statusCode(200);
        demander("abandon", id, SACHA).statusCode(409);
    }

    private void depasserLeDelai(Long id) {
        QuarkusTransaction.requiringNew().run(() -> {
            Enchere e = Enchere.findById(id);
            e.echeancePaiement = OffsetDateTime.now().minusSeconds(1);
        });
    }

    @Test
    void chaqueDelaiDepassePasseAuJoueurSuivant() {
        Long id = terminee();

        depasserLeDelai(id);
        cloture.cloturer();
        verifierGagnant(id, ONDINE, 600);
        assertTrue(relire(id).echeancePaiement.isAfter(OffsetDateTime.now()), "Ondine a son propre délai");

        depasserLeDelai(id);
        cloture.cloturer();
        verifierGagnant(id, PIERRE, 500);

        depasserLeDelai(id);
        cloture.cloturer();
        assertEquals(StatutEnchere.SANS_PRENEUR, relire(id).statut);
    }

    @Test
    void tantQueLeDelaiCourtLeGagnantResteLeMeme() {
        Long id = terminee();
        cloture.cloturer();
        verifierGagnant(id, SACHA, 700);
    }

    @Test
    void unPaiementEnCoursNEstPasAnnuleParLeDelai() {
        Long id = terminee();
        QuarkusTransaction.requiringNew().run(() -> {
            Enchere e = Enchere.findById(id);
            e.statut = StatutEnchere.PAIEMENT_EN_COURS;
            e.echeancePaiement = OffsetDateTime.now().minusSeconds(1);
        });

        cloture.cloturer();
        assertEquals(StatutEnchere.PAIEMENT_EN_COURS, relire(id).statut);
        assertEquals(SACHA, relire(id).gagnantId);
    }
}
