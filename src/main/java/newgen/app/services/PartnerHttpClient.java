package newgen.app.services;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import newgen.app.entities.IntegrationConnectionAuthType;
import newgen.app.entities.IntegrationConnectionEntity;
import newgen.app.exceptions.BadRequestException;
import newgen.app.exceptions.ExternalServiceException;
import newgen.app.exceptions.ServiceUnavailableException;
import newgen.app.utils.RestClientUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
public class PartnerHttpClient {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final RestClientUtils restClientUtils;

    @SuppressWarnings("unchecked")
    public Map<String, Object> callJson(
            IntegrationConnectionEntity connection,
            Map<String, Object> requestBody
    ) {
        String url = buildUrl(connection);
        HttpMethod method = resolveHttpMethod(connection.getHttpMethod());
        HttpHeaders headers = buildHeaders(connection);
        ResponseEntity<Map> response = restClientUtils.exchange(url, method, requestBody, headers, Map.class);
        return response.getBody() == null ? Map.of() : (Map<String, Object>) response.getBody();
    }

    public Map<String, Object> parseAuthConfig(IntegrationConnectionEntity connection) {
        return parseJsonObject(connection.getAuthConfigJson());
    }

    public Map<String, Object> parseExtraHeaders(IntegrationConnectionEntity connection) {
        return parseJsonObject(connection.getHeadersJson());
    }

    private HttpHeaders buildHeaders(IntegrationConnectionEntity connection) {
        HttpHeaders headers = new HttpHeaders();
        Map<String, Object> authConfig = parseAuthConfig(connection);

        IntegrationConnectionAuthType authType = connection.getAuthType() == null
                ? IntegrationConnectionAuthType.NONE
                : connection.getAuthType();

        switch (authType) {
            case NONE -> {
                // no-op
            }
            case API_KEY -> {
                String headerName = asText(authConfig.getOrDefault("header", "X-Authorization"));
                String prefix = asText(authConfig.getOrDefault("prefix", ""));
                String value = asText(authConfig.get("value"));
                if (!StringUtils.hasText(value)) {
                    throw new ServiceUnavailableException("PARTNER_CONFIG_MISSING");
                }
                headers.set(headerName, prefix + value);
            }
            case BEARER -> {
                String token = asText(authConfig.get("token"));
                if (!StringUtils.hasText(token)) {
                    throw new ServiceUnavailableException("PARTNER_CONFIG_MISSING");
                }
                headers.setBearerAuth(token);
            }
            case BASIC -> {
                String username = asText(authConfig.get("username"));
                String password = asText(authConfig.get("password"));
                if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
                    throw new ServiceUnavailableException("PARTNER_CONFIG_MISSING");
                }
                String encoded = Base64.getEncoder()
                        .encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
                headers.set(HttpHeaders.AUTHORIZATION, "Basic " + encoded);
            }
            case HEADER -> {
                String headerName = asText(authConfig.get("header"));
                String value = asText(authConfig.get("value"));
                if (!StringUtils.hasText(headerName) || !StringUtils.hasText(value)) {
                    throw new ServiceUnavailableException("PARTNER_CONFIG_MISSING");
                }
                headers.set(headerName, value);
            }
            default -> throw new BadRequestException("Unsupported auth type: " + authType);
        }

        Map<String, Object> extraHeaders = parseExtraHeaders(connection);
        for (Map.Entry<String, Object> entry : extraHeaders.entrySet()) {
            if (StringUtils.hasText(entry.getKey()) && entry.getValue() != null) {
                headers.set(entry.getKey(), String.valueOf(entry.getValue()));
            }
        }
        return headers;
    }

    private Map<String, Object> parseJsonObject(String json) {
        if (!StringUtils.hasText(json)) {
            return Map.of();
        }
        try {
            return OBJECT_MAPPER.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception exception) {
            throw new ServiceUnavailableException("PARTNER_CONFIG_MISSING");
        }
    }

    private HttpMethod resolveHttpMethod(String rawMethod) {
        String method = StringUtils.hasText(rawMethod) ? rawMethod.trim().toUpperCase(Locale.ROOT) : "POST";
        try {
            return HttpMethod.valueOf(method);
        } catch (IllegalArgumentException exception) {
            throw new ExternalServiceException("Unsupported partner http method: " + method, exception);
        }
    }

    private String buildUrl(IntegrationConnectionEntity connection) {
        String baseUrl = asText(connection.getBaseUrl());
        String path = asText(connection.getEndpointPath());
        if (!StringUtils.hasText(baseUrl) || !StringUtils.hasText(path)) {
            throw new ServiceUnavailableException("PARTNER_CONFIG_MISSING");
        }
        String normalizedBase = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        String normalizedPath = path.startsWith("/") ? path : "/" + path;
        return normalizedBase + normalizedPath;
    }

    private String asText(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
