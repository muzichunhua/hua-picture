package com.example.huapicturebackend.model.dto.category;

import lombok.Data;

import java.io.Serializable;

/**
 * 新增分类请求(仅管理员)
 */
@Data
public class CategoryAddRequest implements Serializable {

    /**
     * 分类名称
     */
    private String name;

    /**
     * 排序值(越小越靠前,不传则排到最后)
     */
    private Integer sortOrder;

    private static final long serialVersionUID = 1L;
}
