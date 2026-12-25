package com.example.huapicturebackend.model.dto.tag;

import lombok.Data;

import java.io.Serializable;

/**
 * 新增标签请求(仅管理员)
 */
@Data
public class TagAddRequest implements Serializable {

    /**
     * 标签名称
     */
    private String name;

    /**
     * 排序值(越小越靠前,不传则排到最后)
     */
    private Integer sortOrder;

    private static final long serialVersionUID = 1L;
}
