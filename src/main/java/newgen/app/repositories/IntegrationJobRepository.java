package newgen.app.repositories;

import newgen.app.entities.IntegrationJobEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationJobRepository extends JpaRepository<IntegrationJobEntity, Long> {
}
