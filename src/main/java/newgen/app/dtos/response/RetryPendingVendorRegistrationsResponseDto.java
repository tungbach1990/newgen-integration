package newgen.app.dtos.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class RetryPendingVendorRegistrationsResponseDto {

    @JsonProperty("job_id")
    private final String jobId;

    private final int scanned;
    private final int retried;
    private final int success;

    @JsonProperty("still_pending")
    private final int stillPending;
}
