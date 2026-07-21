package club.muimi.kilink.controller;

import club.muimi.kilink.dto.CreateRequest;
import club.muimi.kilink.dto.IpObject;
import club.muimi.kilink.dto.Result;
import club.muimi.kilink.dto.SimpleRequest;
import club.muimi.kilink.service.LimiterService;
import club.muimi.kilink.service.LinkService;
import club.muimi.kilink.util.UrlValidator;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LinkControllerTest {

    private LimiterService limiterService;
    private LinkService linkService;
    private UrlValidator urlValidator;
    private LinkController controller;

    @BeforeEach
    void setUp() {
        limiterService = mock(LimiterService.class);
        linkService = mock(LinkService.class);
        urlValidator = mock(UrlValidator.class);
        controller = new LinkController(limiterService, linkService, urlValidator);
    }

    @Test
    void rejectsMissingRequestBody() {
        HttpServletRequest servletRequest = mock(HttpServletRequest.class);

        ResponseEntity<Result<String>> response = controller.createLink(servletRequest, null);

        assertError(response, 400, "Missing Request");
        verifyNoInteractions(limiterService, linkService, urlValidator);
    }

    @Test
    void rejectsMissingWrappedRequest() {
        HttpServletRequest servletRequest = mock(HttpServletRequest.class);

        ResponseEntity<Result<String>> response = controller.createLink(
                servletRequest, new SimpleRequest<>(null));

        assertError(response, 400, "Missing Request");
        verifyNoInteractions(limiterService, linkService, urlValidator);
    }

    @Test
    void rejectsInvalidTargetAndExpirationBeforeRateLimitCheck() {
        HttpServletRequest servletRequest = mock(HttpServletRequest.class);

        ResponseEntity<Result<String>> missingTarget = controller.createLink(
                servletRequest, new SimpleRequest<>(new CreateRequest("  ", 1)));
        ResponseEntity<Result<String>> negativeExpiration = controller.createLink(
                servletRequest, new SimpleRequest<>(new CreateRequest("https://example.com", -1)));
        ResponseEntity<Result<String>> excessiveExpiration = controller.createLink(
                servletRequest, new SimpleRequest<>(new CreateRequest("https://example.com", 366)));

        assertAll(
                () -> assertEquals(400, missingTarget.getStatusCode().value()),
                () -> assertEquals("Invalid Request", missingTarget.getBody().getMessage()),
                () -> assertEquals(400, negativeExpiration.getStatusCode().value()),
                () -> assertEquals("Invalid Request", negativeExpiration.getBody().getMessage()),
                () -> assertEquals(400, excessiveExpiration.getStatusCode().value()),
                () -> assertEquals("Invalid Request", excessiveExpiration.getBody().getMessage())
        );
        verifyNoInteractions(limiterService, linkService, urlValidator);
    }

    @Test
    void rejectsUrlThatFailsValidation() {
        HttpServletRequest servletRequest = mock(HttpServletRequest.class);
        when(urlValidator.isValid("http://127.0.0.1/private")).thenReturn(false);

        ResponseEntity<Result<String>> response = controller.createLink(
                servletRequest,
                new SimpleRequest<>(new CreateRequest("  http://127.0.0.1/private  ", 1)));

        assertError(response, 400, "Invalid URL");
        verify(urlValidator).isValid("http://127.0.0.1/private");
        verifyNoInteractions(limiterService, linkService);
    }

    @Test
    void returnsLimiterFailureWithoutCreatingLink() {
        HttpServletRequest servletRequest = mock(HttpServletRequest.class);
        String target = "https://example.com/page";
        when(urlValidator.isValid(target)).thenReturn(true);
        when(limiterService.checkIpLimitRate(servletRequest)).thenReturn(IpObject.builder()
                .ip("203.0.113.30")
                .success(false)
                .code(429)
                .message("Rate limit exceeded")
                .build());

        ResponseEntity<Result<String>> response = controller.createLink(
                servletRequest, new SimpleRequest<>(new CreateRequest(target, 1)));

        assertError(response, 429, "Rate limit exceeded");
        verify(linkService, never()).createLink(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void createsLinkWithTrimmedTargetAndRequestMetadata() {
        HttpServletRequest servletRequest = mock(HttpServletRequest.class);
        when(servletRequest.getHeader("user-agent")).thenReturn("Test Browser");
        String target = "https://example.com/page";
        when(urlValidator.isValid(target)).thenReturn(true);
        when(limiterService.checkIpLimitRate(servletRequest)).thenReturn(IpObject.builder()
                .ip("203.0.113.31")
                .success(true)
                .code(200)
                .build());
        when(linkService.createLink(target, "203.0.113.31", "Test Browser", 14))
                .thenReturn("new123");

        ResponseEntity<Result<String>> response = controller.createLink(
                servletRequest,
                new SimpleRequest<>(new CreateRequest("  https://example.com/page  ", 14)));

        assertAll(
                () -> assertEquals(HttpStatus.OK, response.getStatusCode()),
                () -> assertNotNull(response.getBody()),
                () -> assertEquals("success", response.getBody().getMessage()),
                () -> assertEquals("new123", response.getBody().getData())
        );
        verify(linkService).createLink(target, "203.0.113.31", "Test Browser", 14);
    }

    @Test
    void returnsNotFoundWhenShortCodeIsUnknown() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("203.0.113.32");
        when(request.getHeader("user-agent")).thenReturn("Test Browser");
        when(linkService.getTarget("missing", "203.0.113.32", "Test Browser")).thenReturn(null);

        ResponseEntity<Void> response = controller.redirect("missing", request);

        assertAll(
                () -> assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode()),
                () -> assertNull(response.getBody()),
                () -> assertNull(response.getHeaders().getLocation())
        );
    }

    @Test
    void redirectsAndAppendsIncomingQueryParameters() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("203.0.113.33");
        when(request.getHeader("user-agent")).thenReturn("Test Browser");
        when(request.getQueryString()).thenReturn("campaign=summer&tag=one&tag=two");
        when(linkService.getTarget("go123", "203.0.113.33", "Test Browser"))
                .thenReturn("https://example.com/path?existing=1");

        ResponseEntity<Void> response = controller.redirect("go123", request);

        assertAll(
                () -> assertEquals(HttpStatus.FOUND, response.getStatusCode()),
                () -> assertEquals(
                        "https://example.com/path?existing=1&campaign=summer&tag=one&tag=two",
                        response.getHeaders().getLocation().toString()),
                () -> assertEquals(
                        "no-cache, no-store, must-revalidate",
                        response.getHeaders().getFirst("Cache-Control"))
        );
    }

    private void assertError(ResponseEntity<Result<String>> response, int status, String message) {
        assertAll(
                () -> assertEquals(status, response.getStatusCode().value()),
                () -> assertNotNull(response.getBody()),
                () -> assertEquals(message, response.getBody().getMessage()),
                () -> assertNull(response.getBody().getData())
        );
    }
}
