package fr.unilim.pokemon.encheres.service;

import fr.unilim.pokemon.encheres.client.CatalogueClient;
import fr.unilim.pokemon.encheres.client.PokemonInfo;
import fr.unilim.pokemon.encheres.modele.Enchere;
import io.quarkus.logging.Log;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.util.List;

/** Fait en sorte qu'il y ait toujours assez de Pokémon en vente. */
@ApplicationScoped
public class GenerateurEncheres {

    /** Un nouveau joueur a 1000 Limcoins : il lui faut des Pokémon à ce prix. */
    static final int PRIX_ABORDABLE = 1000;
    static final int MINIMUM_ABORDABLES = 2;
    static final int ESSAIS_MAX = 15;

    @Inject
    @RestClient
    CatalogueClient catalogue;

    @Inject
    Estimation estimation;

    @Inject
    EnchereService encheres;

    @ConfigProperty(name = "jeu.encheres.minimum")
    int minimum;

    @Scheduled(every = "10s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    public void completer() {
        List<Enchere> enCours = encheres.listerEnCours();
        long abordables = enCours.stream().filter(e -> e.miseAPrix <= PRIX_ABORDABLE).count();

        try {
            for (int i = enCours.size(); i < minimum; i++) {
                boolean abordable = creerEnchere(abordables < MINIMUM_ABORDABLES);
                if (abordable) {
                    abordables++;
                }
            }
        } catch (RuntimeException e) {
            // On réessaiera au prochain passage
            Log.warn("Catalogue indisponible, pas de nouvelle enchère : " + e.getMessage());
        }
    }

    /** Tire des Pokémon jusqu'à en trouver un abordable si on en a besoin. Renvoie vrai si celui créé l'est. */
    private boolean creerEnchere(boolean besoinAbordable) {
        PokemonInfo pokemon;
        int valeur;
        int prix;
        int essais = 0;
        do {
            pokemon = catalogue.tirerPokemon();
            valeur = estimation.valeurReelle(pokemon);
            prix = estimation.miseAPrix(valeur);
            essais++;
        } while (besoinAbordable && prix > PRIX_ABORDABLE && essais < ESSAIS_MAX);

        encheres.ouvrir(pokemon, valeur, prix);
        return prix <= PRIX_ABORDABLE;
    }
}
