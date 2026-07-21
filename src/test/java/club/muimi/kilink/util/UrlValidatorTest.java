package club.muimi.kilink.util;

import club.muimi.kilink.config.LinkConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UrlValidatorTest {

    private UrlValidator validator;

    @BeforeEach
    void setUp() {
        LinkConfig config = new LinkConfig();
        config.setMaxUrlLength(200);
        validator = new UrlValidator(config);
    }

    @Test
    void acceptsPublicHttpAndHttpsUrls() {
        assertAll(
                () -> assertTrue(validator.isValid("https://example.com/path?query=value")),
                () -> assertTrue(validator.isValid("http://sub.example.com/resource")),
                () -> assertTrue(validator.isValid("  https://example.com/trimmed  "))
        );
    }

    @Test
    void rejectsMissingOrMalformedUrls() {
        assertAll(
                () -> assertFalse(validator.isValid(null)),
                () -> assertFalse(validator.isValid("")),
                () -> assertFalse(validator.isValid("https://")),
                () -> assertFalse(validator.isValid("ftp://example.com/file")),
                () -> assertFalse(validator.isValid("https://example.com/path with spaces"))
        );
    }

    @Test
    void rejectsLoopbackAndPrivateNetworkHosts() {
        assertAll(
                () -> assertFalse(validator.isValid("http://localhost:8080/path")),
                () -> assertFalse(validator.isValid("http://127.0.0.1/path")),
                () -> assertFalse(validator.isValid("http://10.1.2.3/path")),
                () -> assertFalse(validator.isValid("http://172.16.0.1/path")),
                () -> assertFalse(validator.isValid("http://172.31.255.255/path")),
                () -> assertFalse(validator.isValid("http://192.168.1.10/path")),
                () -> assertFalse(validator.isValid("http://0.0.0.0/path")),
                () -> assertFalse(validator.isValid("http://[::1]/path")),
                () -> assertTrue(validator.isValid("http://172.15.0.1/path")),
                () -> assertTrue(validator.isValid("http://172.32.0.1/path"))
        );
    }

    @Test
    void enforcesConfiguredMaximumAfterTrimming() {
        String belowLimit = "https://example.com/" + "a".repeat(179);
        String atLimit = "https://example.com/" + "a".repeat(180);

        assertAll(
                () -> assertTrue(validator.isValid(belowLimit)),
                () -> assertFalse(validator.isValid(atLimit)),
                () -> assertTrue(validator.isValid("  " + belowLimit + "  "))
        );
    }
}
