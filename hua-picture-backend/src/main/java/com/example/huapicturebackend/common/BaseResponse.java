package com.example.huapicturebackend.common;

import com.example.huapicturebackend.exception.ErrorCode;

import lombok.Data;
/**
 * 基础响应
 */

@Data
public class BaseResponse<T> {

    /**
     * 数据
     */
    private T data;
    /**
     * 错误信息
     */
    private String message;
    /**
     * 错误码
     */
    private int code;


    public BaseResponse(int code, T data, String message) {
        this.data = data;
        this.message = message;
        this.code = code;
    }

    public BaseResponse(int code, T data) {
        this(code, data, "");
    }

    public BaseResponse(ErrorCode errorCode) {
        this(errorCode.getCode(), null, errorCode.getMessage());
    }
}
