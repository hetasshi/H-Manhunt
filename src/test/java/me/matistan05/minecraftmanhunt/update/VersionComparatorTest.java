package me.matistan05.minecraftmanhunt.update;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VersionComparatorTest {
    @ParameterizedTest
    @CsvSource({
            "v2.3.5, 2.3.5, 0",
            "2.3, 2.3.0, 0",
            "2.10.0, 2.9.9, 1",
            "3.0.0, 2.3.5, 1",
            "3.0.0-beta, 3.0.0, -1",
            "3.0.0-beta, 3.0.0-alpha, 1",
            "3.0.0+build7, 3.0.0, 0"
    })
    void comparesVersions(String first, String second, int expected) {
        assertEquals(expected, Integer.signum(VersionComparator.INSTANCE.compare(first, second)));
        assertEquals(-expected, Integer.signum(VersionComparator.INSTANCE.compare(second, first)));
    }
}
