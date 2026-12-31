package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.client.UtilisateurClient;
import fr.unilim.pokemon.encheres.client.UtilisateurInfo;
import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.EtatPokemon;
import fr.unilim.pokemon.encheres.modele.Mise;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;
import fr.unilim.pokemon.encheres.service.ClotureEncheres;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.ProcessingException;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class ClotureEncheresTest {

    static final long SACHA = 1;
    static final long ONDINE = 2;
    static final long SUPPRIME = 99;
    static final long VENDEUR = 7;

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
        solde(SACHA, 1000);
        solde(ONDINE, 1000);
        Mockito.when(utilisateurs.getUtilisateur(SUPPRIME)).thenThrow(new NotFoundException());
    }

    private void solde(long id, int limcoins) {
        Mockito.doReturn(new UtilisateurInfo(id, "Joueur " + id, limcoins)).when(utilisateurs).getUtilisateur(id);
    }

    private Enchere terminee(Long vendeurId, Mise... mises) {
        return creer(OffsetDateTime.now().minusSeconds(1), vendeurId, mises);
    }

    private Enchere creer(OffsetDateTime dateFin, Long vendeurId, Mise... mises) {
        return QuarkusTransaction.requiringNew().call(() -> {
            Enchere e = Donnees.enchere(Donnees.pikachu(), dateFin);
            e.vendeurId = vendeurId;
            for (Mise mise : mises) {
                mise.enchere = e;
                e.mises.add(mise);
            }
            return e;
        });
    }

    private Mise mise(long utilisateurId, int montant) {
        return new Mise(null, utilisateurId, montant);
    }

    private Enchere relire(Enchere enchere) {
        return QuarkusTransaction.requiringNew().call(() -> Enchere.findById(enchere.id));
    }

    private void verifierGagnant(Enchere enchere, long gagnantId, int montantDu) {
        Enchere e = relire(enchere);
        assertEquals(StatutEnchere.EN_ATTENTE_PAIEMENT, e.statut);
        assertEquals(gagnantId, e.gagnantId);
        assertEquals(montantDu, e.montantDu);
        assertTrue(e.echeancePaiement.isAfter(OffsetDateTime.now().plusMinutes(4)));
        assertEquals(EtatPokemon.EN_VENTE, e.pokemon.etat);
    }

    @Test
    void laMeilleureMiseGagne() {
        Enchere e = terminee(null, mise(SACHA, 500), mise(ONDINE, 600), mise(SACHA, 700));
        cloture.cloturer();
        verifierGagnant(e, SACHA, 700);
    }

    @Test
    void unSeulJoueur() {
        Enchere e = terminee(null, mise(ONDINE, 500));
        cloture.cloturer();
        verifierGagnant(e, ONDINE, 500);
    }

    @Test
    void sansMiseLePokemonDuSystemeQuitteLeJeu() {
        Enchere e = terminee(null);
        cloture.cloturer();

        assertEquals(StatutEnchere.SANS_PRENEUR, relire(e).statut);
        assertEquals(EtatPokemon.VENDU, relire(e).pokemon.etat);
        assertNull(relire(e).gagnantId);
    }

    @Test
    void sansMiseLePokemonDUnJoueurLuiRevient() {
        Enchere e = terminee(VENDEUR);
        cloture.cloturer();

        assertEquals(StatutEnchere.SANS_PRENEUR, relire(e).statut);
        assertEquals(EtatPokemon.DISPONIBLE, relire(e).pokemon.etat);
    }

    @Test
    void leJoueurSuivantGagneSiLeMeilleurNePeutPlusPayer() {
        solde(SACHA, 699);
        Enchere e = terminee(null, mise(ONDINE, 600), mise(SACHA, 700));
        cloture.cloturer();
        verifierGagnant(e, ONDINE, 600);
    }

    @Test
    void unJoueurSupprimeEstIgnore() {
        Enchere e = terminee(null, mise(SUPPRIME, 700));
        cloture.cloturer();
        assertEquals(StatutEnchere.SANS_PRENEUR, relire(e).statut);
    }

    @Test
    void uneEnchereOuverteNEstPasTouchee() {
        Enchere e = creer(OffsetDateTime.now().plusMinutes(1), null, mise(SACHA, 500));
        cloture.cloturer();
        assertEquals(StatutEnchere.EN_COURS, relire(e).statut);
    }

    @Test
    void siUtilisateursEstArreteOnReessaiePlusTard() {
        Enchere e = terminee(null, mise(SACHA, 700));
        Mockito.doThrow(new ProcessingException("connexion refusée")).when(utilisateurs).getUtilisateur(SACHA);
        cloture.cloturer();
        assertEquals(StatutEnchere.EN_COURS, relire(e).statut);

        solde(SACHA, 1000);
        cloture.cloturer();
        verifierGagnant(e, SACHA, 700);
    }

    @Test
    void unJoueurQuiNePeutPasPayerNeGagnePasAvecUneMisePlusBasse() {
        solde(SACHA, 650);
        Enchere e = terminee(null, mise(ONDINE, 500), mise(SACHA, 600), mise(SACHA, 700));
        cloture.cloturer();
        verifierGagnant(e, ONDINE, 500);
    }
}
