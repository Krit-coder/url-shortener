package com.krit.urlshortener.service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShortCodeGeneratorTest {

    private final ShortCodeGenerator generator = new ShortCodeGenerator();

    @Test
    void sameIdAlwaysGivesSameCode() {
        assertThat(generator.generate(1)).isEqualTo("CjINSlt");
        assertThat(generator.generate(2)).isEqualTo("eDrBKGW");
    }

    @Test
    void codesAreUniqueAndSevenBase62Characters() {
        Set<String> codes = new HashSet<>();
        for (long id = 1; id <= 100_000; id++) {
            String code = generator.generate(id);
            assertThat(code.matches("[0-9a-zA-Z]{7}")).isTrue();
            assertThat(codes.add(code)).isTrue();
        }
    }

    @Test
    void rejectsIdsOutsideTheRange() {
        assertThatThrownBy(() -> generator.generate(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> generator.generate(ShortCodeGenerator.CAPACITY))
                .isInstanceOf(IllegalArgumentException.class);
    }
}