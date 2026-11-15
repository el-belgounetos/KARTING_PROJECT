package fr.eb.tournament.support;

import fr.eb.tournament.dto.ConsoleDTO;
import fr.eb.tournament.dto.CupsDTO;
import fr.eb.tournament.dto.HistoryDTO;
import fr.eb.tournament.dto.PlayerDTO;
import fr.eb.tournament.dto.RankingDTO;
import fr.eb.tournament.dto.TeamDTO;
import fr.eb.tournament.dto.TournamentConfigDTO;
import fr.eb.tournament.entity.ConsoleCounterEntity;
import fr.eb.tournament.entity.HistoryEntity;
import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.entity.RankingEntity;
import fr.eb.tournament.entity.TeamEntity;

/**
 * Shared test data builders and constants to keep test suites DRY and free of magic numbers.
 */
public final class TestFixtures {

    public static final long DEFAULT_ID = 1L;
    public static final long SECONDARY_ID = 5L;
    public static final long MISSING_ID = 99L;
    public static final int DEFAULT_AGE = 25;
    public static final int DEFAULT_POINTS = 15;
    public static final int HIGH_POINTS = 120;
    public static final int DEFAULT_COUNT = 4;

    private TestFixtures() {
    }

    public static TeamEntity teamEntity(long id, String name, String logo) {
        TeamEntity team = new TeamEntity();
        team.setId(id);
        team.setName(name);
        team.setLogo(logo);
        return team;
    }

    public static TeamDTO teamDto(Long id, String name, String logo) {
        TeamDTO dto = new TeamDTO();
        dto.setId(id);
        dto.setName(name);
        dto.setLogo(logo);
        return dto;
    }

    public static PlayerEntity playerEntity(long id, String pseudo, String picture, TeamEntity team) {
        PlayerEntity player = new PlayerEntity();
        player.setId(id);
        player.setName("Mario");
        player.setFirstname("Bros");
        player.setPseudo(pseudo);
        player.setPicture(picture);
        player.setCategory("Pro");
        player.setTeam(team);
        return player;
    }

    public static PlayerDTO playerDto(Long id, String pseudo, String picture, Long teamId) {
        PlayerDTO dto = new PlayerDTO();
        dto.setId(id);
        dto.setName("Mario");
        dto.setFirstname("Bros");
        dto.setPseudo(pseudo);
        dto.setAge(DEFAULT_AGE);
        dto.setEmail("mario@kart.test");
        dto.setCategory("Pro");
        dto.setPicture(picture);
        dto.setTeamId(teamId);
        return dto;
    }

    public static HistoryEntity historyEntity(long id, PlayerEntity player, int points, boolean victory) {
        HistoryEntity entity = new HistoryEntity();
        entity.setId(id);
        entity.setPlayer(player);
        entity.setPoints(points);
        entity.setVictory(victory);
        entity.setConsoleName("SNES");
        entity.setConsolePicture("snes.png");
        entity.setCupName("Mushroom");
        entity.setCupPicture("mushroom.png");
        return entity;
    }

    public static HistoryDTO historyDto(long playerId, String playerName, int points, boolean victory) {
        HistoryDTO dto = new HistoryDTO();
        RankingDTO playerDto = new RankingDTO();
        playerDto.setPlayerId(playerId);
        playerDto.setName(playerName);
        dto.setPlayer(playerDto);
        dto.setPoints(points);
        dto.setVictory(victory);

        ConsoleDTO consoleDto = new ConsoleDTO();
        consoleDto.setName("SNES");
        consoleDto.setPicture("snes.png");
        dto.setConsole(consoleDto);

        CupsDTO cupsDto = new CupsDTO();
        cupsDto.setName("Mushroom");
        cupsDto.setPicture("mushroom.png");
        dto.setCups(cupsDto);
        return dto;
    }

    public static RankingEntity rankingEntity(long id, PlayerEntity player, int points) {
        RankingEntity entity = new RankingEntity();
        entity.setId(id);
        entity.setPlayer(player);
        entity.setPoints(points);
        return entity;
    }

    public static TournamentConfigDTO configDto(boolean allowPlayerReuse, boolean allowTeamLogoReuse) {
        return new TournamentConfigDTO(DEFAULT_ID, allowPlayerReuse, allowTeamLogoReuse);
    }

    public static ConsoleCounterEntity consoleCounter(String name, int count) {
        ConsoleCounterEntity entity = new ConsoleCounterEntity();
        entity.setConsoleName(name);
        entity.setSelectionCount(count);
        return entity;
    }
}
