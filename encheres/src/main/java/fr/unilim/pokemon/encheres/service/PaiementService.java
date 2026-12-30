package fr.unilim.pokemon.encheres.service;

import fr.unilim.pokemon.encheres.client.NouveauMouvement;
import fr.unilim.pokemon.encheres.client.UtilisateurClient;
import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.EtatPokemon;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;
import io.quarkus.logging.Log;
import io.quarkus.narayana.jta.QuarkusTransaction;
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

    public Enchere payer(Long enchereId, Long utilisateurId) {
        Enchere enchere = QuarkusTransaction.requiringNew().call(() -> commencer(enchereId, utilisateurId));
        try {
            deplacerArgent(enchere);
        } catch (BadRequestException e) {
            // Rien n'a été débité : le joueur peut réessayer ou abandonner
            changerStatut(enchereId, StatutEnchere.EN_ATTENTE_PAIEMENT);
            throw e;
        } catch (RuntimeException e) {
            // On ne sait pas si le débit a eu lieu : l'enchère reste PAIEMENT_EN_COURS
            Log.warn("Paiement de l'enchère " + enchereId + " interrompu : " + e.getMessage());
            throw new ServiceUnavailableException("Le service Utilisateurs ne répond pas, paiement interrompu.");
        }
        changerStatut(enchereId, StatutEnchere.PAYEE);
        return encheres.trouver(enchereId);
    }

    /** Étape 1 : vérifie la demande et réserve l'enchère. */
    private Enchere commencer(Long enchereId, Long utilisateurId) {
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
        if (enchere.echeancePaiement.isBefore(OffsetDateTime.now())) {
            throw new ClientErrorException("Le délai de paiement est dépassé.", 409);
        }
        enchere.statut = StatutEnchere.PAIEMENT_EN_COURS;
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
