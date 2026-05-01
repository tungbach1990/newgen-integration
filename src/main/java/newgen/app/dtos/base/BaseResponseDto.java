package newgen.app.dtos.base;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BaseResponseDto<T> {

    private T data;
    private BaseMetaDto meta;
    private Object error;

    public static <T> BaseResponseDto<T> success(T data) {
        return success(data, BaseMetaDto.create());
    }

    public static <T> BaseResponseDto<T> success(T data, BaseMetaDto meta) {
        return BaseResponseDto.<T>builder()
                .data(data)
                .meta(meta)
                .error(null)
                .build();
    }

    public static BaseResponseDto<Object> error(Object errorInfo) {
        return error(errorInfo, BaseMetaDto.create());
    }

    public static BaseResponseDto<Object> error(Object errorInfo, BaseMetaDto meta) {
        return BaseResponseDto.<Object>builder()
                .data(null)
                .meta(meta)
                .error(errorInfo)
                .build();
    }
}
