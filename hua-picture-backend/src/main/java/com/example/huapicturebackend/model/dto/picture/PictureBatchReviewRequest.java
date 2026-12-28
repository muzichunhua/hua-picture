package com.example.huapicturebackend.model.dto.picture;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量审核请求(仅管理员)
 */
@Data
public class PictureBatchReviewRequest implements Serializable {

    /**
     * 图片 id 列表
     */
    private List<Long> ids;

    /**
     * 审核状态:1-通过 2-拒绝
     */
    private Integer reviewStatus;

    /**
     * 审核备注(可选)
     */
    private String reviewMessage;

    private static final long serialVersionUID = 1L;
}
