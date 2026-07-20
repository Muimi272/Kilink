package club.muimi.kilink.util;

import club.muimi.kilink.dto.Result;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

public class ResponseUtil {
    public static <T> ResponseEntity<Result<T>> ok(T data) {
        return ResponseEntity.ok(Result.success(data));
    }

    public static <T> ResponseEntity<Result<T>> badRequest(Integer code, String msg) {
        return ResponseEntity.status(code).body(Result.error(msg));
    }

    public static <T> ResponseEntity<Result<T>> error(String msg) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.error(msg));
    }
}
