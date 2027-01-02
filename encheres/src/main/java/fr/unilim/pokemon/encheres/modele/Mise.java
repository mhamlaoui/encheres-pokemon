package fr.unilim.pokemon.encheres.modele;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;

import java.time.OffsetDateTime;

/** une mise n'est jamais modifiée ni supprimée l'historique reste complet */
@Entity
public class Mise extends PanacheEntity {

    @ManyToOne(optional = false)
    public Enchere enchere; // enchere sur laquelle on mise

    /**
     * id de l'utilisateur qui a misé, l'utilisateur est dans un autre service
     */
    public Long utilisateurId;
    // montant misé
    public int montant;
    // date et heure de la mise, on utilise le @column pour renommer car date est
    // déja utilisé en SQL sinon
    // conflit
    @Column(name = "date_mise")
    public OffsetDateTime date;

    // constructeur pour JPA
    public Mise() {
    }

    // constructeur réel, on utilise offsetdatetime.now() pour
    // indiquer le moment de
    // la mise réelle

    public Mise(Enchere enchere, Long utilisateurId, int montant) {
        this.enchere = enchere;
        this.utilisateurId = utilisateurId;
        this.montant = montant;
        this.date = OffsetDateTime.now();
    }
}
