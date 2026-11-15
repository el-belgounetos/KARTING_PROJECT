package fr.eb.tournament.util;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TextNormalizationUtilTest {

    @Test
    void constructor_throwsUnsupportedOperationException() throws NoSuchMethodException {
        Constructor<TextNormalizationUtil> constructor = TextNormalizationUtil.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        assertThatThrownBy(constructor::newInstance)
                .isInstanceOf(InvocationTargetException.class)
                .hasCauseInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void normalize_handlesNullAndAccentsAndWhitespace() {
        assertThat(TextNormalizationUtil.normalize(null)).isNull();
        assertThat(TextNormalizationUtil.normalize("  Équipe   N°1  ")).isEqualTo("equipen°1");
        assertThat(TextNormalizationUtil.normalize("Café Crème")).isEqualTo("cafecreme");
    }

    @Test
    void normalizeForSearch_handlesNullAndCollapsesSpaces() {
        assertThat(TextNormalizationUtil.normalizeForSearch(null)).isNull();
        assertThat(TextNormalizationUtil.normalizeForSearch("  Équipe   N°1  ")).isEqualTo("equipe n°1");
    }

    @Test
    void removeAccents_handlesNullAndPreservesCaseAndSpaces() {
        assertThat(TextNormalizationUtil.removeAccents(null)).isNull();
        assertThat(TextNormalizationUtil.removeAccents("Café Éclair")).isEqualTo("Cafe Eclair");
    }

    @Test
    void slugify_handlesNullAndSpecialCharacters() {
        assertThat(TextNormalizationUtil.slugify(null)).isNull();
        assertThat(TextNormalizationUtil.slugify("Équipe N°1!")).isEqualTo("equipe-n-1");
        assertThat(TextNormalizationUtil.slugify("  ---Hello World--- ")).isEqualTo("hello-world");
    }

    @Test
    void removeWhitespace_handlesNullAndRemovesAllSpaces() {
        assertThat(TextNormalizationUtil.removeWhitespace(null)).isNull();
        assertThat(TextNormalizationUtil.removeWhitespace(" Hello \t World \n")).isEqualTo("HelloWorld");
    }

    @Test
    void normalizeWhitespace_handlesNullAndTrimsAndCollapses() {
        assertThat(TextNormalizationUtil.normalizeWhitespace(null)).isNull();
        assertThat(TextNormalizationUtil.normalizeWhitespace("  Hello   \t  World  ")).isEqualTo("Hello World");
    }
}
