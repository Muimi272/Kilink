package club.muimi.kilink.controller;

import club.muimi.kilink.dto.*;
import club.muimi.kilink.service.LimiterService;
import club.muimi.kilink.service.LinkService;
import club.muimi.kilink.util.RequestUtil;
import club.muimi.kilink.util.ResponseUtil;
import club.muimi.kilink.util.UrlValidator;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

@RestController
public class LinkController {

    private final LimiterService limiterService;
    private final LinkService linkService;
    private final UrlValidator urlValidator;


    public LinkController(LimiterService limiterService, LinkService linkService, UrlValidator urlValidator) {
        this.limiterService = limiterService;
        this.linkService = linkService;
        this.urlValidator = urlValidator;
    }

    @PostMapping("/new")
    public ResponseEntity<Result<String>> createLink(HttpServletRequest request, @RequestBody SimpleRequest<CreateRequest> targetRequest) {
        if (targetRequest == null) {
            return ResponseUtil.badRequest(400, "Missing Request");
        }
        CreateRequest createRequest = targetRequest.getValue();
        if (createRequest == null) {
            return ResponseUtil.badRequest(400, "Missing Request");
        }
        String target = createRequest.getTarget();
        Integer expirationDays = createRequest.getExpirationDays();
        if (target == null || target.trim().isEmpty()) {
            return ResponseUtil.badRequest(400, "Invalid Request");
        }
        if (expirationDays == null || expirationDays < 0 || expirationDays > 365) {
            return ResponseUtil.badRequest(400, "Invalid Request");
        }
        target = target.trim();
        if (!urlValidator.isValid(target)) {
            return ResponseUtil.badRequest(400, "Invalid URL");
        }
        IpObject ipObject = limiterService.checkIpLimitRate(request);
        if (!ipObject.isSuccess()) {
            return ResponseUtil.badRequest(ipObject.getCode(), ipObject.getMessage());
        }
        String userAgent = RequestUtil.getUserAgent(request);
        return ResponseUtil.ok(linkService.createLink(target, ipObject.getIp(), userAgent, expirationDays));
    }

    @GetMapping("/{shortCode}")
    public ResponseEntity<Void> redirect(@PathVariable String shortCode, HttpServletRequest request) {
        String clientIp = RequestUtil.getClientIp(request);
        String userAgent = RequestUtil.getUserAgent(request);
        String target = linkService.getTarget(shortCode, clientIp, userAgent);
        if (target == null) {
            return ResponseEntity.notFound().build();
        }
        String finalUrl = appendQueryString(target, request);

        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(finalUrl))
                .header("Cache-Control", "no-cache, no-store, must-revalidate")
                .build();
    }

    private String appendQueryString(String longUrl, HttpServletRequest request) {
        String queryString = request.getQueryString();
        if (queryString == null || queryString.isEmpty()) {
            return longUrl;
        }
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(longUrl);
        UriComponents newParams = UriComponentsBuilder.fromUriString("?" + queryString).build();
        MultiValueMap<String, String> paramsMap = newParams.getQueryParams();
        paramsMap.forEach((key, values) -> {
            for (String value : values) {
                builder.queryParam(key, value);
            }
        });
        return builder.build().toUriString();
    }
}
