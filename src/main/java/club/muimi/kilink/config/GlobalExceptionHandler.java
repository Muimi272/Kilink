package club.muimi.kilink.config;

import club.muimi.kilink.exception.BusinessException;
import club.muimi.kilink.util.ResponseUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<?> handleBusiness(BusinessException e) {
        return ResponseUtil.badRequest(e.getCode(), e.getMessage());
    }
}