package tn.esprit.ms1.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** F3.2 : preference ou restriction alimentaire declaree par le retraite. */
@Entity
public class PreferenceAlimentaire {

    @Id
    private String id = UUID.randomUUID().toString();

    @NotBlank
    private String utilisateurId;

    /** Texte affiche, ex. « Sans lactose » ou « Peu sale, conseil medical ». */
    @NotBlank
    private String libelle;

    @NotNull
    @Enumerated(EnumType.STRING)
    private TypePreference type;

    /** Contrainte mise en avant (medicale ou importante). */
    private boolean important = false;

    /** Mot-cle optionnel cherche dans les aliments des repas (ex. « lait »), pour avertir. */
    private String motCle;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUtilisateurId() { return utilisateurId; }
    public void setUtilisateurId(String utilisateurId) { this.utilisateurId = utilisateurId; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public TypePreference getType() { return type; }
    public void setType(TypePreference type) { this.type = type; }
    public boolean isImportant() { return important; }
    public void setImportant(boolean important) { this.important = important; }
    public String getMotCle() { return motCle; }
    public void setMotCle(String motCle) { this.motCle = motCle; }
}
