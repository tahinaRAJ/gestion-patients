package gestionpatients.controller;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;

import dev.framework.annotation.Auth;
import dev.framework.annotation.Controller;
import dev.framework.annotation.Rest;
import dev.framework.annotation.UrlMapping;
import dev.framework.util.Injection;
import dev.framework.util.ViewUtil;
import gestionpatients.dto.PatientDto;
import gestionpatients.entity.Personne;
import gestionpatients.entity.Role;
import gestionpatients.service.PersonneService;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Patients : CRUD reserve aux medecins, fiche et API JSON.
 *
 *   GET  /patients                -> liste
 *   GET  /patients/nouveau        -> formulaire vide
 *   POST /patients/ajouter        -> creation
 *   GET  /patients/modifier?id=   -> formulaire pre-rempli
 *   POST /patients/modifier       -> mise a jour
 *   POST /patients/supprimer      -> suppression (id dans le formulaire)
 *   GET  /patients/fiche?id=      -> fiche du patient avec son QR code (URL contenue dans le QR)
 *   GET  /patients/api            -> getAll   : tous les patients en JSON (public)
 *   GET  /patients/api/find?id=   -> findById : un patient en JSON (public, 404 si absent)
 *
 * Le parametre "Personne patient" est rempli par BindParam depuis les champs du formulaire.
 */
@Controller("/patients")
public class PatientController {

    private final PersonneService personneService;
    private final String cdnUrl;

    public PatientController(PersonneService personneService, @Value("${cdn.url}") String cdnUrl) {
        this.personneService = personneService;
        this.cdnUrl = cdnUrl;
    }

    @UrlMapping(value = "/api", method = "GET")
    @Rest
    public List<PatientDto> getAll() {
        return personneService.listerParRole(Role.PATIENT).stream().map(PatientDto::depuis).toList();
    }

    @UrlMapping(value = "/api/find", method = "GET")
    @Rest
    public Object findById(Long id, HttpServletResponse response) {
        return personneService.trouverPatient(id)
                .<Object>map(PatientDto::depuis)
                .orElseGet(() -> {
                    response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                    return Map.of("erreur", "Patient introuvable : " + id);
                });
    }

    /**
     * Fiche d'un patient, ouverte en scannant son QR code.
     * Un medecin voit toutes les fiches ; un patient ne voit que la sienne.
     */
    @UrlMapping(value = "/fiche", method = "GET")
    @Auth
    public ViewUtil fiche(Long id, Injection session) {
        boolean medecin = Role.MEDECIN.equals(session.getSessionAttribute("role"));
        boolean luiMeme = id != null && id.equals(session.getSessionAttribute("userId"));
        if (!medecin && !luiMeme) {
            return Vues.redirection("/personnes");
        }
        return personneService.trouverPatient(id)
                .map(p -> {
                    ViewUtil vue = Vues.vue("patient-fiche");
                    Vues.ajouter(vue, "patient", p);
                    Vues.ajouter(vue, "qrcode", cdnUrl + "/patient/" + p.getId() + "/qrcode/" + p.getId() + "-qrcode.jpeg");
                    return vue;
                })
                .orElseGet(() -> Vues.redirection(medecin ? "/patients" : "/personnes"));
    }

    @UrlMapping(method = "GET")
    @Auth(roles = "MEDECIN")
    public ViewUtil liste() {
        ViewUtil vue = Vues.vue("patients");
        vue.addValue("patients", personneService.listerParRole(Role.PATIENT));
        return vue;
    }

    @UrlMapping(value = "/nouveau", method = "GET")
    @Auth(roles = "MEDECIN")
    public ViewUtil nouveau() {
        return formulaire(new Personne(), null);
    }

    @UrlMapping(value = "/ajouter", method = "POST")
    @Auth(roles = "MEDECIN")
    public ViewUtil ajouter(Personne patient) {
        try {
            personneService.ajouterPatient(patient);
            return Vues.redirection("/patients");
        } catch (IllegalArgumentException e) {
            patient.setId(null);
            return formulaire(patient, e.getMessage());
        }
    }

    @UrlMapping(value = "/modifier", method = "GET")
    @Auth(roles = "MEDECIN")
    public ViewUtil modifier(Long id) {
        return personneService.trouverPatient(id)
                .map(p -> formulaire(p, null))
                .orElseGet(() -> Vues.redirection("/patients"));
    }

    @UrlMapping(value = "/modifier", method = "POST")
    @Auth(roles = "MEDECIN")
    public ViewUtil enregistrer(Personne patient) {
        try {
            personneService.modifierPatient(patient);
            return Vues.redirection("/patients");
        } catch (IllegalArgumentException e) {
            return formulaire(patient, e.getMessage());
        }
    }

    @UrlMapping(value = "/supprimer", method = "POST")
    @Auth(roles = "MEDECIN")
    public ViewUtil supprimer(Long id) {
        personneService.supprimerPatient(id);
        return Vues.redirection("/patients");
    }

    private ViewUtil formulaire(Personne patient, String erreur) {
        // Le mot de passe (hache) ne doit jamais repartir vers le navigateur
        patient.setMotDePasse(null);
        ViewUtil vue = Vues.vue("patient-form");
        Vues.ajouter(vue, "patient", patient);
        vue.addValue("sexes", personneService.listerSexes());
        if (erreur != null) {
            vue.addValue("erreur", erreur);
        }
        return vue;
    }
}
