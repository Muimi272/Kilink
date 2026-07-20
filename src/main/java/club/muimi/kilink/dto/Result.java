package club.muimi.kilink.dto;

import lombok.Getter;

@Getter
public class Result<T> {
    private final T data;
    private final String message;
    private final Long timestamp;

    private Result(String message, T data) {
        this.message = message;
        this.data = data;
        this.timestamp = System.currentTimeMillis();
    }

    public static <T> Result<T> success(T data) {
        return new Result<>("success", data);
    }

    public static <T> Result<T> error(String message) {
        return new Result<>(message, null);
    }
}
