package fr.unilim.pokemon.encheres.rest;

/** Format d'erreur commun à tous les services (RFC 9457). */
public record Probleme(int status, String title, String detail) {
}
