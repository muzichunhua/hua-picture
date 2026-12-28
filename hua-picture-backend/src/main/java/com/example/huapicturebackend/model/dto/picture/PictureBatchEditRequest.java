package com.example.huapicturebackend.model.dto.picture;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量修改图片分类/标签请求(仅管理员)
 */
@Data
public class PictureBatchEditRequest implements Serializable {

    /**
     * 图片 id 列表
     */
    private List<Long> ids;

    /**
     * 目标分类(为 null 表示不修改;空字符串表示清空分类)
     */
    private String category;

    /**
     * 目标标签(为 null 表示不修改;空列表表示清空标签)
     */
    private List<String> tags;

    private static final long serialVersionUID = 1L;
}
