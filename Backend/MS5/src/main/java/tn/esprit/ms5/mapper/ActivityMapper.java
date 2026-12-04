package tn.esprit.ms5.mapper;

import org.springframework.stereotype.Component;

import tn.esprit.ms5.dto.activity.ActivityCounts;
import tn.esprit.ms5.dto.activity.ActivityCreateRequest;
import tn.esprit.ms5.dto.activity.ActivityResponse;
import tn.esprit.ms5.dto.activity.ActivityUpdateRequest;
import tn.esprit.ms5.entity.Activity;
import tn.esprit.ms5.entity.enums.UserRole;

/** Conversion manuelle Activity <-> DTO. Aucune regle metier ni horodatage ici (role du service). */
@Component
public class ActivityMapper {

    /** L'organisateur vient de l'utilisateur authentifie (fourni par le service), jamais de la requete. */
    public Activity toEntity(ActivityCreateRequest request, String organizerId, String organizerName,
                             UserRole organizerRole) {
        Activity activity = new Activity(organizerId, organizerName, organizerRole,
                request.title().trim(), request.category(), request.type(), request.visibility(),
                request.startDateTime(), request.endDateTime(), request.maxCapacity());
        activity.setDescription(trimToNull(request.description()));
        activity.setLocation(trimToNull(request.location()));
        activity.setCity(trimToNull(request.city()));
        return activity;
    }

    /** Met a jour uniquement les champs editables. Ne touche jamais organisateur, visibilite ni statut. */
    public void updateEntity(ActivityUpdateRequest request, Activity activity) {
        activity.setTitle(request.title().trim());
        activity.setDescription(trimToNull(request.description()));
        activity.setCategory(request.category());
        activity.setType(request.type());
        activity.setLocation(trimToNull(request.location()));
        activity.setCity(trimToNull(request.city()));
        activity.setStartDateTime(request.startDateTime());
        activity.setEndDateTime(request.endDateTime());
        activity.setMaxCapacity(request.maxCapacity());
    }

    /** Pour une activite qui vient d'etre creee : aucun compteur possible. */
    public ActivityResponse toResponse(Activity activity) {
        return toResponse(activity, ActivityCounts.ZERO);
    }

    public ActivityResponse toResponse(Activity activity, ActivityCounts counts) {
        return new ActivityResponse(
                activity.getId(),
                activity.getTitle(),
                activity.getDescription(),
                activity.getCategory(),
                activity.getType(),
                activity.getVisibility(),
                activity.getLocation(),
                activity.getCity(),
                activity.getStartDateTime(),
                activity.getEndDateTime(),
                activity.getMaxCapacity(),
                activity.getStatus(),
                activity.getOrganizerId(),
                activity.getOrganizerName(),
                activity.getOrganizerRole(),
                counts.acceptedParticipationCount(),
                counts.pendingRequestCount(),
                counts.reviewCount(),
                activity.getVersion(),
                activity.getCreatedAt(),
                activity.getUpdatedAt()
        );
    }
    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}