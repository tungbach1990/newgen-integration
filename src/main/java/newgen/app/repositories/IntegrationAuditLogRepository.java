package newgen.app.repositories;

import newgen.app.entities.IntegrationAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationAuditLogRepository extends JpaRepository<IntegrationAuditLogEntity, Long> {
}
