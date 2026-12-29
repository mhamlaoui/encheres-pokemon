package fr.unilim.pokemon.encheres.service;

import fr.unilim.pokemon.encheres.modele.Enchere;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.NotFoundException;

import java.util.List;

/** Règles du jeu concernant les enchères. */
@ApplicationScoped
public class EnchereService {

    public List<Enchere> listerEnCours() {
        return Enchere.enCours();
    }

    public Enchere trouver(Long enchereId) {
        Enchere enchere = Enchere.findById(enchereId);
        if (enchere == null) {
            throw new NotFoundException("L'enchère " + enchereId + " n'existe pas.");
        }
        return enchere;
    }
}
