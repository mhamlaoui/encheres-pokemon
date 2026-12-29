package fr.unilim.pokemon.encheres.modele;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;

import java.time.OffsetDateTime;

/** Une mise n'est jamais modifiée ni supprimée : l'historique reste complet. */
@Entity
public class Mise extends PanacheEntity {

    @ManyToOne(optional = false)
    public Enchere enchere;

    /** L'utilisateur vit dans un autre service : on ne garde que son identifiant. */
    public Long utilisateurId;

    public int montant;

    @Column(name = "date_mise")
    public OffsetDateTime date;

    public Mise() {
    }

    public Mise(Enchere enchere, Long utilisateurId, int montant) {
        this.enchere = enchere;
        this.utilisateurId = utilisateurId;
        this.montant = montant;
        this.date = OffsetDateTime.now();
    }
}
