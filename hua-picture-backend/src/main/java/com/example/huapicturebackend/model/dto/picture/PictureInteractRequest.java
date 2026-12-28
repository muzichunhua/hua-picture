package com.example.huapicturebackend.model.dto.picture;

import lombok.Data;

import java.io.Serializable;

/**
 * 图片互动请求(点赞 / 收藏切换)
 */
@Data
public class PictureInteractRequest implements Serializable {

    /**
     * 图片 id
     */
    private Long pictureId;

    /**
     * 互动类型:1-点赞 2-收藏
     */
    private Integer type;

    private static final long serialVersionUID = 1L;
}
