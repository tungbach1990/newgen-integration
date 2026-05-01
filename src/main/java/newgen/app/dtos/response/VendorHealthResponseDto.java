package newgen.app.dtos.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class VendorHealthResponseDto {

    private final String vendor;
    private final String status;

    @JsonProperty("checked_at")
    private final String checkedAt;
}
