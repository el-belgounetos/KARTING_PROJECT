package fr.eb.tournament.repository;

import fr.eb.tournament.entity.ProcessedRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the results already recorded.
 */
@Repository
public interface ProcessedRequestRepository extends JpaRepository<ProcessedRequestEntity, String> {
}
