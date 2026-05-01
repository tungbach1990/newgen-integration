package newgen.app.services.impl;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import newgen.app.adapters.provider.ProviderExchangeAdapter;
import newgen.app.adapters.provider.ProviderIdentityPayload;
import newgen.app.adapters.vendor.VendorOperationsAdapter;
import newgen.app.dtos.request.ProviderExchangeRequestDto;
import newgen.app.dtos.request.RetryPendingVendorRegistrationsRequestDto;
import newgen.app.dtos.response.ProviderExchangeResponseDto;
import newgen.app.dtos.response.ProviderExchangeUserDto;
import newgen.app.dtos.response.RetryPendingVendorRegistrationsResponseDto;
import newgen.app.dtos.response.VendorHealthResponseDto;
import newgen.app.dtos.response.VendorRegistrationStatusDto;
import newgen.app.entities.IntegrationAuditLogEntity;
import newgen.app.entities.IntegrationConnectionEntity;
import newgen.app.entities.IntegrationJobEntity;
import newgen.app.entities.IntegrationJobStatus;
import newgen.app.entities.IntegrationJobType;
import newgen.app.entities.PartnerType;
import newgen.app.entities.ProviderIdentityEntity;
import newgen.app.entities.ProviderIdentityStatus;
import newgen.app.entities.VendorRegistrationEntity;
import newgen.app.entities.VendorRegistrationStatus;
import newgen.app.exceptions.BadRequestException;
import newgen.app.exceptions.ExternalServiceException;
import newgen.app.exceptions.ForbiddenException;
import newgen.app.exceptions.NotFoundException;
import newgen.app.exceptions.ServiceUnavailableException;
import newgen.app.exceptions.UnauthorizedException;
import newgen.app.repositories.IntegrationAuditLogRepository;
import newgen.app.repositories.IntegrationConnectionRepository;
import newgen.app.repositories.IntegrationJobRepository;
import newgen.app.repositories.ProviderIdentityRepository;
import newgen.app.repositories.VendorRegistrationRepository;
import newgen.app.services.IntegrationService;
import newgen.app.services.PartnerAdapterRegistry;
import newgen.app.services.PartnerHttpClient;
import newgen.app.utils.RestClientUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationServiceImpl implements IntegrationService {

    private final ProviderIdentityRepository providerIdentityRepository;
    private final VendorRegistrationRepository vendorRegistrationRepository;
    private final IntegrationJobRepository integrationJobRepository;
    private final IntegrationAuditLogRepository integrationAuditLogRepository;
    private final IntegrationConnectionRepository integrationConnectionRepository;
    private final RestClientUtils restClientUtils;
    private final PartnerAdapterRegistry adapterRegistry;
    private final PartnerHttpClient partnerHttpClient;

    @Value("${auth.api.url}")
    private String authApiUrl;

    @Value("${auth.api.register-path}")
    private String authRegisterPath;

    @Value("${auth.api.internal-token-issue-path}")
    private String authInternalTokenIssuePath;

    @Value("${auth.api.service-auth:}")
    private String authServiceAuth;

    @Value("${events.api.url:}")
    private String eventsApiUrl;

    @Value("${events.api.ingest-path:/internal/events/ingest}")
    private String eventsIngestPath;

    @Value("${events.api.service-auth:}")
    private String eventsServiceAuth;

    @Value("${integration.internal.service-auth}")
    private String integrationInternalServiceAuth;

    @Value("${integration.retry.max-attempts:5}")
    private int maxRetryAttempts;

    @Override
    @Transactional
    public ProviderExchangeResponseDto exchangeProvider(String provider, ProviderExchangeRequestDto requestDto) {
        String providerKey = normalizePartnerKey(provider);
        ProviderExchangeAdapter providerAdapter = resolveProviderAdapter(providerKey);
        IntegrationConnectionEntity providerConnection = loadRequiredConnection(PartnerType.PROVIDER, providerKey, "exchange");

        String tenantId = requireText(requestDto.getTenantId(), "tenant_id");
        String authCode = requireText(requestDto.getAuthCode(), "auth_code");
        ProviderIdentityPayload identityPayload = providerAdapter.exchange(
                providerConnection,
                authCode,
                requestDto.getClientContext()
        );

        ProviderIdentityEntity providerIdentity = providerIdentityRepository
                .findByTenantIdAndProviderAndProviderSubject(tenantId, providerKey, identityPayload.providerSubject())
                .orElse(null);

        AuthTokenResult tokenResult;
        UUID internalUserId;
        if (providerIdentity != null) {
            tokenResult = issueAuthToken(
                    tenantId,
                    providerIdentity.getInternalUserId(),
                    identityPayload.phone(),
                    providerKey,
                    requestDto.getClientContext()
            );
            internalUserId = providerIdentity.getInternalUserId();
        } else {
            tokenResult = registerThenIssueIfNeeded(
                    tenantId,
                    identityPayload.phone(),
                    providerKey,
                    requestDto.getClientContext()
            );
            internalUserId = tokenResult.internalUserId();

            providerIdentity = new ProviderIdentityEntity();
            providerIdentity.setTenantId(tenantId);
            providerIdentity.setProvider(providerKey);
            providerIdentity.setProviderSubject(identityPayload.providerSubject());
            providerIdentity.setPhoneSnapshot(identityPayload.phone());
            providerIdentity.setInternalUserId(internalUserId);
            providerIdentity.setStatus(ProviderIdentityStatus.ACTIVE);
            providerIdentity = providerIdentityRepository.save(providerIdentity);
        }

        String vendorKey = resolveRegistrationVendor(providerConnection);
        VendorOperationsAdapter vendorAdapter = resolveVendorAdapter(vendorKey);
        IntegrationConnectionEntity vendorRegisterConnection = loadRequiredConnection(PartnerType.VENDOR, vendorKey, "register");

        VendorRegistrationStatusDto vendorStatus = upsertVendorRegistration(
                tenantId,
                vendorKey,
                vendorAdapter,
                vendorRegisterConnection,
                internalUserId,
                providerIdentity.getId(),
                identityPayload.phone(),
                providerKey,
                requestDto.getClientContext(),
                "provider_exchange"
        );

        writeAuditLog(tenantId, "provider_exchange", identityPayload.providerSubject(), null, tokenResult.internalUserId().toString());

        return new ProviderExchangeResponseDto(
                tokenResult.accessToken(),
                tokenResult.refreshToken(),
                tokenResult.expiresIn(),
                new ProviderExchangeUserDto(tokenResult.internalUserId().toString(), tenantId, providerKey),
                vendorStatus
        );
    }

    @Override
    public VendorHealthResponseDto vendorHealth(String vendor, String serviceAuth) {
        validateInternalServiceAuth(serviceAuth);

        String vendorKey = normalizePartnerKey(vendor);
        VendorOperationsAdapter vendorAdapter = resolveVendorAdapter(vendorKey);
        IntegrationConnectionEntity healthConnection = loadRequiredConnection(PartnerType.VENDOR, vendorKey, "health");

        boolean healthy = vendorAdapter.health(healthConnection);
        if (!healthy) {
            throw new ExternalServiceException("UPSTREAM_HEALTH_FAILED");
        }
        return new VendorHealthResponseDto(vendorKey, "active", Instant.now().toString());
    }

    @Override
    @Transactional
    public RetryPendingVendorRegistrationsResponseDto retryPendingVendorRegistrations(
            String vendor,
            String serviceAuth,
            RetryPendingVendorRegistrationsRequestDto requestDto
    ) {
        validateInternalServiceAuth(serviceAuth);

        String vendorKey = normalizePartnerKey(vendor);
        VendorOperationsAdapter vendorAdapter = resolveVendorAdapter(vendorKey);
        IntegrationConnectionEntity registerConnection = loadRequiredConnection(PartnerType.VENDOR, vendorKey, "register");

        int limit = requestDto.getLimit() == null ? 200 : requestDto.getLimit();
        boolean dryRun = Boolean.TRUE.equals(requestDto.getDryRun());
        String jobId = "job-int-retry-" + UUID.randomUUID().toString().substring(0, 8);

        IntegrationJobEntity jobEntity = new IntegrationJobEntity();
        jobEntity.setJobId(jobId);
        jobEntity.setJobType(IntegrationJobType.VENDOR_RETRY);
        jobEntity.setStatus(IntegrationJobStatus.RUNNING);
        jobEntity.setStartedAt(LocalDateTime.now());
        integrationJobRepository.save(jobEntity);

        List<VendorRegistrationEntity> pendingList = vendorRegistrationRepository
                .findTop200ByVendorAndStatusAndNextRetryAtLessThanEqualOrderByUpdatedAtAsc(
                        vendorKey,
                        VendorRegistrationStatus.PENDING_MANUAL,
                        LocalDateTime.now()
                );
        if (pendingList.isEmpty()) {
            pendingList = vendorRegistrationRepository
                    .findTop200ByVendorAndStatusOrderByUpdatedAtAsc(vendorKey, VendorRegistrationStatus.PENDING_MANUAL);
        }
        if (pendingList.size() > limit) {
            pendingList = pendingList.subList(0, limit);
        }

        int scanned = pendingList.size();
        int retried = 0;
        int success = 0;
        int stillPending = 0;

        for (VendorRegistrationEntity registration : pendingList) {
            retried++;
            if (dryRun) {
                stillPending++;
                continue;
            }

            Optional<ProviderIdentityEntity> providerIdentityOpt = providerIdentityRepository.findById(registration.getProviderIdentityId());
            String account = providerIdentityOpt.map(ProviderIdentityEntity::getPhoneSnapshot).orElse(registration.getVendorAccountRef());

            boolean registered = vendorAdapter.registerAccount(
                    registerConnection,
                    account,
                    buildVendorPasswordHint(registration.getInternalUserId(), account)
            );
            if (registered) {
                registration.setStatus(VendorRegistrationStatus.ACTIVE);
                registration.setLastErrorCode(null);
                registration.setLastErrorMessage(null);
                registration.setNextRetryAt(null);
                vendorRegistrationRepository.save(registration);
                success++;
                publishIntegrationEvent(
                        registration.getTenantId(),
                        "integration.vendor.registration.succeeded.v1",
                        "INFO",
                        "vendor_retry_" + registration.getId(),
                        Map.of(
                                "vendor", vendorKey,
                                "internal_user_id", registration.getInternalUserId().toString(),
                                "status", "active",
                                "job_id", jobId
                        )
                );
            } else {
                int attempts = registration.getRetryCount() == null ? 0 : registration.getRetryCount();
                attempts += 1;
                registration.setRetryCount(attempts);
                registration.setStatus(VendorRegistrationStatus.PENDING_MANUAL);
                registration.setLastErrorCode("UPSTREAM_UNAVAILABLE");
                registration.setLastErrorMessage(vendorKey + " register failed.");
                registration.setNextRetryAt(LocalDateTime.now().plus(5, ChronoUnit.MINUTES));
                vendorRegistrationRepository.save(registration);
                stillPending++;

                if (attempts >= maxRetryAttempts) {
                    publishIntegrationEvent(
                            registration.getTenantId(),
                            "integration.vendor.registration.retry.exhausted.v1",
                            "ERROR",
                            "vendor_retry_exhausted_" + registration.getId(),
                            Map.of(
                                    "vendor", vendorKey,
                                    "internal_user_id", registration.getInternalUserId().toString(),
                                    "retry_count", attempts,
                                    "job_id", jobId
                            )
                    );
                }
            }
        }

        jobEntity.setStatus(IntegrationJobStatus.SUCCESS);
        jobEntity.setEndedAt(LocalDateTime.now());
        jobEntity.setSummaryJson(String.format(
                "{\"vendor\":\"%s\",\"scanned\":%d,\"retried\":%d,\"success\":%d,\"still_pending\":%d}",
                vendorKey, scanned, retried, success, stillPending
        ));
        integrationJobRepository.save(jobEntity);

        return new RetryPendingVendorRegistrationsResponseDto(jobId, scanned, retried, success, stillPending);
    }

    private AuthTokenResult registerThenIssueIfNeeded(
            String tenantId,
            String phone,
            String providerKey,
            Map<String, Object> clientContext
    ) {
        try {
            Map<String, Object> registerBody = new HashMap<>();
            registerBody.put("tenant_id", tenantId);
            registerBody.put("phone", phone);
            registerBody.put("password", buildVendorPasswordHint(null, phone));
            registerBody.put("client_context", clientContext);

            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Request-Id", UUID.randomUUID().toString());
            Map<String, Object> response = restClientUtils.exchange(
                    authApiUrl + authRegisterPath,
                    HttpMethod.POST,
                    registerBody,
                    headers,
                    Map.class
            ).getBody();
            return extractAuthTokenResult(response);
        } catch (ExternalServiceException exception) {
            String message = exception.getMessage() == null ? "" : exception.getMessage();
            if (message.contains("USER_ALREADY_EXISTS")) {
                return issueAuthToken(tenantId, null, phone, providerKey, clientContext);
            }
            throw new BadRequestException("AUTH_BRIDGE_FAILED");
        }
    }

    private AuthTokenResult issueAuthToken(
            String tenantId,
            UUID internalUserId,
            String phone,
            String providerKey,
            Map<String, Object> clientContext
    ) {
        if (!StringUtils.hasText(authServiceAuth)) {
            throw new BadRequestException("auth.api.service-auth is required.");
        }

        Map<String, Object> request = new HashMap<>();
        request.put("tenant_id", tenantId);
        if (internalUserId != null) {
            request.put("internal_user_id", internalUserId.toString());
        }
        if (StringUtils.hasText(phone)) {
            request.put("phone", phone);
        }
        request.put("provider", providerKey);
        request.put("client_context", clientContext == null ? Map.of() : clientContext);

        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Auth", authServiceAuth);
        headers.set("X-Request-Id", UUID.randomUUID().toString());
        Map<String, Object> response = restClientUtils.exchange(
                authApiUrl + authInternalTokenIssuePath,
                HttpMethod.POST,
                request,
                headers,
                Map.class
        ).getBody();
        return extractAuthTokenResult(response);
    }

    private VendorRegistrationStatusDto upsertVendorRegistration(
            String tenantId,
            String vendor,
            VendorOperationsAdapter vendorAdapter,
            IntegrationConnectionEntity registerConnection,
            UUID internalUserId,
            Long providerIdentityId,
            String accountRef,
            String provider,
            Map<String, Object> clientContext,
            String action
    ) {
        VendorRegistrationEntity registration = vendorRegistrationRepository
                .findByTenantIdAndVendorAndInternalUserId(tenantId, vendor, internalUserId)
                .orElseGet(VendorRegistrationEntity::new);

        registration.setTenantId(tenantId);
        registration.setVendor(vendor);
        registration.setInternalUserId(internalUserId);
        registration.setProviderIdentityId(providerIdentityId);
        registration.setVendorAccountRef(accountRef);

        boolean registered = vendorAdapter.registerAccount(
                registerConnection,
                accountRef,
                buildVendorPasswordHint(internalUserId, accountRef)
        );
        if (registered) {
            registration.setStatus(VendorRegistrationStatus.ACTIVE);
            registration.setLastErrorCode(null);
            registration.setLastErrorMessage(null);
            registration.setNextRetryAt(null);
            registration.setRetryCount(0);
            vendorRegistrationRepository.save(registration);
            return new VendorRegistrationStatusDto(vendor, "active", false);
        }

        int attempts = registration.getRetryCount() == null ? 0 : registration.getRetryCount();
        registration.setRetryCount(attempts + 1);
        registration.setStatus(VendorRegistrationStatus.PENDING_MANUAL);
        registration.setLastErrorCode("UPSTREAM_UNAVAILABLE");
        registration.setLastErrorMessage(vendor + " register failed.");
        registration.setNextRetryAt(LocalDateTime.now().plus(5, ChronoUnit.MINUTES));
        vendorRegistrationRepository.save(registration);
        publishIntegrationEvent(
                tenantId,
                "integration.vendor.registration.pending_manual.v1",
                "ERROR",
                action + "_" + internalUserId,
                Map.of(
                        "provider", provider,
                        "vendor", vendor,
                        "internal_user_id", internalUserId.toString(),
                        "pending_manual", true,
                        "client_context", clientContext == null ? Map.of() : clientContext
                )
        );
        return new VendorRegistrationStatusDto(vendor, "pending_manual", true);
    }

    private String resolveRegistrationVendor(IntegrationConnectionEntity providerConnection) {
        Map<String, Object> config = partnerHttpClient.parseAuthConfig(providerConnection);
        String vendor = asString(config.get("register_vendor"));
        if (!StringUtils.hasText(vendor)) {
            throw new ServiceUnavailableException("PARTNER_CONFIG_MISSING");
        }
        return normalizePartnerKey(vendor);
    }

    private void publishIntegrationEvent(
            String tenantId,
            String eventType,
            String severity,
            String externalEventId,
            Map<String, Object> payloadSummary
    ) {
        if (!StringUtils.hasText(eventsApiUrl) || !StringUtils.hasText(eventsServiceAuth)) {
            return;
        }
        Map<String, Object> eventBody = new HashMap<>();
        eventBody.put("tenant_id", tenantId);
        eventBody.put("vendor", "integration");
        eventBody.put("external_event_id", externalEventId);
        eventBody.put("event_type", eventType);
        eventBody.put("severity", severity);
        eventBody.put("occurred_at", Instant.now().toString());
        eventBody.put("payload_summary", payloadSummary);

        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Service-Auth", eventsServiceAuth);
        headers.set("X-Request-Id", UUID.randomUUID().toString());
        try {
            restClientUtils.exchange(
                    eventsApiUrl + eventsIngestPath,
                    HttpMethod.POST,
                    eventBody,
                    headers,
                    Map.class
            );
        } catch (Exception exception) {
            log.warn("Skip integration event publish due to downstream failure: {}", exception.getMessage());
        }
    }

    private void writeAuditLog(String tenantId, String action, String targetRef, String beforeJson, String afterJson) {
        IntegrationAuditLogEntity entity = new IntegrationAuditLogEntity();
        entity.setTenantId(tenantId);
        entity.setActorType("system");
        entity.setActorRef("integration-service");
        entity.setAction(action);
        entity.setTargetRef(targetRef);
        entity.setBeforeJson(beforeJson);
        entity.setAfterJson(afterJson);
        integrationAuditLogRepository.save(entity);
    }

    private IntegrationConnectionEntity loadRequiredConnection(
            PartnerType partnerType,
            String partnerKey,
            String operationKey
    ) {
        IntegrationConnectionEntity connection = integrationConnectionRepository
                .findByPartnerTypeAndPartnerKeyAndOperationKey(partnerType, partnerKey, operationKey)
                .orElseThrow(() -> new ServiceUnavailableException("PARTNER_CONFIG_MISSING"));
        if (!Boolean.TRUE.equals(connection.getEnabled())) {
            throw new ForbiddenException("PARTNER_DISABLED");
        }
        return connection;
    }

    private ProviderExchangeAdapter resolveProviderAdapter(String providerKey) {
        return adapterRegistry
                .findProviderAdapter(providerKey)
                .orElseThrow(() -> new NotFoundException("PARTNER_NOT_SUPPORTED"));
    }

    private VendorOperationsAdapter resolveVendorAdapter(String vendorKey) {
        return adapterRegistry
                .findVendorAdapter(vendorKey)
                .orElseThrow(() -> new NotFoundException("PARTNER_NOT_SUPPORTED"));
    }

    private void validateInternalServiceAuth(String serviceAuth) {
        if (!StringUtils.hasText(serviceAuth) || !serviceAuth.equals(integrationInternalServiceAuth)) {
            throw new UnauthorizedException("SERVICE_AUTH_INVALID");
        }
    }

    private String normalizePartnerKey(String value) {
        String normalized = adapterRegistry.normalize(value);
        if (!StringUtils.hasText(normalized)) {
            throw new NotFoundException("PARTNER_NOT_SUPPORTED");
        }
        return normalized;
    }

    @SuppressWarnings("unchecked")
    private AuthTokenResult extractAuthTokenResult(Map<String, Object> response) {
        if (response == null || !(response.get("data") instanceof Map<?, ?> rawData)) {
            throw new BadRequestException("AUTH_BRIDGE_FAILED");
        }
        Map<String, Object> data = (Map<String, Object>) rawData;
        String accessToken = asString(data.get("access_token"));
        String refreshToken = asString(data.get("refresh_token"));
        Long expiresIn = asLong(data.get("expires_in"));
        Map<String, Object> user = data.get("user") instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
        String internalUserIdRaw = asString(user.get("internal_user_id"));
        String tenantId = asString(user.get("tenant_id"));

        if (!StringUtils.hasText(accessToken) || !StringUtils.hasText(refreshToken) || !StringUtils.hasText(internalUserIdRaw)) {
            throw new BadRequestException("AUTH_BRIDGE_FAILED");
        }

        UUID internalUserId;
        try {
            internalUserId = UUID.fromString(internalUserIdRaw);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("AUTH_BRIDGE_FAILED");
        }

        return new AuthTokenResult(accessToken, refreshToken, expiresIn == null ? 900L : expiresIn, internalUserId, tenantId);
    }

    private String buildVendorPasswordHint(UUID internalUserId, String account) {
        if (internalUserId != null) {
            return "Ng@" + internalUserId.toString().replace("-", "").substring(0, 10) + "1a";
        }
        String seed = StringUtils.hasText(account) ? account.replaceAll("[^0-9A-Za-z]", "") : UUID.randomUUID().toString().replace("-", "");
        if (seed.length() < 10) {
            seed = seed + "newgen2026";
        }
        return "Ng@" + seed.substring(0, 10) + "1a";
    }

    private String requireText(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            throw new BadRequestException(fieldName + " is required.");
        }
        return value.trim();
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private record AuthTokenResult(
            String accessToken,
            String refreshToken,
            long expiresIn,
            UUID internalUserId,
            String tenantId
    ) {
    }
}
