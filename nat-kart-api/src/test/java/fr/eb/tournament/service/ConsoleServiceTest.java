package fr.eb.tournament.service;

import fr.eb.tournament.dto.ConsoleDTO;
import fr.eb.tournament.dto.CounterDTO;
import fr.eb.tournament.entity.ConsoleCounterEntity;
import fr.eb.tournament.repository.ConsoleCounterRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConsoleServiceTest {

    private static final int SNES_COUNT = 4;
    private static final int UPDATED_COUNT = 7;

    @Mock
    private ImageService imageService;
    @Mock
    private ConsoleCounterRepository consoleCounterRepository;

    private ConsoleService consoleService;

    @BeforeEach
    void setUp() {
        consoleService = new ConsoleService(imageService, consoleCounterRepository);
    }

    @Test
    void getAllConsole_assemblesConsolesCupsAndCounters() {
        ConsoleCounterEntity snesCounter = new ConsoleCounterEntity();
        snesCounter.setConsoleName("SNES");
        snesCounter.setSelectionCount(SNES_COUNT);

        when(imageService.extractPicturesFromFolder(eq("images/consoles"), anyList()))
                .thenReturn(List.of("/images/consoles/SNES.png"));
        when(imageService.formatPictureName("/images/consoles/SNES.png", "/images/consoles/"))
                .thenReturn("SNES");
        when(consoleCounterRepository.findAll()).thenReturn(List.of(snesCounter));
        when(imageService.extractPicturesFromFolder(eq("images/cups/SNES"), anyList()))
                .thenReturn(List.of("/images/cups/SNES/Mushroom.png"));
        when(imageService.formatPictureName("/images/cups/SNES/Mushroom.png", "/images/cups/SNES/"))
                .thenReturn("Mushroom");

        List<ConsoleDTO> consoles = consoleService.getAllConsole();

        assertThat(consoles).hasSize(1);
        ConsoleDTO console = consoles.get(0);
        assertThat(console.getName()).isEqualTo("SNES");
        assertThat(console.getCount()).isEqualTo(SNES_COUNT);
        assertThat(console.getCups()).hasSize(1);
        assertThat(console.getCups().get(0).getName()).isEqualTo("Mushroom");
    }

    @Test
    void getAllCounters_mapsEntitiesToDtos() {
        ConsoleCounterEntity entity = new ConsoleCounterEntity();
        entity.setConsoleName("Switch");
        entity.setSelectionCount(SNES_COUNT);
        when(consoleCounterRepository.findAll()).thenReturn(List.of(entity));

        List<CounterDTO> result = consoleService.getAllCounters();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Switch");
        assertThat(result.get(0).getCounter()).isEqualTo(SNES_COUNT);
    }

    @Test
    void setAllCounters_updatesCreatesAndDeletesOrphans() {
        ConsoleCounterEntity orphan = new ConsoleCounterEntity();
        orphan.setConsoleName("Wii");
        orphan.setSelectionCount(1);

        ConsoleCounterEntity existing = new ConsoleCounterEntity();
        existing.setConsoleName("SNES");
        existing.setSelectionCount(2);

        when(consoleCounterRepository.findAll()).thenReturn(List.of(orphan, existing));
        when(consoleCounterRepository.findByConsoleName("SNES")).thenReturn(Optional.of(existing));
        when(consoleCounterRepository.findByConsoleName("N64")).thenReturn(Optional.empty());

        consoleService.setAllCounters(List.of(
                new CounterDTO(UPDATED_COUNT, "SNES"),
                new CounterDTO(1, "N64")));

        verify(consoleCounterRepository).delete(orphan);
        verify(consoleCounterRepository, never()).delete(existing);
        assertThat(existing.getSelectionCount()).isEqualTo(UPDATED_COUNT);

        ArgumentCaptor<ConsoleCounterEntity> savedCaptor = ArgumentCaptor.forClass(ConsoleCounterEntity.class);
        verify(consoleCounterRepository, org.mockito.Mockito.times(2)).save(savedCaptor.capture());
        assertThat(savedCaptor.getAllValues())
                .extracting(ConsoleCounterEntity::getConsoleName)
                .containsExactlyInAnyOrder("SNES", "N64");
    }

    @Test
    void buildAllCountersByConsoles_onlyCreatesMissingCounters() {
        ConsoleCounterEntity existing = new ConsoleCounterEntity();
        existing.setConsoleName("SNES");
        existing.setSelectionCount(1);

        when(imageService.extractPicturesFromFolder(eq("images/consoles"), anyList()))
                .thenReturn(List.of("SNES.png", "N64.png"));
        when(imageService.formatPictureName("SNES.png", "/images/consoles/")).thenReturn("SNES");
        when(imageService.formatPictureName("N64.png", "/images/consoles/")).thenReturn("N64");
        when(imageService.extractPicturesFromFolder(eq("images/cups/SNES"), anyList())).thenReturn(List.of());
        when(imageService.extractPicturesFromFolder(eq("images/cups/N64"), anyList())).thenReturn(List.of());
        when(consoleCounterRepository.findAll()).thenReturn(List.of(existing));

        consoleService.init();

        ArgumentCaptor<ConsoleCounterEntity> captor = ArgumentCaptor.forClass(ConsoleCounterEntity.class);
        verify(consoleCounterRepository).save(captor.capture());
        assertThat(captor.getValue().getConsoleName()).isEqualTo("N64");
        assertThat(captor.getValue().getSelectionCount()).isZero();
    }
}
