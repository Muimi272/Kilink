package club.muimi.kilink.util;

import club.muimi.kilink.config.LinkConfig;
import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RandomShortCodeUtilTest {

    @Test
    void generatedCodesUseConfiguredLengthAndCharacterPool() {
        LinkConfig config = new LinkConfig();
        config.setLength(24);
        config.setPool("abC19");
        RandomShortCodeUtil generator = new RandomShortCodeUtil(config);

        IntStream.range(0, 100).mapToObj(ignored -> generator.generate()).forEach(code -> {
            assertEquals(24, code.length());
            assertTrue(code.chars().allMatch(character -> config.getPool().indexOf(character) >= 0));
        });
    }

    @Test
    void singleCharacterPoolProducesDeterministicCode() {
        LinkConfig config = new LinkConfig();
        config.setLength(6);
        config.setPool("x");

        assertEquals("xxxxxx", new RandomShortCodeUtil(config).generate());
    }
}
