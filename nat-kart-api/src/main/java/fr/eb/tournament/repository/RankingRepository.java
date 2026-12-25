package fr.eb.tournament.repository;

import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.entity.RankingEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for Ranking entities.
 */
@Repository
public interface RankingRepository extends JpaRepository<RankingEntity, Long> {

    /**
     * Find ranking by player.
     * 
     * @param player The player entity
     * @return Optional containing the ranking if found
     */
    Optional<RankingEntity> findByPlayer(PlayerEntity player);

    /**
     * Find all rankings ordered by points descending.
     * 
     * @return List of rankings sorted by points (highest first)
     */
    List<RankingEntity> findAllByOrderByPointsDesc();

    /**
     * Read all rankings and lock them until the end of the transaction, always in the same order
     * so that two transactions never wait for each other.
     *
     * @return List of locked rankings
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RankingEntity r ORDER BY r.id")
    List<RankingEntity> findAllForUpdate();
}
