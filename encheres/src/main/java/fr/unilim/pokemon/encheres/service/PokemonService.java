package fr.unilim.pokemon.encheres.service;

import fr.unilim.pokemon.encheres.client.NouveauMouvement;
import fr.unilim.pokemon.encheres.client.UtilisateurClient;
import fr.unilim.pokemon.encheres.modele.EtatPokemon;
import fr.unilim.pokemon.encheres.modele.Pokemon;
import io.quarkus.logging.Log;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ClientErrorException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.ServiceUnavailableException;
import jakarta.ws.rs.WebApplicationException;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.util.List;

/** Ce qu'un joueur peut faire avec les Pokémon qu'il possède. */
@ApplicationScoped
public class PokemonService {

    @Inject
    @RestClient
    UtilisateurClient utilisateurs;

    public List<Pokemon> listerCollection(Long proprietaireId) {
        if (proprietaireId == null) {
            throw new BadRequestException("Il faut préciser le propriétaire.");
        }
        return Pokemon.list("proprietaireId = ?1 and etat <> ?2 order by id", proprietaireId, EtatPokemon.VENDU);
    }

    /** Vend le Pokémon au système, à sa valeur réelle. Il quitte le jeu définitivement. */
    public void vendre(Long pokemonId, Long utilisateurId) {
        // Le Pokémon est marqué vendu avant le versement : il ne peut donc pas être vendu deux fois
        Pokemon pokemon = QuarkusTransaction.requiringNew().call(() -> {
            Pokemon p = verrouillerDisponible(pokemonId, utilisateurId);
            p.etat = EtatPokemon.VENDU;
            return p;
        });
        try {
            verserLePrix(pokemon);
        } catch (RuntimeException e) {
            Log.warn("Revente du Pokémon " + pokemonId + " non versée : " + e.getMessage());
            throw new ServiceUnavailableException(
                    "Le Pokémon est vendu, mais le versement est retardé. Il sera fait automatiquement.");
        }
    }

    /** Un Pokémon vendu qui a encore un propriétaire est une revente dont l'argent n'a pas été versé. */
    @Scheduled(every = "10s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    public void verserLesReventesEnRetard() {
        List<Pokemon> enRetard = QuarkusTransaction.requiringNew().call(() ->
                Pokemon.list("etat = ?1 and proprietaireId is not null", EtatPokemon.VENDU));

        for (Pokemon pokemon : enRetard) {
            try {
                verserLePrix(pokemon);
            } catch (RuntimeException e) {
                Log.warn("Revente du Pokémon " + pokemon.id + " toujours pas versée : " + e.getMessage());
            }
        }
    }

    /** Peut être rejoué sans risque : l'operationId est toujours le même pour un Pokémon. */
    private void verserLePrix(Pokemon pokemon) {
        try {
            utilisateurs.enregistrerMouvement(pokemon.proprietaireId, new NouveauMouvement(
                    "revente-" + pokemon.id, pokemon.valeurReelle, "Revente de " + pokemon.nom));
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() != 404) {
                throw e;
            }
            // Le joueur a été supprimé : il n'y a plus personne à payer
        }
        QuarkusTransaction.requiringNew().run(() -> {
            Pokemon p = Pokemon.findById(pokemon.id);
            p.proprietaireId = null;
        });
    }

    /** Verrouille le Pokémon et vérifie que ce joueur peut en faire quelque chose. */
    private Pokemon verrouillerDisponible(Long pokemonId, Long utilisateurId) {
        if (utilisateurId == null) {
            throw new BadRequestException("Il faut préciser l'utilisateur.");
        }
        Pokemon pokemon = Pokemon.findById(pokemonId, LockModeType.PESSIMISTIC_WRITE);
        if (pokemon == null) {
            throw new NotFoundException("Le Pokémon " + pokemonId + " n'existe pas.");
        }
        if (pokemon.etat == EtatPokemon.VENDU) {
            throw new ClientErrorException("Ce Pokémon est déjà vendu.", 409);
        }
        if (!utilisateurId.equals(pokemon.proprietaireId)) {
            throw new ForbiddenException("Ce Pokémon ne vous appartient pas.");
        }
        if (pokemon.etat != EtatPokemon.DISPONIBLE) {
            throw new ClientErrorException("Ce Pokémon est en vente ou en entraînement.", 409);
        }
        return pokemon;
    }
}
