package fr.eb.tournament.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.diagnostics.FailureAnalysis;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdminPasswordTest {

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "court"})
    void withoutAUsablePasswordTheApiDoesNotStart(String password) {
        assertThatThrownBy(() -> SecurityConfig.requireUsablePassword(password))
                .isInstanceOf(AdminPasswordException.class)
                .hasMessageContaining("ADMIN_PASSWORD");
    }

    @Test
    void aPasswordLongerThanBcryptReadsIsRefusedInsteadOfBeingCut() {
        assertThatThrownBy(() -> SecurityConfig.requireUsablePassword("a".repeat(SecurityConfig.MAX_PASSWORD_BYTES + 1)))
                .isInstanceOf(AdminPasswordException.class);
        assertThatCode(() -> SecurityConfig.requireUsablePassword("a".repeat(SecurityConfig.MAX_PASSWORD_BYTES)))
                .doesNotThrowAnyException();
    }

    @Test
    void theStartupMessageSaysWhatToDo() {
        RuntimeException failure = new RuntimeException("bean", new AdminPasswordException("Aucun mot de passe"));

        FailureAnalysis analysis = new AdminPasswordFailureAnalyzer().analyze(failure);

        assertThat(analysis.getDescription()).isEqualTo("Aucun mot de passe");
        assertThat(analysis.getAction()).contains("START.bat", ".env.example", "ADMIN_PASSWORD");
    }
}
