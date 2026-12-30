package fr.unilim.pokemon.encheres.client;

/** Un montant négatif est un débit. Le même operationId n'est jamais appliqué deux fois. */
public record NouveauMouvement(String operationId, int montant, String motif) {
}
