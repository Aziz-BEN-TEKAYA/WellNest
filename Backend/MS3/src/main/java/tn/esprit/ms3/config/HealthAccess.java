package tn.esprit.ms3.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import tn.esprit.ms3.profile.Profile;
import tn.esprit.ms3.profile.ProfileRepository;

import java.util.Optional;
import java.util.Set;

/**
 * Regle d'acces aux donnees de sante : un senior ne voit et ne modifie que SON profil
 * (userId du profil = "sub" de son token). Aidant et specialiste : seulement le senior qu'ils suivent
 * (claim followed_user_id, attribue par l'administrateur). Admin : tout senior.
 *
 * Les endpoints par profileId ou par id d'element (allergie, traitement, rendez-vous, mesure)
 * retrouvent d'abord le profil proprietaire. Un id inconnu est laisse au service, qui repond 404.
 * Quand wellnest.security.enabled=false, aucune verification n'est faite.
 */
@Component
public class HealthAccess {

    private static final Set<String> SUPPORT_ROLES = Set.of("ROLE_" + Roles.CAREGIVER, "ROLE_" + Roles.SPECIALIST);
    static final String FOLLOWED_CLAIM = "followed_user_id";

    private final boolean enabled;
    private final ProfileRepository repo;

    public HealthAccess(@Value("${wellnest.security.enabled:false}") boolean enabled, ProfileRepository repo) {
        this.enabled = enabled;
        this.repo = repo;
    }

    /** 403 sauf si userId est celui du token, le senior suivi par l'aidant ou le specialiste, ou pour l'admin. */
    public void requireUser(String userId) {
        if (!enabled) {
            return;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt
                && (jwt.getToken().getSubject().equals(userId)
                || jwt.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + Roles.ADMIN))
                || (userId != null && userId.equals(jwt.getToken().getClaimAsString(FOLLOWED_CLAIM))
                    && jwt.getAuthorities().stream().anyMatch(a -> SUPPORT_ROLES.contains(a.getAuthority()))))) {
            return;
        }
        throw new AccessDeniedException("Vous ne pouvez acceder qu'a votre propre profil de sante");
    }

    /** 403 sauf si userId est celui du token, ou si l'appelant est admin (journal d'acces du senior). */
    public void requireSelf(String userId) {
        if (!enabled) {
            return;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt
                && (jwt.getToken().getSubject().equals(userId)
                || jwt.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + Roles.ADMIN)))) {
            return;
        }
        throw new AccessDeniedException("Seul le senior peut voir qui a consulte son dossier");
    }

    public void requireProfile(Long profileId) {
        if (enabled) check(repo.findById(profileId));
    }

    public void requireAllergy(Long id) {
        if (enabled) check(repo.findByAllergies_Id(id));
    }

    public void requireTreatment(Long id) {
        if (enabled) check(repo.findByTreatments_Id(id));
    }

    public void requireAppointment(Long id) {
        if (enabled) check(repo.findByAppointments_Id(id));
    }

    public void requireMeasurement(Long id) {
        if (enabled) check(repo.findByMeasurements_Id(id));
    }

    private void check(Optional<Profile> owner) {
        owner.ifPresent(p -> requireUser(p.getUserId()));
    }
}
