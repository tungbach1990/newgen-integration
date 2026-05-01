package newgen.app.dtos.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ProviderExchangeUserDto {

    @JsonProperty("internal_user_id")
    private final String internalUserId;

    @JsonProperty("tenant_id")
    private final String tenantId;

    private final String provider;
}
