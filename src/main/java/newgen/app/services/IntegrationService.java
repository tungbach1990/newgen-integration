package newgen.app.services;

import newgen.app.dtos.request.ProviderExchangeRequestDto;
import newgen.app.dtos.request.RetryPendingVendorRegistrationsRequestDto;
import newgen.app.dtos.response.ProviderExchangeResponseDto;
import newgen.app.dtos.response.RetryPendingVendorRegistrationsResponseDto;
import newgen.app.dtos.response.VendorHealthResponseDto;

public interface IntegrationService {

    ProviderExchangeResponseDto exchangeProvider(String provider, ProviderExchangeRequestDto requestDto);

    VendorHealthResponseDto vendorHealth(String vendor, String serviceAuth);

    RetryPendingVendorRegistrationsResponseDto retryPendingVendorRegistrations(
            String vendor,
            String serviceAuth,
            RetryPendingVendorRegistrationsRequestDto requestDto
    );
}
