package fr.unilim.pokemon.encheres.client;

/** Réponse du service Utilisateurs. Les champs dont on n'a pas besoin sont ignorés. */
public record UtilisateurInfo(Long id, String nom, int limcoins) {
}
