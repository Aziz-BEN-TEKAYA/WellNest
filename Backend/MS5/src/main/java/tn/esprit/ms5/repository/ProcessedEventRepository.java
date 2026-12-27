package tn.esprit.ms5.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.esprit.ms5.entity.ProcessedEvent;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {
}
