package fr.eb.tournament.service;

import fr.eb.tournament.dto.ConsoleDTO;
import fr.eb.tournament.dto.CupsDTO;
import fr.eb.tournament.dto.HistoryDTO;
import fr.eb.tournament.dto.RankingDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExcelServiceTest {

    @Mock
    private HistoryService historyService;
    @Mock
    private ImageService imageService;
    @Mock
    private RankingService rankingService;

    private ExcelService excelService;

    @BeforeEach
    void setUp() {
        excelService = new ExcelService(historyService, imageService, rankingService);
    }

    @Test
    void generateExcelForRanksWritesValidXlsxPayload() throws Exception {
        RankingDTO rank = new RankingDTO();
        rank.setRank(1);
        rank.setName("Mario");
        rank.setPoints(45);
        rank.setVictory(3);

        ConsoleDTO console = new ConsoleDTO();
        console.setName("SNES");
        CupsDTO cup = new CupsDTO();
        cup.setName("Mushroom");

        HistoryDTO history = new HistoryDTO();
        history.setPlayer(rank);
        history.setConsole(console);
        history.setCups(cup);
        history.setPoints(15);
        history.setVictory(true);

        when(rankingService.getAllRanks()).thenReturn(List.of(rank));
        when(historyService.getPlayerHistory()).thenReturn(List.of(history));

        MockHttpServletResponse response = new MockHttpServletResponse();
        excelService.generateExcelForRanks(response);

        assertTrue(response.getContentAsByteArray().length > 0);
        String disposition = response.getHeader("Content-Disposition");
        assertTrue(disposition != null && disposition.contains(".xlsx"));
    }
}
