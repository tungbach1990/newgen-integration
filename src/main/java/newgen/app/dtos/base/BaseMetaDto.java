package newgen.app.dtos.base;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;

@Getter
public class BaseMetaDto {

    @JsonProperty("request_id")
    private final String requestId;

    private final String timestamp;

    public BaseMetaDto(String requestId, String timestamp) {
        this.requestId = requestId;
        this.timestamp = timestamp;
    }

    public static BaseMetaDto create() {
        return new BaseMetaDto(UUID.randomUUID().toString(), Instant.now().toString());
    }
}
