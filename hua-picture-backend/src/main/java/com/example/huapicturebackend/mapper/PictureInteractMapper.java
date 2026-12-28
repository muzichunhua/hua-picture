package com.example.huapicturebackend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.huapicturebackend.model.entity.PictureInteract;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;

/**
 * 图片互动(点赞/收藏)数据库操作 Mapper
 */
public interface PictureInteractMapper extends BaseMapper<PictureInteract> {

    /**
     * 物理删除某张图片的全部互动记录(图片被彻底删除时调用)
     */
    int deleteByPictureIds(@Param("pictureIds") Collection<Long> pictureIds);
}
