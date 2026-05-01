package newgen.app.utils;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import newgen.app.exceptions.ExternalServiceException;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

@Slf4j
@Component
@RequiredArgsConstructor
public class RestClientUtils {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final RestTemplate restTemplate;

    public <T> T get(String url, Class<T> responseType) {
        try {
            log.info("Calling third-party GET API: url={}", url);
            T response = restTemplate.getForObject(url, responseType);
            log.info("Third-party GET API response: url={}, body={}", url, toLogJson(response));
            return response;
        } catch (RestClientResponseException exception) {
            String message = buildErrorMessage("GET", url, exception);
            log.error(message, exception);
            throw new ExternalServiceException(message, exception);
        } catch (RestClientException exception) {
            String message = String.format("Third-party GET API failed: url=%s, message=%s", url, exception.getMessage());
            log.error(message, exception);
            throw new ExternalServiceException(message, exception);
        }
    }

    public <T, R> R post(String url, T requestBody, Class<R> responseType) {
        try {
            log.info("Calling third-party POST API: url={}", url);
            R response = restTemplate.postForObject(url, requestBody, responseType);
            log.info("Third-party POST API response: url={}, body={}", url, toLogJson(response));
            return response;
        } catch (RestClientResponseException exception) {
            String message = buildErrorMessage("POST", url, exception);
            log.error(message, exception);
            throw new ExternalServiceException(message, exception);
        } catch (RestClientException exception) {
            String message = String.format("Third-party POST API failed: url=%s, message=%s", url, exception.getMessage());
            log.error(message, exception);
            throw new ExternalServiceException(message, exception);
        }
    }

    public <T, R> ResponseEntity<R> exchange(
            String url,
            HttpMethod httpMethod,
            T requestBody,
            HttpHeaders headers,
            Class<R> responseType
    ) {
        try {
            log.info("Calling third-party API: method={}, url={}", httpMethod, url);
            HttpEntity<T> requestEntity = new HttpEntity<>(requestBody, headers);
            ResponseEntity<R> response = restTemplate.exchange(url, httpMethod, requestEntity, responseType);
            log.info(
                    "Third-party API response: method={}, url={}, status={}, body={}",
                    httpMethod,
                    url,
                    response.getStatusCode(),
                    toLogJson(response.getBody())
            );
            return response;
        } catch (RestClientResponseException exception) {
            String message = buildErrorMessage(String.valueOf(httpMethod), url, exception);
            log.error(message, exception);
            throw new ExternalServiceException(message, exception);
        } catch (RestClientException exception) {
            String message = String.format("Third-party API failed: method=%s, url=%s, message=%s", httpMethod, url, exception.getMessage());
            log.error(message, exception);
            throw new ExternalServiceException(message, exception);
        }
    }

    private String buildErrorMessage(String method, String url, RestClientResponseException exception) {
        String responseBody = exception.getResponseBodyAsString();
        if (responseBody == null || responseBody.isBlank()) {
            return String.format("Third-party API failed: method=%s, url=%s, status=%s, message=%s",
                    method,
                    url,
                    exception.getStatusCode(),
                    exception.getMessage());
        }
        return String.format("Third-party API failed: method=%s, url=%s, status=%s, response=%s",
                method,
                url,
                exception.getStatusCode(),
                responseBody);
    }

    private String toLogJson(Object response) {
        if (response == null) {
            return "null";
        }
        try {
            return OBJECT_MAPPER.writeValueAsString(response);
        } catch (JsonProcessingException exception) {
            return String.valueOf(response);
        }
    }
}
