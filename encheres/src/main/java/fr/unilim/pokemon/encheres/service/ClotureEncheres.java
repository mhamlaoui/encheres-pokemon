package fr.unilim.pokemon.encheres.service;

import fr.unilim.pokemon.encheres.client.UtilisateurClient;
import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.EtatPokemon;
import fr.unilim.pokemon.encheres.modele.Mise;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;
import io.quarkus.logging.Log;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.ws.rs.WebApplicationException;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

/** Termine les enchères arrivées à leur date de fin, désigne le gagnant et surveille le délai de paiement. */
@ApplicationScoped
public class ClotureEncheres {

    @Inject
    @RestClient
    UtilisateurClient utilisateurs;

    @ConfigProperty(name = "jeu.paiement.delai")
    Duration delaiPaiement;

    @Scheduled(every = "5s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    public void cloturer() {
        ecarterLesRetardataires();

        List<Long> terminees = QuarkusTransaction.requiringNew().call(() ->
                Enchere.aCloturer().stream().map(e -> e.id).toList());

        for (Long enchereId : terminees) {
            try {
                cloturer(enchereId);
            } catch (RuntimeException e) {
                // L'enchère reste EN_COURS : on réessaiera au prochain passage
                Log.warn("Clôture de l'enchère " + enchereId + " reportée : " + e.getMessage());
            }
        }
    }

    /** Un gagnant qui n'a pas payé à temps perd l'enchère, comme s'il l'avait abandonnée. */
    private void ecarterLesRetardataires() {
        List<Long> impayees = QuarkusTransaction.requiringNew().call(() ->
                Enchere.impayees().stream().map(e -> e.id).toList());

        for (Long enchereId : impayees) {
            QuarkusTransaction.requiringNew().run(() -> {
                Enchere enchere = Enchere.findById(enchereId, LockModeType.PESSIMISTIC_WRITE);
                // Le joueur a pu payer ou abandonner juste avant le verrou
                if (enchere.statut == StatutEnchere.EN_ATTENTE_PAIEMENT) {
                    enchere.ecarterGagnant();
                }
            });
        }
    }

    private void cloturer(Long enchereId) {
        // Le verrou attend la fin d'une mise en cours d'enregistrement, pour ne pas l'oublier
        List<Mise> candidates = QuarkusTransaction.requiringNew().call(() -> {
            Enchere enchere = Enchere.findById(enchereId, LockModeType.PESSIMISTIC_WRITE);
            return enchere.misesDesCandidats();
        });

        // Les appels réseau sont faits hors transaction
        Mise gagnante = candidates.stream().filter(this::peutPayer).findFirst().orElse(null);

        QuarkusTransaction.requiringNew().run(() -> {
            Enchere enchere = Enchere.findById(enchereId);
            if (gagnante == null) {
                terminerSansPreneur(enchere);
            } else {
                attendrePaiement(enchere, gagnante);
            }
        });
    }

    private void attendrePaiement(Enchere enchere, Mise gagnante) {
        enchere.statut = StatutEnchere.EN_ATTENTE_PAIEMENT;
        enchere.gagnantId = gagnante.utilisateurId;
        enchere.montantDu = gagnante.montant;
        enchere.echeancePaiement = OffsetDateTime.now().plus(delaiPaiement);
    }

    /** Le Pokémon revient à son vendeur, ou quitte le jeu si le vendeur était le système. */
    private void terminerSansPreneur(Enchere enchere) {
        enchere.statut = StatutEnchere.SANS_PRENEUR;
        enchere.pokemon.etat = enchere.vendeurId == null ? EtatPokemon.VENDU : EtatPokemon.DISPONIBLE;
    }

    /** Le solde a pu baisser depuis la mise, et le joueur a pu être supprimé. */
    private boolean peutPayer(Mise mise) {
        try {
            return utilisateurs.getUtilisateur(mise.utilisateurId).limcoins() >= mise.montant;
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() == 404) {
                return false;
            }
            throw e;
        }
    }
}
