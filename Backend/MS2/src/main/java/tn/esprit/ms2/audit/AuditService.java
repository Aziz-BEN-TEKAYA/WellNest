package tn.esprit.ms2.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditEntryRepository repository;

    /**
     * REQUIRES_NEW : la trace est enregistree dans sa propre transaction,
     * elle est donc gardee meme si l'operation tracee echoue (rollback).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuditEntry entry) {
        repository.save(entry);
    }

    @Transactional(readOnly = true)
    public List<AuditEntry> latest(String resource, int limit) {
        PageRequest page = PageRequest.of(0, Math.max(1, Math.min(limit, 500)));
        return resource == null
                ? repository.findAllByOrderByOccurredAtDescIdDesc(page)
                : repository.findByResourceOrderByOccurredAtDescIdDesc(resource, page);
    }

    @Transactional(readOnly = true)
    public List<AuditEntryRepository.ResourceActivity> statistics() {
        return repository.countByResource();
    }
}
