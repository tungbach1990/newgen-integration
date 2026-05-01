package newgen.app.repositories;

import java.util.Optional;
import newgen.app.entities.IntegrationConnectionEntity;
import newgen.app.entities.PartnerType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationConnectionRepository extends JpaRepository<IntegrationConnectionEntity, Long> {

    Optional<IntegrationConnectionEntity> findByPartnerTypeAndPartnerKeyAndOperationKey(
            PartnerType partnerType,
            String partnerKey,
            String operationKey
    );
}
