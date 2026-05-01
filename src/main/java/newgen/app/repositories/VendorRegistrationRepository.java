package newgen.app.repositories;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import newgen.app.entities.VendorRegistrationEntity;
import newgen.app.entities.VendorRegistrationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VendorRegistrationRepository extends JpaRepository<VendorRegistrationEntity, Long> {

    Optional<VendorRegistrationEntity> findByTenantIdAndVendorAndInternalUserId(
            String tenantId,
            String vendor,
            UUID internalUserId
    );

    List<VendorRegistrationEntity> findTop200ByVendorAndStatusAndNextRetryAtLessThanEqualOrderByUpdatedAtAsc(
            String vendor,
            VendorRegistrationStatus status,
            LocalDateTime nextRetryAt
    );

    List<VendorRegistrationEntity> findTop200ByVendorAndStatusOrderByUpdatedAtAsc(
            String vendor,
            VendorRegistrationStatus status
    );
}
