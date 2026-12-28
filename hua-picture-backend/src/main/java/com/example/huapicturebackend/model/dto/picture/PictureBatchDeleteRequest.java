package com.example.huapicturebackend.model.dto.picture;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量删除图片请求(仅管理员)
 */
@Data
public class PictureBatchDeleteRequest implements Serializable {

    /**
     * 图片 id 列表
     */
    private List<Long> ids;

    private static final long serialVersionUID = 1L;
}
