package newgen.app.dtos.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class VendorRegistrationStatusDto {

    private final String vendor;
    private final String status;

    @JsonProperty("pending_manual")
    private final boolean pendingManual;
}
