package tn.esprit.ms5.mapper;

import org.springframework.stereotype.Component;

import tn.esprit.ms5.dto.permission.SharingPermissionRequest;
import tn.esprit.ms5.dto.permission.SharingPermissionResponse;
import tn.esprit.ms5.entity.SharingPermission;

/** Conversion manuelle pour les permissions. Les dates et l'historique restent geres par le service. */
@Component
public class SharingPermissionMapper {

    /** Applique uniquement l'etat demande ; le service doit gerer dates, consentement et transaction. */
    public void applyRequest(SharingPermissionRequest request, SharingPermission permission) {
        permission.setGranted(request.granted());
    }

    public SharingPermissionResponse toResponse(SharingPermission permission) {
        return new SharingPermissionResponse(
                permission.getId(),
                permission.getContact().getId(),
                permission.getCategory(),
                permission.isGranted(),
                permission.getGrantedAt(),
                permission.getRevokedAt(),
                permission.getUpdatedAt()
        );
    }
}
