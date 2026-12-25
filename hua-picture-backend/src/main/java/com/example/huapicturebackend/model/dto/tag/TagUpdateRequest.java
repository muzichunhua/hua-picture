package com.example.huapicturebackend.model.dto.tag;

import lombok.Data;

import java.io.Serializable;

/**
 * 修改标签请求(仅管理员)
 */
@Data
public class TagUpdateRequest implements Serializable {

    /**
     * id
     */
    private Long id;

    /**
     * 标签名称(改名时会同步更新已有图片)
     */
    private String name;

    /**
     * 排序值(越小越靠前)
     */
    private Integer sortOrder;

    private static final long serialVersionUID = 1L;
}
