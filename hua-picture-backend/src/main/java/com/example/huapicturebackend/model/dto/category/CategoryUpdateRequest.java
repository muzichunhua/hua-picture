package com.example.huapicturebackend.model.dto.category;

import lombok.Data;

import java.io.Serializable;

/**
 * 修改分类请求(仅管理员)
 */
@Data
public class CategoryUpdateRequest implements Serializable {

    /**
     * id
     */
    private Long id;

    /**
     * 分类名称(改名时会同步更新已有图片)
     */
    private String name;

    /**
     * 排序值(越小越靠前)
     */
    private Integer sortOrder;

    private static final long serialVersionUID = 1L;
}
