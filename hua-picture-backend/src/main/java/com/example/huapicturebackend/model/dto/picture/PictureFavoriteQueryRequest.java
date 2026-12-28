package com.example.huapicturebackend.model.dto.picture;

import lombok.Data;

import java.io.Serializable;

/**
 * 收藏列表分页请求
 */
@Data
public class PictureFavoriteQueryRequest implements Serializable {

    /**
     * 页码
     */
    private Integer pageNum = 1;

    /**
     * 每页条数
     */
    private Integer pageSize = 12;

    private static final long serialVersionUID = 1L;
}
