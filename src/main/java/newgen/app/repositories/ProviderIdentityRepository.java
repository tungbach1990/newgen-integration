package newgen.app.repositories;

import java.util.Optional;
import newgen.app.entities.ProviderIdentityEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProviderIdentityRepository extends JpaRepository<ProviderIdentityEntity, Long> {

    Optional<ProviderIdentityEntity> findByTenantIdAndProviderAndProviderSubject(
            String tenantId,
            String provider,
            String providerSubject
    );
}
