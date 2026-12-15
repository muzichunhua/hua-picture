package com.example.huapicturebackend.model.enums;

import cn.hutool.core.util.ObjUtil;

public enum UserRoleEnum {
    /**
     * 普通用户
     */
    USER("普通用户", "user"),
    /**
     * 管理员
     */
    ADMIN("管理员", "admin");

    private final String text;

    private final String value;

    UserRoleEnum(String text, String value) {
        this.text = text;
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public String getText() {
        return text;
    }

    public static UserRoleEnum getEnumByValue(String value) {
        if (ObjUtil.isEmpty(value)) {
            return null;
        }
        for (UserRoleEnum role : UserRoleEnum.values()) {
            if (role.value.equals(value)) {
                return role;
            }
        }
        return null;
    }
}
