package com.example.huapicturebackend.exception;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import com.example.huapicturebackend.common.ResultUtils;
import lombok.extern.slf4j.Slf4j;
import com.example.huapicturebackend.common.BaseResponse;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
@Slf4j
/**
 * 全局异常处理
 */
public class GlobalExceptionHandler {


    @ExceptionHandler(BusinessException.class)
    public BaseResponse<?> handleBusinessException(BusinessException e) {
        // 业务异常是预期内的(未登录、参数错误、无权限等),
        // 不打堆栈,只记一行,避免前端轮询未登录接口时把日志刷爆
        log.warn("BusinessException: code={}, message={}", e.getCode(), e.getMessage());
        return ResultUtils.fail(e.getCode(), e.getMessage());
    }

    /**
     * 请求参数缺失/类型不匹配/请求体不可解析: 属于客户端参数错误,返回 40000 而不是 50000
     */
    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class,
            IllegalArgumentException.class
    })
    public BaseResponse<?> handleBadRequestException(Exception e) {
        log.warn("BadRequest: {}", e.getMessage());
        return ResultUtils.fail(ErrorCode.PARAMS_ERROR.getCode(), ErrorCode.PARAMS_ERROR.getMessage());
    }

    /**
     * 上传文件超过 Spring 配置大小限制:返回友好提示而不是"系统错误"
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public BaseResponse<?> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException e) {
        log.warn("UploadSizeExceeded: {}", e.getMessage());
        return ResultUtils.fail(ErrorCode.PARAMS_ERROR.getCode(), "文件大小超出限制,请压缩后重试");
    }

    /**
     * Sa-Token 未登录异常
     */
    @ExceptionHandler(NotLoginException.class)
    public BaseResponse<?> handleNotLoginException(NotLoginException e) {
        log.warn("NotLoginException: {}", e.getMessage());
        return ResultUtils.fail(ErrorCode.NOT_LOGIN_ERROR.getCode(), "未登录或登录已过期");
    }

    /**
     * Sa-Token 无权限异常
     */
    @ExceptionHandler(NotPermissionException.class)
    public BaseResponse<?> handleNotPermissionException(NotPermissionException e) {
        log.warn("NotPermissionException: {}", e.getMessage());
        return ResultUtils.fail(ErrorCode.NO_AUTH_ERROR.getCode(), "无权限");
    }

    @ExceptionHandler(RuntimeException.class)
    public BaseResponse<?> handleRuntimeException(RuntimeException e) {
        // 未预期的异常,保留完整堆栈便于排查
        log.error("RuntimeException: {}", e.getMessage(), e);
        return ResultUtils.fail(ErrorCode.SYSTEM_ERROR.getCode(),"系统错误");
    }
}
