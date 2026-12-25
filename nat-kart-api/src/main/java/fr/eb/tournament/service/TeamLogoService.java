package fr.eb.tournament.service;

import fr.eb.tournament.repository.TeamRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Service responsible for managing the pool of available team logos.
 * Handles exclusion and inclusion of logos from the selection pool.
 */
@Service
@Slf4j
public class TeamLogoService extends ExclusionService<TeamRepository> {

    private final TeamRepository teamRepository;
    private final TournamentConfigService tournamentConfigService;

    public TeamLogoService(
            ImageService imageService,
            TeamRepository teamRepository,
            @org.springframework.context.annotation.Lazy TournamentConfigService tournamentConfigService) {
        super(imageService, teamRepository);
        this.teamRepository = teamRepository;
        this.tournamentConfigService = tournamentConfigService;
    }

    @jakarta.annotation.PostConstruct
    public void init() {
        this.initialize();
    }

    @Override
    protected String getImageFolder() {
        return "images/team";
    }

    @Override
    protected String getDefaultExclusion() {
        return null;
    }

    @Override
    protected List<String> fetchAssignedItemsFromDatabase() {
        fr.eb.tournament.dto.TournamentConfigDTO config = tournamentConfigService.getConfig();
        if (config != null && Boolean.TRUE.equals(config.getAllowTeamLogoReuse())) {
            log.debug("Team logo reuse is enabled - allowing all logos to be reused");
            return List.of();
        }
        log.debug("Team logo reuse is disabled - excluding assigned logos");
        return teamRepository.findAllAssignedLogos();
    }

    public List<String> getAllTeamLogos() {
        return getAllItems();
    }

    public List<String> getAvailableLogos() {
        return getAllItems();
    }

    public List<String> removeLogo(String logoName) {
        return removeItem(logoName);
    }

    public List<String> introduceLogo(String name) {
        return introduceItem(name);
    }

    public void refresh() {
        this.resetExcludeList();
        this.rebuildExcludedItemsFromDatabase();
    }

    @Override
    public List<String> removeItem(String itemName) {
        fr.eb.tournament.dto.TournamentConfigDTO config = tournamentConfigService.getConfig();
        if (config != null && Boolean.TRUE.equals(config.getAllowTeamLogoReuse())) {
            log.debug("Team logo reuse is enabled - not excluding: {}", itemName);
            return getExcludePool();
        }
        return super.removeItem(itemName);
    }

    @Override
    public List<String> introduceItem(String name) {
        fr.eb.tournament.dto.TournamentConfigDTO config = tournamentConfigService.getConfig();
        if (config != null && Boolean.TRUE.equals(config.getAllowTeamLogoReuse())) {
            log.debug("Team logo reuse is enabled - no need to re-introduce: {}", name);
            return excludedItems;
        }
        return super.introduceItem(name);
    }
}
