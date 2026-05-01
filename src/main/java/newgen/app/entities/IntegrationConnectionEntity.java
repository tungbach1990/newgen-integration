package newgen.app.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "integration_connections",
        uniqueConstraints = @UniqueConstraint(columnNames = {"partner_type", "partner_key", "operation_key"})
)
@Getter
@Setter
@NoArgsConstructor
public class IntegrationConnectionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "partner_type", nullable = false, length = 20)
    private PartnerType partnerType;

    @Column(name = "partner_key", nullable = false, length = 50)
    private String partnerKey;

    @Column(name = "operation_key", nullable = false, length = 50)
    private String operationKey;

    @Column(name = "base_url", nullable = false, length = 500)
    private String baseUrl;

    @Column(name = "endpoint_path", nullable = false, length = 500)
    private String endpointPath;

    @Column(name = "http_method", nullable = false, length = 10)
    private String httpMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_type", nullable = false, length = 20)
    private IntegrationConnectionAuthType authType;

    @Column(name = "auth_config_json", columnDefinition = "TEXT")
    private String authConfigJson;

    @Column(name = "headers_json", columnDefinition = "TEXT")
    private String headersJson;

    @Column(name = "enabled", nullable = false)
    private Boolean enabled;

    @Column(name = "timeout_ms")
    private Integer timeoutMs;

    @Column(name = "retry_max")
    private Integer retryMax;

    @Column(name = "tls_insecure", nullable = false)
    private Boolean tlsInsecure;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
        if (enabled == null) {
            enabled = Boolean.TRUE;
        }
        if (tlsInsecure == null) {
            tlsInsecure = Boolean.FALSE;
        }
        if (authType == null) {
            authType = IntegrationConnectionAuthType.NONE;
        }
        if (httpMethod == null || httpMethod.isBlank()) {
            httpMethod = "POST";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
