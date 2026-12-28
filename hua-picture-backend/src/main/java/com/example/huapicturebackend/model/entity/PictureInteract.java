package com.example.huapicturebackend.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 图片互动(点赞 / 收藏)
 *
 * @TableName picture_interact
 */
@TableName(value = "picture_interact")
@Data
public class PictureInteract implements Serializable {

    /**
     * 互动类型:点赞
     */
    public static final int TYPE_LIKE = 1;

    /**
     * 互动类型:收藏
     */
    public static final int TYPE_FAVORITE = 2;

    /**
     * id
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 图片 id
     */
    private Long pictureId;

    /**
     * 用户 id
     */
    private Long userId;

    /**
     * 互动类型:1-点赞 2-收藏
     */
    private Integer type;

    /**
     * 创建时间
     */
    private Date createTime;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}
