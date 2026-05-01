package newgen.app.adapters.provider;

import java.util.Map;
import newgen.app.entities.IntegrationConnectionEntity;

public interface ProviderExchangeAdapter {

    String providerKey();

    ProviderIdentityPayload exchange(
            IntegrationConnectionEntity connection,
            String authCode,
            Map<String, Object> clientContext
    );
}
