package newgen.app.dtos.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProviderExchangeRequestDto {

    @NotBlank
    @JsonProperty("tenant_id")
    private String tenantId;

    @NotBlank
    @JsonProperty("auth_code")
    private String authCode;

    @JsonProperty("client_context")
    private Map<String, Object> clientContext;
}
