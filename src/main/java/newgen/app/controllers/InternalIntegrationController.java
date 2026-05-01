package newgen.app.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import newgen.app.dtos.base.BaseResponseDto;
import newgen.app.dtos.request.RetryPendingVendorRegistrationsRequestDto;
import newgen.app.dtos.response.RetryPendingVendorRegistrationsResponseDto;
import newgen.app.dtos.response.VendorHealthResponseDto;
import newgen.app.services.IntegrationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/vendors")
@RequiredArgsConstructor
public class InternalIntegrationController {

    private final IntegrationService integrationService;

    @GetMapping("/{vendor}/health")
    public ResponseEntity<BaseResponseDto<VendorHealthResponseDto>> health(
            @PathVariable("vendor") String vendor,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader("X-Service-Auth") String serviceAuth
    ) {
        return ResponseEntity.ok(BaseResponseDto.success(integrationService.vendorHealth(vendor, serviceAuth)));
    }

    @PostMapping("/{vendor}/registrations/retry-pending")
    public ResponseEntity<BaseResponseDto<RetryPendingVendorRegistrationsResponseDto>> retryPending(
            @PathVariable("vendor") String vendor,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader("X-Service-Auth") String serviceAuth,
            @Valid @RequestBody RetryPendingVendorRegistrationsRequestDto requestDto
    ) {
        return ResponseEntity.ok(BaseResponseDto.success(
                integrationService.retryPendingVendorRegistrations(vendor, serviceAuth, requestDto)
        ));
    }
}
