package fr.eb.tournament.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExclusionServiceTest {

    @Mock
    private ImageService imageService;

    private TestExclusionService service;

    @BeforeEach
    void setUp() {
        service = new TestExclusionService(imageService, List.of("mario.png", ""));
    }

    @Test
    void initialize_and_poolOperations_manageExclusions() {
        service.initialize();

        assertThat(service.getExcludePool()).containsExactly("mario.png");

        when(imageService.extractPicturesFromFolder(eq("images/test"), anyList()))
                .thenReturn(List.of("luigi.png"));
        assertThat(service.getAllItems()).containsExactly("luigi.png");

        List<String> afterRemove = service.removeItem("luigi.png");
        assertThat(afterRemove).containsExactly("mario.png", "luigi.png");

        service.removeItem(null);
        service.removeItem("");
        assertThat(service.getExcludePool()).containsExactly("mario.png", "luigi.png");

        service.introduceItem("mario.png");
        assertThat(service.getExcludePool()).containsExactly("luigi.png");

        service.refresh();
        assertThat(service.getExcludePool()).containsExactly("mario.png");
    }

    private static final class TestExclusionService extends ExclusionService<Object> {

        private final List<String> assigned;

        private TestExclusionService(ImageService imageService, List<String> assigned) {
            super(imageService, new Object());
            this.assigned = assigned;
        }

        @Override
        protected String getImageFolder() {
            return "images/test";
        }

        @Override
        protected String getDefaultExclusion() {
            return "unknown";
        }

        @Override
        protected List<String> fetchAssignedItemsFromDatabase() {
            return assigned;
        }
    }
}
