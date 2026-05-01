package newgen.app.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import newgen.app.dtos.base.BaseResponseDto;
import newgen.app.dtos.request.ProviderExchangeRequestDto;
import newgen.app.dtos.response.ProviderExchangeResponseDto;
import newgen.app.services.IntegrationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/providers")
@RequiredArgsConstructor
public class IntegrationController {

    private final IntegrationService integrationService;

    @PostMapping("/{provider}/exchange")
    public ResponseEntity<BaseResponseDto<ProviderExchangeResponseDto>> exchange(
            @PathVariable("provider") String provider,
            @RequestHeader("X-Request-Id") String requestId,
            @Valid @RequestBody ProviderExchangeRequestDto requestDto
    ) {
        return ResponseEntity.ok(BaseResponseDto.success(integrationService.exchangeProvider(provider, requestDto)));
    }
}
