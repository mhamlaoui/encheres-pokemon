package fr.unilim.pokemon.encheres.service;

import fr.unilim.pokemon.encheres.client.NouveauMouvement;
import fr.unilim.pokemon.encheres.client.UtilisateurClient;
import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.EtatPokemon;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;
import io.quarkus.logging.Log;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.ServiceUnavailableException;
import jakarta.ws.rs.WebApplicationException;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Paiement d'une enchère. L'argent et le Pokémon sont dans deux services différents, donc une seule
 * transaction ne suffit pas : on note que le paiement commence, on débite, puis on donne le Pokémon.
 */
@ApplicationScoped
public class PaiementService {

    @Inject
    EnchereService encheres;

    @Inject
    @RestClient
    UtilisateurClient utilisateurs;

    /** Les paiements traités en ce moment, pour que la reprise automatique ne s'en mêle pas. */
    private final Set<Long> enTraitement = ConcurrentHashMap.newKeySet();

    public Enchere payer(Long enchereId, Long utilisateurId) {
        if (!enTraitement.add(enchereId)) {
            throw new ClientErrorException("Un paiement est déjà en cours pour cette enchère.", 409);
        }
        try {
            Enchere enchere = QuarkusTransaction.requiringNew().call(() -> commencer(enchereId, utilisateurId));
            terminer(enchere);
        } finally {
            enTraitement.remove(enchereId);
        }
        return encheres.trouver(enchereId);
    }

    /** Reprend les paiements restés PAIEMENT_EN_COURS après une panne ou un redémarrage. */
    @Scheduled(every = "10s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    public void reprendre() {
        List<Long> interrompus = QuarkusTransaction.requiringNew().call(() ->
                Enchere.<Enchere>list("statut", StatutEnchere.PAIEMENT_EN_COURS).stream().map(e -> e.id).toList());

        for (Long enchereId : interrompus) {
            if (enTraitement.add(enchereId)) {
                try {
                    reprendre(enchereId);
                } finally {
                    enTraitement.remove(enchereId);
                }
            }
        }
    }

    private void reprendre(Long enchereId) {
        // Le paiement a pu se terminer entre la lecture de la liste et maintenant
        Enchere enchere = QuarkusTransaction.requiringNew().call(() -> Enchere.findById(enchereId));
        if (enchere.statut != StatutEnchere.PAIEMENT_EN_COURS) {
            return;
        }
        try {
            terminer(enchere);
        } catch (WebApplicationException e) {
            Log.warn("Reprise du paiement de l'enchère " + enchereId + " : " + e.getMessage());
        }
    }

    /** Étapes 2 et 3. */
    private void terminer(Enchere enchere) {
        try {
            deplacerArgent(enchere);
        } catch (BadRequestException e) {
            // Rien n'a été débité : le joueur peut réessayer ou abandonner
            changerStatut(enchere.id, StatutEnchere.EN_ATTENTE_PAIEMENT);
            throw e;
        } catch (RuntimeException e) {
            // On ne sait pas si le débit a eu lieu : l'enchère reste PAIEMENT_EN_COURS, reprendre() s'en occupera
            Log.warn("Paiement de l'enchère " + enchere.id + " interrompu : " + e.getMessage());
            throw new ServiceUnavailableException(
                    "Le service Utilisateurs ne répond pas, le paiement sera repris automatiquement.");
        }
        changerStatut(enchere.id, StatutEnchere.PAYEE);
    }

    /** Le gagnant renonce : la clôture proposera l'enchère au joueur suivant à son prochain passage. */
    public void abandonner(Long enchereId, Long utilisateurId) {
        QuarkusTransaction.requiringNew().run(() -> verifierGagnant(enchereId, utilisateurId).ecarterGagnant());
    }

    /** Étape 1 : vérifie la demande et réserve l'enchère. */
    private Enchere commencer(Long enchereId, Long utilisateurId) {
        Enchere enchere = verifierGagnant(enchereId, utilisateurId);
        if (enchere.echeancePaiement.isBefore(OffsetDateTime.now())) {
            throw new ClientErrorException("Le délai de paiement est dépassé.", 409);
        }
        enchere.statut = StatutEnchere.PAIEMENT_EN_COURS;
        return enchere;
    }

    /** Verrouille l'enchère et vérifie que ce joueur doit bien la payer. */
    private Enchere verifierGagnant(Long enchereId, Long utilisateurId) {
        if (utilisateurId == null) {
            throw new BadRequestException("Il faut préciser l'utilisateur.");
        }
        encheres.trouver(enchereId); // 404 si elle n'existe pas
        Enchere enchere = Enchere.findById(enchereId, LockModeType.PESSIMISTIC_WRITE);
        Enchere.getEntityManager().refresh(enchere); // relit l'état, une autre demande a pu passer avant
        if (enchere.statut != StatutEnchere.EN_ATTENTE_PAIEMENT) {
            throw new ClientErrorException("Cette enchère n'attend pas de paiement.", 409);
        }
        if (!utilisateurId.equals(enchere.gagnantId)) {
            throw new ForbiddenException("Vous n'avez pas gagné cette enchère.");
        }
        return enchere;
    }

    /** Étape 2 : débite le gagnant et crédite le vendeur. Peut être rejouée sans risque grâce aux operationId. */
    private void deplacerArgent(Enchere enchere) {
        try {
            utilisateurs.enregistrerMouvement(enchere.gagnantId, new NouveauMouvement(
                    "paiement-" + enchere.id + "-" + enchere.gagnantId, -enchere.montantDu,
                    "Paiement de l'enchère " + enchere.id));
        } catch (WebApplicationException e) {
            int code = e.getResponse().getStatus();
            if (code == 400 || code == 404) {
                throw new BadRequestException("Fonds insuffisants pour payer " + enchere.montantDu + " Limcoins.");
            }
            throw e;
        }
        if (enchere.vendeurId != null) {
            crediterVendeur(enchere);
        }
    }

    private void crediterVendeur(Enchere enchere) {
        try {
            utilisateurs.enregistrerMouvement(enchere.vendeurId, new NouveauMouvement(
                    "vente-" + enchere.id, enchere.montantDu, "Vente de " + enchere.pokemon.nom));
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() != 404) {
                throw new IllegalStateException("crédit du vendeur impossible", e);
            }
            // Le vendeur a été supprimé : la vente se termine quand même
        }
    }

    /** Étape 3 : termine le paiement, ou remet l'enchère en attente si le débit a été refusé. */
    private void changerStatut(Long enchereId, StatutEnchere statut) {
        QuarkusTransaction.requiringNew().run(() -> {
            Enchere enchere = Enchere.findById(enchereId);
            enchere.statut = statut;
            if (statut == StatutEnchere.PAYEE) {
                enchere.pokemon.proprietaireId = enchere.gagnantId;
                enchere.pokemon.etat = EtatPokemon.DISPONIBLE;
            }
        });
    }
}
