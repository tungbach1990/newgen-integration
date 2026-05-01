package newgen.app.services;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import newgen.app.adapters.provider.ProviderExchangeAdapter;
import newgen.app.adapters.vendor.VendorOperationsAdapter;
import org.springframework.stereotype.Component;

@Component
public class PartnerAdapterRegistry {

    private final Map<String, ProviderExchangeAdapter> providerAdapters;
    private final Map<String, VendorOperationsAdapter> vendorAdapters;

    public PartnerAdapterRegistry(
            List<ProviderExchangeAdapter> providerAdapters,
            List<VendorOperationsAdapter> vendorAdapters
    ) {
        this.providerAdapters = new LinkedHashMap<>();
        for (ProviderExchangeAdapter adapter : providerAdapters) {
            this.providerAdapters.put(normalize(adapter.providerKey()), adapter);
        }

        this.vendorAdapters = new LinkedHashMap<>();
        for (VendorOperationsAdapter adapter : vendorAdapters) {
            this.vendorAdapters.put(normalize(adapter.vendorKey()), adapter);
        }
    }

    public Optional<ProviderExchangeAdapter> findProviderAdapter(String providerKey) {
        return Optional.ofNullable(providerAdapters.get(normalize(providerKey)));
    }

    public Optional<VendorOperationsAdapter> findVendorAdapter(String vendorKey) {
        return Optional.ofNullable(vendorAdapters.get(normalize(vendorKey)));
    }

    public String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
