package newgen.app.dtos.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ProviderExchangeResponseDto {

    @JsonProperty("access_token")
    private final String accessToken;

    @JsonProperty("refresh_token")
    private final String refreshToken;

    @JsonProperty("expires_in")
    private final long expiresIn;

    private final ProviderExchangeUserDto user;

    @JsonProperty("vendor_registration")
    private final VendorRegistrationStatusDto vendorRegistration;
}
