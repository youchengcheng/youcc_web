package com.youcc.blog.exception;

import com.youcc.blog.common.Result;
import com.youcc.blog.enums.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 全局异常处理器。把各类异常统一转换为 {@link Result} 响应体，并同步设置 HTTP 状态码。
 * <p>
 * 处理顺序：具体异常优先于宽泛异常，Spring 会按最匹配的类型选择处理方法。
 * 约定：4xx 只记 WARN（可预期分支），5xx 记 ERROR 并带堆栈。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 限流/锁定：返回 429 + 42901，并在响应头附带 Retry-After 秒数 */
    @ExceptionHandler(RateLimitException.class)
    public ResponseEntity<Result<Object>> handleRateLimit(RateLimitException ex, HttpServletRequest httpServletRequest) {
        log.warn("触发限流 [{} {}] retryAfter={}s", httpServletRequest.getMethod(), httpServletRequest.getRequestURI(), ex.getRetryAfterSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(ex.getRetryAfterSeconds()))
                .body(Result.fail(ex.getCode(), ex.getMessage()));
    }

    /** 业务异常：可预期分支，按异常携带的错误码返回 */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Object>> handleBizException(BizException ex, HttpServletRequest httpServletRequest) {
        log.warn("业务异常 [{} {}] code={} message={}", httpServletRequest.getMethod(), httpServletRequest.getRequestURI(), ex.getCode(), ex.getMessage());
        Result<Object> body = ex.getData() == null
                ? Result.fail(ex.getCode(), ex.getMessage())
                : Result.fail(ex.getCode(), ex.getMessage(), ex.getData());
        return ResponseEntity.status(ex.getHttpStatus()).body(body);
    }

    /** @RequestBody + @Valid 校验失败 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Map<String, String>>> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                                   HttpServletRequest httpServletRequest) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            // 同一字段多个校验注解时保留第一条提示
            fields.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        log.warn("参数校验失败 [{} {}] {}", httpServletRequest.getMethod(), httpServletRequest.getRequestURI(), fields);
        return ResponseEntity.badRequest()
                .body(Result.fail(ErrorCode.PARAM_INVALID, ErrorCode.PARAM_INVALID.getMessage(), fields));
    }

    /** 表单/查询参数绑定校验失败 */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<Result<Map<String, String>>> handleBindException(BindException ex, HttpServletRequest httpServletRequest) {
        Map<String, String> fields = new HashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        log.warn("参数绑定失败 [{} {}] {}", httpServletRequest.getMethod(), httpServletRequest.getRequestURI(), fields);
        return ResponseEntity.badRequest()
                .body(Result.fail(ErrorCode.PARAM_INVALID, ErrorCode.PARAM_INVALID.getMessage(), fields));
    }

    /** @RequestParam / @PathVariable 上的约束校验失败 */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<Map<String, String>>> handleConstraintViolation(ConstraintViolationException ex,
                                                                                HttpServletRequest httpServletRequest) {
        Map<String, String> fields = new HashMap<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            String path = violation.getPropertyPath().toString();
            // 取最后一个节点作为字段名：create.arg0.title -> title
            String field = path.substring(path.lastIndexOf('.') + 1);
            fields.putIfAbsent(field, violation.getMessage());
        }
        log.warn("参数约束失败 [{} {}] {}", httpServletRequest.getMethod(), httpServletRequest.getRequestURI(), fields);
        return ResponseEntity.badRequest()
                .body(Result.fail(ErrorCode.PARAM_INVALID, ErrorCode.PARAM_INVALID.getMessage(), fields));
    }

    /**
     * Spring 6.1+ 内联约束校验失败（如方法参数上直接写 {@code @RequestParam @NotBlank String q}）。
     * 与 {@link ConstraintViolationException} 是两条不同路径，需分别处理。
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Result<Map<String, String>>> handleMethodValidation(HandlerMethodValidationException ex,
                                                                              HttpServletRequest httpServletRequest) {
        Map<String, String> fields = new HashMap<>();
        ex.getParameterValidationResults().forEach(result -> {
            String field = result.getMethodParameter().getParameterName();
            result.getResolvableErrors().forEach(error ->
                    fields.putIfAbsent(field == null ? "param" : field, error.getDefaultMessage()));
        });
        log.warn("参数校验失败 [{} {}] {}", httpServletRequest.getMethod(), httpServletRequest.getRequestURI(), fields);
        return ResponseEntity.badRequest()
                .body(Result.fail(ErrorCode.PARAM_INVALID, ErrorCode.PARAM_INVALID.getMessage(), fields));
    }

    /** 缺少必填请求参数 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Result<Void>> handleMissingParameter(MissingServletRequestParameterException ex,
                                                               HttpServletRequest httpServletRequest) {
        String message = "缺少必填参数: " + ex.getParameterName();
        log.warn("缺少参数 [{} {}] {}", httpServletRequest.getMethod(), httpServletRequest.getRequestURI(), ex.getParameterName());
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.PARAM_INVALID, message));
    }

    /** 参数类型不匹配，如路径变量期望数字却传入字符串 */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Result<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                           HttpServletRequest httpServletRequest) {
        String message = "参数格式不正确: " + ex.getName();
        log.warn("参数类型不匹配 [{} {}] {}", httpServletRequest.getMethod(), httpServletRequest.getRequestURI(), ex.getName());
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.PARAM_INVALID, message));
    }

    /** 请求体无法解析（JSON 格式错误、字段类型不对等） */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleNotReadable(HttpMessageNotReadableException ex,
                                                          HttpServletRequest httpServletRequest) {
        log.warn("请求体解析失败 [{} {}]: {}", httpServletRequest.getMethod(), httpServletRequest.getRequestURI(), ex.getMessage());
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.PARAM_INVALID, "请求体格式不正确"));
    }

    /** 文件超过上传大小限制（application.yml 中 multipart 配置） */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Void>> handleMaxUploadSize(MaxUploadSizeExceededException ex,
                                                            HttpServletRequest httpServletRequest) {
        log.warn("上传文件过大 [{} {}]", httpServletRequest.getMethod(), httpServletRequest.getRequestURI());
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.PARAM_INVALID, "文件大小超出限制"));
    }

    /** 请求方法不支持，如对只读接口发起 POST */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
                                                                 HttpServletRequest httpServletRequest) {
        log.warn("请求方法不支持 [{} {}]: {}", httpServletRequest.getMethod(), httpServletRequest.getRequestURI(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(Result.fail(40001, "请求方法不支持: " + ex.getMethod()));
    }

    /** 接口不存在（Spring 6.1 起静态资源未命中走此异常） */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<Result<Void>> handleNotFound(Exception ex, HttpServletRequest httpServletRequest) {
        log.warn("接口不存在 [{} {}]", httpServletRequest.getMethod(), httpServletRequest.getRequestURI());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Result.fail(ErrorCode.NOT_FOUND));
    }

    /** Spring Security 拒绝访问（需在 Security 过滤链中放行异常，才能到达此处） */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Result<Void>> handleAccessDenied(AccessDeniedException ex, HttpServletRequest httpServletRequest) {
        log.warn("拒绝访问 [{} {}]: {}", httpServletRequest.getMethod(), httpServletRequest.getRequestURI(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Result.fail(ErrorCode.FORBIDDEN));
    }

    /** 兜底：未预期异常。对外不暴露内部细节，完整堆栈记日志 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleUnexpected(Exception ex, HttpServletRequest httpServletRequest) {
        log.error("未处理异常 [{} {}]", httpServletRequest.getMethod(), httpServletRequest.getRequestURI(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Result.fail(ErrorCode.INTERNAL_ERROR));
    }
}
