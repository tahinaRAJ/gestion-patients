package gestionpatients.dto;

import gestionpatients.entity.Personne;

/**
 * Patient tel qu'il est renvoye par l'API JSON.
 * On ne serialise jamais l'entite Personne directement : elle contient le mot de passe (hache).
 */
public record PatientDto(
        Long id,
        String nom,
        String prenom,
        String dateNaissance,
        String lieuNaissance,
        String sexe,
        String adresse,
        String telephone,
        String email,
        String dateModification) {

    public static PatientDto depuis(Personne p) {
        return new PatientDto(
                p.getId(),
                p.getNom(),
                p.getPrenom(),
                p.getDateNaissance() == null ? null : p.getDateNaissance().toString(),
                p.getLieuNaissance(),
                p.getSexe() == null ? null : p.getSexe().getLibelle(),
                p.getAdresse(),
                p.getTelephone(),
                p.getEmail(),
                p.getDateModification() == null ? null : p.getDateModification().toString());
    }
}
