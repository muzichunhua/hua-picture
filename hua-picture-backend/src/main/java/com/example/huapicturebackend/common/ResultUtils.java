package com.example.huapicturebackend.common;

import com.example.huapicturebackend.exception.ErrorCode;

public class ResultUtils {
    /**
     * 成功响应
     *
     * @param data 数据
     * @return 基础响应
     */
    public static <T> BaseResponse<T> success(T data) {
        return new BaseResponse<>(0, data,"ok");
    }
    /**
     * 失败响应
     *
     * @param errorCode 错误码
     * @return 基础响应
     */
    public static BaseResponse<?> fail(ErrorCode errorCode) {
        return new BaseResponse<>(errorCode);
    }
    /**
     * 失败响应
     *
     * @param errorCode 错误码
     * @param message   错误信息
     * @return 基础响应
     */
    public static BaseResponse<?> fail(ErrorCode errorCode, String message) {
        return new BaseResponse<>(errorCode.getCode(), null, message);
    }
    /**
     * 失败响应
     *
     * @param code 错误码
     * @param message   错误信息
     * @return 基础响应
     */
    public static BaseResponse<?> fail(int code, String message) {
        return new BaseResponse<>(code, null, message);
    }
}
