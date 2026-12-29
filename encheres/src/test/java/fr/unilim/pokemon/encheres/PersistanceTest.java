package fr.unilim.pokemon.encheres;

import fr.unilim.pokemon.encheres.modele.Enchere;
import fr.unilim.pokemon.encheres.modele.Mise;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@QuarkusTest
class PersistanceTest {

    @Test
    void uneEnchereEstRelueAvecSesMises() {
        Long id = QuarkusTransaction.requiringNew().call(() -> {
            Enchere e = Donnees.enchere(Donnees.pikachu(), OffsetDateTime.now().plusMinutes(5));
            assertNull(e.meilleureMise());
            e.mises.add(new Mise(e, 1L, 2100));
            e.mises.add(new Mise(e, 2L, 2300));
            return e.id;
        });

        // Nouvelle transaction : tout est relu depuis la base
        QuarkusTransaction.requiringNew().run(() -> {
            Enchere e = Enchere.findById(id);
            assertEquals("Pikachu", e.pokemon.nom);
            assertEquals(List.of("electrik"), e.pokemon.types);
            assertEquals(6, e.pokemon.stats.size());
            assertEquals("vitesse", e.pokemon.stats.get(5).nom);
            assertEquals(List.of(2100, 2300), e.mises.stream().map(m -> m.montant).toList());
            assertEquals(2L, e.meilleureMise().utilisateurId);
        });
    }
}
