package com.example.huapicturebackend.model.enums;

import cn.hutool.core.util.ObjUtil;
import lombok.Getter;

/**
 * AI 处理状态
 */
@Getter
public enum PictureAiStatusEnum {

    PENDING(0, "待处理"),
    SUCCESS(1, "已生成建议"),
    FAILED(2, "生成失败"),
    ACCEPTED(3, "已采纳"),
    REJECTED(4, "已驳回");

    private final int value;

    private final String text;

    PictureAiStatusEnum(int value, String text) {
        this.value = value;
        this.text = text;
    }

    public static PictureAiStatusEnum getEnumByValue(Integer value) {
        if (ObjUtil.isNull(value)) {
            return null;
        }
        for (PictureAiStatusEnum e : values()) {
            if (e.value == value) {
                return e;
            }
        }
        return null;
    }
}
