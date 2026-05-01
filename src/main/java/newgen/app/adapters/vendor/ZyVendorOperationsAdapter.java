package newgen.app.adapters.vendor;

import java.util.HashMap;
import java.util.Map;
import newgen.app.entities.IntegrationConnectionEntity;
import newgen.app.exceptions.ExternalServiceException;
import newgen.app.exceptions.ServiceUnavailableException;
import newgen.app.services.PartnerHttpClient;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class ZyVendorOperationsAdapter implements VendorOperationsAdapter {

    private final PartnerHttpClient partnerHttpClient;

    public ZyVendorOperationsAdapter(PartnerHttpClient partnerHttpClient) {
        this.partnerHttpClient = partnerHttpClient;
    }

    @Override
    public String vendorKey() {
        return "zy";
    }

    @Override
    public boolean registerAccount(
            IntegrationConnectionEntity registerConnection,
            String account,
            String password
    ) {
        if (!StringUtils.hasText(account)) {
            return false;
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("account", account);
        payload.put("password", password);
        try {
            Map<String, Object> response = partnerHttpClient.callJson(registerConnection, payload);
            return isSuccessResponse(response) || isAlreadyRegistered(response);
        } catch (ExternalServiceException exception) {
            return false;
        }
    }

    @Override
    public boolean health(IntegrationConnectionEntity healthConnection) {
        Map<String, Object> authConfig = partnerHttpClient.parseAuthConfig(healthConnection);
        String phone = asText(authConfig.get("phone"));
        String password = asText(authConfig.get("password"));
        if (!StringUtils.hasText(phone) || !StringUtils.hasText(password)) {
            throw new ServiceUnavailableException("PARTNER_CONFIG_MISSING");
        }

        Map<String, Object> request = new HashMap<>();
        request.put("phone", phone);
        request.put("password", password);
        Map<String, Object> response = partnerHttpClient.callJson(healthConnection, request);
        return isSuccessResponse(response);
    }

    private boolean isSuccessResponse(Map<String, Object> response) {
        if (response == null) {
            return false;
        }
        Object success = response.get("success");
        if (success instanceof Boolean successBool) {
            return successBool;
        }
        Object code = response.get("code");
        if (code instanceof Number number) {
            return number.intValue() == 0;
        }
        return false;
    }

    private boolean isAlreadyRegistered(Map<String, Object> response) {
        if (response == null) {
            return false;
        }
        String message = String.valueOf(response.getOrDefault("message", response.get("msg")));
        return StringUtils.hasText(message) && message.toLowerCase().contains("already");
    }

    private String asText(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
