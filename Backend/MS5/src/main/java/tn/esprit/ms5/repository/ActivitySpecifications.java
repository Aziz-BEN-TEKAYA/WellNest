package tn.esprit.ms5.repository;

import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import tn.esprit.ms5.entity.Activity;
import tn.esprit.ms5.entity.enums.ActivityCategory;
import tn.esprit.ms5.entity.enums.ActivityStatus;
import tn.esprit.ms5.entity.enums.ActivityType;
import tn.esprit.ms5.entity.enums.ActivityVisibility;

/**
 * Criteres reutilisables des listes publiques. La condition "visibilite = CATALOG" est ecrite en dur
 * dans catalogNotCancelled() : aucun parametre utilisateur ne peut la modifier.
 * Periode [from, to[ : borne basse incluse, borne haute exclue.
 */
public final class ActivitySpecifications {

    private ActivitySpecifications() {
    }

    /** A venir : CATALOG, non annulee, debut apres maintenant et dans [from, to[. */
    public static Specification<Activity> upcoming(LocalDateTime now, ActivityCategory category,
                                                   ActivityType type, String city,
                                                   LocalDateTime from, LocalDateTime to) {
        return catalogNotCancelled()
                .and(startsAfter(now))
                .and(startsInRange(from, to))
                .and(hasCategory(category))
                .and(hasType(type))
                .and(inCity(city));
    }

    /** Passees : CATALOG, non annulee, fin avant maintenant et dans [from, to[. */
    public static Specification<Activity> past(LocalDateTime now, ActivityCategory category,
                                               ActivityType type, String city,
                                               LocalDateTime from, LocalDateTime to) {
        return catalogNotCancelled()
                .and(endsBefore(now))
                .and(endsInRange(from, to))
                .and(hasCategory(category))
                .and(hasType(type))
                .and(inCity(city));
    }

    static Specification<Activity> catalogNotCancelled() {
        return (root, query, cb) -> cb.and(
                cb.equal(root.get("visibility"), ActivityVisibility.CATALOG),
                cb.notEqual(root.get("status"), ActivityStatus.CANCELLED));
    }

    static Specification<Activity> startsAfter(LocalDateTime now) {
        return (root, query, cb) -> cb.greaterThan(root.<LocalDateTime>get("startDateTime"), now);
    }

    static Specification<Activity> endsBefore(LocalDateTime now) {
        return (root, query, cb) -> cb.lessThan(root.<LocalDateTime>get("endDateTime"), now);
    }

    static Specification<Activity> startsInRange(LocalDateTime from, LocalDateTime to) {
        return (root, query, cb) -> cb.and(
                cb.greaterThanOrEqualTo(root.<LocalDateTime>get("startDateTime"), from),
                cb.lessThan(root.<LocalDateTime>get("startDateTime"), to));
    }

    static Specification<Activity> endsInRange(LocalDateTime from, LocalDateTime to) {
        return (root, query, cb) -> cb.and(
                cb.greaterThanOrEqualTo(root.<LocalDateTime>get("endDateTime"), from),
                cb.lessThan(root.<LocalDateTime>get("endDateTime"), to));
    }

    static Specification<Activity> hasCategory(ActivityCategory category) {
        return (root, query, cb) -> category == null
                ? cb.conjunction()
                : cb.equal(root.get("category"), category);
    }

    static Specification<Activity> hasType(ActivityType type) {
        return (root, query, cb) -> type == null
                ? cb.conjunction()
                : cb.equal(root.get("type"), type);
    }

    /** Ville sans tenir compte de la casse ; filtre ignore si vide. */
    static Specification<Activity> inCity(String city) {
        return (root, query, cb) -> {
            if (city == null || city.isBlank()) {
                return cb.conjunction();
            }
            return cb.equal(cb.lower(root.<String>get("city")), city.trim().toLowerCase(Locale.ROOT));
        };
    }
}