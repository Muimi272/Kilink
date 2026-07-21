package club.muimi.kilink.util;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RequestUtilTest {

    @Test
    void usesFirstForwardedAddressAndTrimsIt() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("x-forwarded-for")).thenReturn("203.0.113.10, 10.0.0.2");

        assertEquals("203.0.113.10", RequestUtil.getClientIp(request));
    }

    @Test
    void fallsBackThroughProxyHeaders() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("x-forwarded-for")).thenReturn("unknown");
        when(request.getHeader("Proxy-Client-IP")).thenReturn("");
        when(request.getHeader("WL-Proxy-Client-IP")).thenReturn("198.51.100.8");

        assertEquals("198.51.100.8", RequestUtil.getClientIp(request));
    }

    @Test
    void fallsBackToRemoteAddressAndReadsUserAgent() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("192.0.2.4");
        when(request.getHeader("user-agent")).thenReturn("Kilink-Test/1.0");

        assertEquals("192.0.2.4", RequestUtil.getClientIp(request));
        assertEquals("Kilink-Test/1.0", RequestUtil.getUserAgent(request));
    }
}
