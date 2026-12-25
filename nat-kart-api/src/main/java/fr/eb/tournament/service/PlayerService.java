package fr.eb.tournament.service;

import fr.eb.tournament.dto.PlayerDTO;
import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.repository.PlayerRepository;
import fr.eb.tournament.exception.ConflictException;
import fr.eb.tournament.exception.ResourceNotFoundException;
import fr.eb.tournament.mapper.PlayerMapper;

import org.springframework.lang.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Service responsible for player management (CRUD operations).
 * Coordinates with CharacterService for avatar pool and RankingService for
 * ranking entries.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlayerService {

    public static final int MAX_PSEUDO_GENERATION_ATTEMPTS = 100;
    public static final int MIN_PLAYER_AGE = 18;
    public static final int MAX_PLAYER_AGE = 65;

    private final CharacterService characterService;
    private final RankingService rankingService;
    private final HistoryService historyService;
    private final PlayerRepository playerRepository;
    private final PlayerMapper playerMapper;
    private final TournamentConfigService tournamentConfigService;
    @org.springframework.beans.factory.annotation.Autowired
    private fr.eb.tournament.repository.TeamRepository teamRepository;

    /**
     * Converts PlayerDTO to PlayerEntity using PlayerMapper.
     * Team relationship is set separately as mapper ignores it.
     */
    private PlayerEntity toEntity(PlayerDTO dto) {
        PlayerEntity entity = playerMapper.toEntity(dto);
        // Set team relationship (mapper ignores this field)
        if (dto.getTeamId() != null) {
            entity.setTeam(teamRepository.findById(dto.getTeamId()).orElse(null));
        }
        return entity;
    }

    /**
     * Gets all players.
     *
     * @return List of all player DTOs
     */
    public List<PlayerDTO> getAllPlayers() {
        return playerRepository.findAll().stream()
                .map(playerMapper::toDTO)
                .toList();
    }

    /**
     * Creates a new player and corresponding ranking entry.
     *
     * @param player The player DTO to create
     */
    @SuppressWarnings("null")
    @Transactional
    public void createPlayer(@NonNull PlayerDTO player) {
        requireFreePseudo(player.getPseudo());

        // Save to database (ID is auto-generated)
        PlayerEntity entity = toEntity(player);
        entity.setId(null); // Ensure ID is null for new entity
        PlayerEntity saved = playerRepository.save(entity);
        player.setId(saved.getId()); // Update DTO with generated ID

        // Remove picture from pool if selected (only if reuse is not allowed)
        if (player.getPicture() != null && !player.getPicture().isEmpty()) {
            fr.eb.tournament.dto.TournamentConfigDTO config = tournamentConfigService.getConfig();
            if (config == null || !Boolean.TRUE.equals(config.getAllowPlayerImageReuse())) {
                this.characterService.removeCaracter(player.getPicture().replace(".png", ""));
            }
        }

        // Create ranking entry - player data will be accessed via JPA relationship
        rankingService.createRankingEntry(saved.getId());
    }

    private void requireFreePseudo(String pseudo) {
        if (playerRepository.existsByPseudoIgnoreCase(pseudo)) {
            throw new ConflictException("Le pseudo « " + pseudo + " » est déjà pris. Rien n'a été enregistré.");
        }
    }

    /**
     * Updates an existing player.
     * Player changes are automatically reflected in rankings via JPA relationship.
     *
     * @param playerDTO The player DTO with updated information
     */
    public void updatePlayer(@NonNull PlayerDTO playerDTO) {
        log.debug("updatePlayer called for ID: {}, Category: {}", playerDTO.getId(), playerDTO.getCategory());

        if (playerDTO.getId() == null) {
            throw new IllegalArgumentException("Joueur à modifier non précisé : son identifiant est absent.");
        }

        @SuppressWarnings("null")
        Optional<PlayerEntity> optionalPlayer = this.playerRepository.findById(playerDTO.getId());
        if (optionalPlayer.isPresent()) {
            PlayerEntity player = optionalPlayer.get();
            log.debug("Found player to update: {}", player.getName());

            if (!playerDTO.getPseudo().equalsIgnoreCase(player.getPseudo())) {
                requireFreePseudo(playerDTO.getPseudo());
            }

            // Handle picture change
            String oldPicture = player.getPicture();
            String newPicture = playerDTO.getPicture();

            fr.eb.tournament.dto.TournamentConfigDTO config = tournamentConfigService.getConfig();
            boolean allowReuse = config != null && Boolean.TRUE.equals(config.getAllowPlayerImageReuse());

            if (oldPicture != null && !oldPicture.equals(newPicture)) {
                // Release old picture back to pool (only if reuse is not allowed)
                if (!allowReuse) {
                    log.debug("Releasing old picture: {}", oldPicture);
                    this.characterService.introduceCaracter(oldPicture.replace(".png", ""));
                }
            }

            if (newPicture != null && !newPicture.isEmpty() && !newPicture.equals(oldPicture)) {
                // Reserve new picture (only if reuse is not allowed)
                if (!allowReuse) {
                    log.debug("Reserving new picture: {}", newPicture);
                    this.characterService.removeCaracter(newPicture.replace(".png", ""));
                }
            }

            // Update player fields
            player.setName(playerDTO.getName());
            player.setFirstname(playerDTO.getFirstname());
            player.setPseudo(playerDTO.getPseudo());
            player.setAge(playerDTO.getAge());
            player.setEmail(playerDTO.getEmail());
            player.setCategory(playerDTO.getCategory());
            player.setPicture(newPicture);

            if (playerDTO.getTeamId() != null) {
                player.setTeam(teamRepository.findById(playerDTO.getTeamId()).orElse(null));
            } else {
                player.setTeam(null);
            }

            // Save updated entity to database
            playerRepository.save(player);

            // No need to manually sync to ranking - JPA relationship handles it
            // automatically
            log.debug("Player updated - changes automatically reflected in ranking via JPA");
        } else {
            throw new ResourceNotFoundException("Joueur introuvable (identifiant " + playerDTO.getId()
                    + "). Rien n'a été modifié.");
        }
        log.debug("updatePlayer completed");
    }

    /**
     * Deletes a player and removes from rankings.
     *
     * @param pseudo The player's pseudo to delete
     */
    public void deletePlayer(String pseudo) {
        // Find player to get picture
        Optional<PlayerEntity> playerOpt = playerRepository.findByPseudo(pseudo);

        if (playerOpt.isPresent()) {
            PlayerEntity player = playerOpt.get();

            // Delete ranking first to avoid foreign key constraint violation
            // We do this before deleting the player because RankingEntity has a foreign key
            // to PlayerEntity
            try {
                this.rankingService.deleteRankingEntry(pseudo);
            } catch (Exception e) {
                log.warn("Could not delete ranking for player {}: {}", pseudo, e.getMessage());
            }

            // Re-introduce picture to pool if it exists (only if reuse is not allowed)
            if (player.getPicture() != null && !player.getPicture().isEmpty()) {
                fr.eb.tournament.dto.TournamentConfigDTO config = tournamentConfigService.getConfig();
                if (config == null || !Boolean.TRUE.equals(config.getAllowPlayerImageReuse())) {
                    this.characterService.introduceCaracter(player.getPicture().replace(".png", ""));
                }
            }
            // Delete history first to avoid foreign key constraint violation
            this.historyService.deleteHistoryByPlayer(player);

            // Delete from database
            playerRepository.delete(player);
        } else {
            // If player not found, try to delete ranking anyway (cleanup)
            try {
                this.rankingService.deleteRankingEntry(pseudo);
            } catch (Exception e) {
                log.debug("No ranking entry found to delete for pseudo '{}': {}", pseudo, e.getMessage());
            }
        }
    }

    /**
     * Deletes all players and clears rankings.
     */
    @Transactional
    public void deleteAllPlayers() {
        // IMPORTANT: Delete rankings and history FIRST to avoid foreign key constraint
        // violation
        this.rankingService.clearRanking();
        this.historyService.deleteAllHistory();
        playerRepository.deleteAll();
        this.characterService.resetExcludeList();
    }

    /**
     * Generates test players with optional avatar assignment.
     *
     * @param count       Number of players to generate
     * @param assignImage Whether to assign avatars automatically
     */
    public void generatePlayers(int count, boolean assignImage) {
        net.datafaker.Faker faker = new net.datafaker.Faker(java.util.Locale.FRENCH);

        for (int i = 0; i < count; i++) {
            PlayerDTO player = new PlayerDTO();

            // Generate realistic names
            String firstName = faker.name().firstName();
            String lastName = faker.name().lastName();
            String pseudo = faker.funnyName().name();

            // Ensure unique pseudo
            int attempt = 0;
            while (playerRepository.existsByPseudoIgnoreCase(pseudo) && attempt < MAX_PSEUDO_GENERATION_ATTEMPTS) {
                pseudo = faker.funnyName().name() + attempt;
                attempt++;
            }

            player.setName(lastName);
            player.setFirstname(firstName);
            player.setAge(faker.number().numberBetween(MIN_PLAYER_AGE, MAX_PLAYER_AGE));
            player.setEmail(firstName.toLowerCase() + "." + lastName.toLowerCase() + "@test.com");
            player.setPseudo(pseudo);
            player.setCategory("");

            if (assignImage) {
                List<String> available = this.characterService.getAllCaracters();
                if (!available.isEmpty()) {
                    player.setPicture(available.get(0));
                }
            }

            this.createPlayer(player);
        }
    }

    /**
     * Removes a specific picture from all players who are using it.
     * Used when an avatar is excluded from the champion wheel.
     *
     * @param picture The picture filename to remove (with or without .png)
     */
    @Transactional
    public void removePictureFromPlayers(String picture) {
        String pictureWithPng = picture.endsWith(".png") ? picture : picture + ".png";
        String pictureWithoutPng = picture.replace(".png", "");

        log.debug("Removing picture {} from all players (Optimized)", picture);
        playerRepository.removePictureFromAll(pictureWithoutPng, pictureWithPng);
    }

    /**
     * Get player statistics.
     * 
     * @return PlayerStatsDTO
     */
    public fr.eb.tournament.dto.PlayerStatsDTO getPlayerStats() {
        long total = playerRepository.count();
        long withAvatar = playerRepository.countByPictureIsNotNullAndPictureNot("");
        return new fr.eb.tournament.dto.PlayerStatsDTO(total, withAvatar, total - withAvatar);
    }
}
