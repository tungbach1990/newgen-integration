package newgen.app.dtos.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RetryPendingVendorRegistrationsRequestDto {

    @Min(1)
    @Max(1000)
    private Integer limit = 200;

    @JsonProperty("dry_run")
    private Boolean dryRun = false;
}
