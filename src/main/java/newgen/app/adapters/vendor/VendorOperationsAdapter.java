package newgen.app.adapters.vendor;

import newgen.app.entities.IntegrationConnectionEntity;

public interface VendorOperationsAdapter {

    String vendorKey();

    boolean registerAccount(
            IntegrationConnectionEntity registerConnection,
            String account,
            String password
    );

    boolean health(IntegrationConnectionEntity healthConnection);
}
