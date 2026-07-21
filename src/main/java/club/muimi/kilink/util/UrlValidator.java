package club.muimi.kilink.util;

import club.muimi.kilink.config.LinkConfig;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;

@Component
public class UrlValidator {

    private final LinkConfig linkConfig;

    public UrlValidator(LinkConfig linkConfig) {
        this.linkConfig = linkConfig;
    }

    public boolean isValid(String longUrl) {
        if (longUrl == null) return false;
        String trimmed = longUrl.trim();
        if (trimmed.length() >= linkConfig.getMaxUrlLength() || trimmed.length() < 10) return false;

        String lower = trimmed.toLowerCase();
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return false;
        }

        try {
            URI uri = new URI(trimmed);
            if (uri.getHost() == null) {
                return false;
            }
            String host = uri.getHost().toLowerCase();
            if (host.startsWith("localhost") || host.startsWith("127.")) {
                return false;
            }

            if (host.startsWith("10.") ||
                    host.startsWith("192.168.") ||
                    host.equals("0.0.0.0")) {
                return false;
            }

            if (host.startsWith("172.")) {
                String[] parts = host.split("\\.");
                if (parts.length >= 2) {
                    try {
                        int second = Integer.parseInt(parts[1]);
                        if (second >= 16 && second <= 31) return false;
                    } catch (NumberFormatException ignored) {
                    }
                }
            }

            if (host.equals("::1") || host.equals("[::1]") ||
                    host.equals("0:0:0:0:0:0:0:1") || host.equals("[0:0:0:0:0:0:0:1]")) {
                return false;
            }
        } catch (URISyntaxException e) {
            return false;
        }

        return true;
    }
}
