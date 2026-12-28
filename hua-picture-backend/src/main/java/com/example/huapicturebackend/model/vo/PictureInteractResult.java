package com.example.huapicturebackend.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 图片互动结果(切换后的状态与当前总数)
 */
@Data
public class PictureInteractResult implements Serializable {

    /**
     * 当前用户是否已点赞/已收藏
     */
    private Boolean active;

    /**
     * 该图片当前的点赞/收藏总数
     */
    private Long count;

    private static final long serialVersionUID = 1L;
}
