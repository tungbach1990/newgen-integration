package newgen.app.adapters.provider;

import java.util.HashMap;
import java.util.Map;
import newgen.app.entities.IntegrationConnectionEntity;
import newgen.app.exceptions.ExternalServiceException;
import newgen.app.exceptions.UnauthorizedException;
import newgen.app.services.PartnerHttpClient;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class TammiProviderExchangeAdapter implements ProviderExchangeAdapter {

    private final PartnerHttpClient partnerHttpClient;

    public TammiProviderExchangeAdapter(PartnerHttpClient partnerHttpClient) {
        this.partnerHttpClient = partnerHttpClient;
    }

    @Override
    public String providerKey() {
        return "tammi";
    }

    @Override
    public ProviderIdentityPayload exchange(
            IntegrationConnectionEntity connection,
            String authCode,
            Map<String, Object> clientContext
    ) {
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("provider", providerKey());
        requestBody.put("auth_code", authCode);
        requestBody.put("client_context", clientContext == null ? Map.of() : clientContext);
        Map<String, Object> payload;
        try {
            payload = partnerHttpClient.callJson(connection, requestBody);
        } catch (ExternalServiceException exception) {
            String message = exception.getMessage() == null ? "" : exception.getMessage();
            if (message.contains("status=401") || message.contains("status=403")) {
                throw new UnauthorizedException("PROVIDER_CODE_INVALID");
            }
            throw exception;
        }

        String providerSubject = extractRequiredField(payload, "sub", "subject", "provider_subject", "openId", "userId");
        String phone = extractRequiredField(payload, "phone", "mobile", "phoneNumber");
        return new ProviderIdentityPayload(providerSubject, phone);
    }

    private String extractRequiredField(Map<String, Object> payload, String... keys) {
        for (String key : keys) {
            String value = extractFieldAsString(payload, key);
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        throw new UnauthorizedException("PROVIDER_CODE_INVALID");
    }

    @SuppressWarnings("unchecked")
    private String extractFieldAsString(Map<String, Object> payload, String key) {
        if (payload == null) {
            return null;
        }
        Object value = payload.get(key);
        if (value != null && StringUtils.hasText(String.valueOf(value))) {
            return String.valueOf(value).trim();
        }
        Object data = payload.get("data");
        if (data instanceof Map<?, ?> dataMap) {
            return extractFieldAsString((Map<String, Object>) dataMap, key);
        }
        Object user = payload.get("user");
        if (user instanceof Map<?, ?> userMap) {
            return extractFieldAsString((Map<String, Object>) userMap, key);
        }
        return null;
    }
}
