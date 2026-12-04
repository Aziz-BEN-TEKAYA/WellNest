package tn.esprit.ms5.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.esprit.ms5.entity.SharingPermission;
import tn.esprit.ms5.entity.enums.DataCategory;

public interface SharingPermissionRepository extends JpaRepository<SharingPermission, Long> {

    List<SharingPermission> findByContactId(Long contactId);

    Optional<SharingPermission> findByContactIdAndCategory(Long contactId, DataCategory category);

    /** Permissions actuellement accordees (utile pour la revocation en cascade a la desactivation). */
    List<SharingPermission> findByContactIdAndGrantedTrue(Long contactId);
}
