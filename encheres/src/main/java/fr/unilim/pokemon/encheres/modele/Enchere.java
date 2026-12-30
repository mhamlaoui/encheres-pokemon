package fr.unilim.pokemon.encheres.modele;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** La vente d'un Pokémon. Un même Pokémon peut passer par plusieurs enchères. */
@Entity
public class Enchere extends PanacheEntity {

    @ManyToOne(optional = false)
    public Pokemon pokemon;

    /** Null si le vendeur est le système. */
    public Long vendeurId;

    /** Copie du prix de départ : celui du Pokémon change s'il est remis aux enchères. */
    public int miseAPrix;

    public OffsetDateTime dateFin;

    @Enumerated(EnumType.STRING)
    public StatutEnchere statut;

    public Long gagnantId;
    public Integer montantDu;
    public OffsetDateTime echeancePaiement;

    @OneToMany(mappedBy = "enchere", cascade = CascadeType.ALL)
    @OrderBy("id")
    public List<Mise> mises = new ArrayList<>();

    /** Null si personne n'a encore misé. */
    public Mise meilleureMise() {
        return mises.stream().max(Comparator.comparingInt(m -> m.montant)).orElse(null);
    }

    /** Les mises de la plus haute à la plus basse. */
    public List<Mise> misesDecroissantes() {
        return mises.stream().sorted(Comparator.comparingInt((Mise m) -> m.montant).reversed()).toList();
    }

    /** La meilleure mise, ou la mise à prix si personne n'a encore misé. */
    public int prixActuel() {
        Mise meilleure = meilleureMise();
        return meilleure == null ? miseAPrix : meilleure.montant;
    }

    /** Les enchères ouvertes, celles qui finissent en premier d'abord. */
    public static List<Enchere> enCours() {
        return list("statut = ?1 and dateFin > ?2 order by dateFin, id",
                StatutEnchere.EN_COURS, OffsetDateTime.now());
    }

    /** Les enchères dont la date de fin est passée mais qui n'ont pas encore été traitées. */
    public static List<Enchere> aCloturer() {
        return list("statut = ?1 and dateFin <= ?2 order by dateFin, id",
                StatutEnchere.EN_COURS, OffsetDateTime.now());
    }
}
