package fr.eb.tournament.mapper;

import fr.eb.tournament.dto.HistoryDTO;
import fr.eb.tournament.dto.PlayerDTO;
import fr.eb.tournament.dto.RankingDTO;
import fr.eb.tournament.dto.TeamDTO;
import fr.eb.tournament.entity.HistoryEntity;
import fr.eb.tournament.entity.PlayerEntity;
import fr.eb.tournament.entity.RankingEntity;
import fr.eb.tournament.entity.TeamEntity;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.assertj.core.api.Assertions.assertThat;

class MappersTest {

    private static final long ENTITY_ID = 42L;
    private static final int POINTS = 120;

    private final HistoryMapper historyMapper = Mappers.getMapper(HistoryMapper.class);
    private final PlayerMapper playerMapper = Mappers.getMapper(PlayerMapper.class);
    private final RankingMapper rankingMapper = Mappers.getMapper(RankingMapper.class);
    private final TeamMapper teamMapper = Mappers.getMapper(TeamMapper.class);

    @Test
    void historyMapper_mapsFullAndNullBranches() {
        assertThat(historyMapper.toDTO(null)).isNull();

        TeamEntity team = new TeamEntity();
        team.setId(ENTITY_ID);
        team.setName("RedTeam");

        PlayerEntity player = new PlayerEntity();
        player.setId(ENTITY_ID);
        player.setName("Mario");
        player.setFirstname("Bros");
        player.setPicture("mario.png");
        player.setCategory("Pro");
        player.setTeam(team);

        HistoryEntity entity = new HistoryEntity();
        entity.setId(ENTITY_ID);
        entity.setPoints(POINTS);
        entity.setVictory(true);
        entity.setPlayer(player);
        entity.setConsoleName("SNES");
        entity.setConsolePicture("snes.png");
        entity.setCupName("Mushroom");
        entity.setCupPicture("mushroom.png");

        HistoryDTO dto = historyMapper.toDTO(entity);
        assertThat(dto.getId()).isEqualTo((int) ENTITY_ID);
        assertThat(dto.getPlayer().getPlayerId()).isEqualTo(ENTITY_ID);
        assertThat(dto.getPlayer().getName()).isEqualTo("Mario Bros");
        assertThat(dto.getConsole().getName()).isEqualTo("SNES");
        assertThat(dto.getCups().getName()).isEqualTo("Mushroom");

        HistoryEntity bare = new HistoryEntity();
        bare.setId(1L);
        HistoryDTO bareDto = historyMapper.toDTO(bare);
        assertThat(bareDto.getPlayer()).isNull();
        assertThat(bareDto.getConsole()).isNull();
        assertThat(bareDto.getCups()).isNull();
    }

    @Test
    void playerMapper_mapsEntityAndDtoWithAndWithoutTeam() {
        assertThat(playerMapper.toDTO(null)).isNull();
        assertThat(playerMapper.toEntity(null)).isNull();

        TeamEntity team = new TeamEntity();
        team.setId(ENTITY_ID);
        team.setName("BlueShell");

        PlayerEntity entity = new PlayerEntity();
        entity.setId(ENTITY_ID);
        entity.setName("Luigi");
        entity.setFirstname("Bros");
        entity.setPseudo("Green");
        entity.setTeam(team);

        PlayerDTO dto = playerMapper.toDTO(entity);
        assertThat(dto.getTeamId()).isEqualTo(ENTITY_ID);
        assertThat(dto.getTeamName()).isEqualTo("BlueShell");

        entity.setTeam(null);
        PlayerDTO noTeamDto = playerMapper.toDTO(entity);
        assertThat(noTeamDto.getTeamId()).isNull();
        assertThat(noTeamDto.getTeamName()).isNull();

        PlayerEntity mappedBack = playerMapper.toEntity(dto);
        assertThat(mappedBack.getPseudo()).isEqualTo("Green");
        assertThat(mappedBack.getTeam()).isNull();
    }

    @Test
    void rankingMapper_mapsEntityAndNullPlayer() {
        assertThat(rankingMapper.toDTO(null)).isNull();

        PlayerEntity player = new PlayerEntity();
        player.setId(ENTITY_ID);
        player.setName("Peach");
        player.setFirstname("Toadstool");
        player.setPicture("peach.png");
        player.setCategory("Elite");

        RankingEntity entity = new RankingEntity();
        entity.setId(ENTITY_ID);
        entity.setPlayer(player);
        entity.setPoints(POINTS);

        RankingDTO dto = rankingMapper.toDTO(entity);
        assertThat(dto.getPlayerId()).isEqualTo(ENTITY_ID);
        assertThat(dto.getName()).isEqualTo("Peach Toadstool");
        assertThat(dto.getPicture()).isEqualTo("peach.png");

        RankingEntity noPlayer = new RankingEntity();
        noPlayer.setPoints(10);
        RankingDTO noPlayerDto = rankingMapper.toDTO(noPlayer);
        assertThat(noPlayerDto.getName()).isNull();
    }

    @Test
    void teamMapper_mapsEntityAndDto() {
        assertThat(teamMapper.toDTO(null)).isNull();
        assertThat(teamMapper.toEntity(null)).isNull();

        TeamEntity entity = new TeamEntity();
        entity.setId(ENTITY_ID);
        entity.setName("Équipe Éclair");
        entity.setLogo("eclair.png");

        TeamDTO dto = teamMapper.toDTO(entity);
        assertThat(dto.getNormalizedName()).isEqualTo("equipeeclair");
        assertThat(dto.getLogo()).isEqualTo("eclair.png");

        TeamEntity back = teamMapper.toEntity(dto);
        assertThat(back.getName()).isEqualTo("Équipe Éclair");
    }
}
