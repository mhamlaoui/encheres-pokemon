package fr.unilim.pokemon.encheres.service;

import fr.unilim.pokemon.encheres.client.UtilisateurClient;
import fr.unilim.pokemon.encheres.client.UtilisateurInfo;
import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.Mise;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.WebApplicationException;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.time.OffsetDateTime;

/** Règles du jeu concernant les mises. */
@ApplicationScoped
public class MiseService {

    @Inject
    EnchereService encheres;

    @Inject
    @RestClient
    UtilisateurClient utilisateurs;

    public Mise placer(Long enchereId, Long utilisateurId, Integer montant) {
        encheres.trouver(enchereId); // 404 si elle n'existe pas
        if (utilisateurId == null || montant == null || montant < 1) {
            throw new BadRequestException("Il faut un utilisateur et un montant positif.");
        }

        // L'appel réseau est fait avant la transaction, pour ne pas bloquer la base pendant ce temps
        UtilisateurInfo utilisateur = trouverUtilisateur(utilisateurId);
        if (montant > utilisateur.limcoins()) {
            throw new BadRequestException("Fonds insuffisants : vous avez " + utilisateur.limcoins() + " Limcoins.");
        }

        return QuarkusTransaction.requiringNew().call(() -> enregistrer(enchereId, utilisateurId, montant));
    }

    private Mise enregistrer(Long enchereId, Long utilisateurId, int montant) {
        // Le verrou fait passer les mises une par une : deux joueurs ne peuvent pas miser le même montant
        Enchere enchere = Enchere.findById(enchereId, LockModeType.PESSIMISTIC_WRITE);
        verifier(enchere, utilisateurId, montant);

        Mise mise = new Mise(enchere, utilisateurId, montant);
        mise.persist();
        return mise;
    }

    private void verifier(Enchere enchere, Long utilisateurId, int montant) {
        if (enchere.statut != StatutEnchere.EN_COURS || enchere.dateFin.isBefore(OffsetDateTime.now())) {
            throw new BadRequestException("Cette enchère est terminée.");
        }
        if (utilisateurId.equals(enchere.vendeurId)) {
            throw new BadRequestException("Vous ne pouvez pas miser sur votre propre Pokémon.");
        }
        Mise meilleure = enchere.meilleureMise();
        if (meilleure == null && montant < enchere.miseAPrix) {
            throw new BadRequestException("La mise doit être d'au moins " + enchere.miseAPrix + " Limcoins.");
        }
        if (meilleure != null && montant <= meilleure.montant) {
            throw new BadRequestException("La mise doit dépasser " + meilleure.montant + " Limcoins.");
        }
    }

    private UtilisateurInfo trouverUtilisateur(Long utilisateurId) {
        try {
            return utilisateurs.getUtilisateur(utilisateurId);
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() == 404) {
                throw new BadRequestException("L'utilisateur " + utilisateurId + " n'existe pas.");
            }
            throw e;
        }
    }
}
