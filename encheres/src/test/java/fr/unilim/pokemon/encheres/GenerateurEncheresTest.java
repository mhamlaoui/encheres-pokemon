package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.client.CatalogueClient;
import fr.unilim.pokemon.encheres.client.PokemonInfo;
import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.StatutEnchere;
import fr.unilim.pokemon.encheres.service.GenerateurEncheres;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class GenerateurEncheresTest {

    @InjectMock
    @RestClient
    CatalogueClient catalogue;

    @Inject
    GenerateurEncheres generateur;

    @BeforeEach
    void fermerLesAutresEncheres() {
        QuarkusTransaction.requiringNew().run(() -> Enchere.update("statut = ?1", StatutEnchere.SANS_PRENEUR));
    }

    private PokemonInfo pokemon(String nom, int totalStats) {
        return new PokemonInfo(1, nom, "Un test", List.of("eau"), List.of(new PokemonInfo.Stat("pv", totalStats)), null);
    }

    @Test
    void ilYAToujoursCinqEncheres() {
        Mockito.when(catalogue.tirerPokemon()).thenReturn(pokemon("Faible", 195));

        generateur.completer();
        assertEquals(5, Enchere.enCours().size());

        generateur.completer(); // rien à ajouter
        assertEquals(5, Enchere.enCours().size());
    }

    @Test
    void auMoinsDeuxEncheresSontAbordables() {
        // Un tirage sur deux est hors de prix
        Mockito.when(catalogue.tirerPokemon())
                .thenReturn(pokemon("Fort", 600), pokemon("Faible", 195), pokemon("Fort", 600),
                        pokemon("Faible", 195), pokemon("Fort", 600));

        generateur.completer();

        List<Enchere> encheres = Enchere.enCours();
        assertEquals(5, encheres.size());
        assertEquals(2, encheres.stream().filter(e -> e.miseAPrix <= 1000).count());
    }

    @Test
    void siRienNEstAbordableOnGardeLeDernierTirage() {
        Mockito.when(catalogue.tirerPokemon()).thenReturn(pokemon("Fort", 600));

        generateur.completer();

        assertEquals(5, Enchere.enCours().size());
    }

    @Test
    void uneCoupureDuCatalogueNeFaitRienPlanter() {
        Mockito.when(catalogue.tirerPokemon()).thenThrow(new RuntimeException("coupure"));

        generateur.completer();

        assertTrue(Enchere.enCours().isEmpty());
    }
}
