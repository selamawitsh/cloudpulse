package com.cloudpulse;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.cloudpulse.common.ApiException;
import com.cloudpulse.monitor.UrlSafetyValidator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UrlSafetyValidatorTest {

    private final UrlSafetyValidator validator = new UrlSafetyValidator();

    @ParameterizedTest
    @ValueSource(strings = {"https://8.8.8.8/health", "http://8.8.4.4:8080/status"})
    void acceptsPublicAddresses(String url) {
        assertDoesNotThrow(() -> validator.validate(url));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://127.0.0.1", "http://localhost:8080", "http://10.0.0.5/health",
            "http://192.168.1.10", "http://172.16.0.1", "http://169.254.169.254/latest/meta-data",
            "http://[::1]/", "http://100.64.0.1", "http://0.0.0.0"})
    void rejectsInternalAddresses(String url) {
        assertThrows(ApiException.class, () -> validator.validate(url));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ftp://example.com", "not a url", "", "https://"})
    void rejectsInvalidUrls(String url) {
        assertThrows(ApiException.class, () -> validator.validate(url));
    }
}
