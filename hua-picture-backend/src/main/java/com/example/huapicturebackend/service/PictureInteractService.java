package com.example.huapicturebackend.service;

import com.example.huapicturebackend.model.entity.PictureInteract;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

/**
 * 图片互动(点赞 / 收藏)服务
 */
public interface PictureInteractService {

    /**
     * 切换点赞 / 收藏状态(幂等:已存在则取消,不存在则新增)
     *
     * @param pictureId 图片 id
     * @param type      互动类型(1-点赞 2-收藏)
     * @param userId    当前登录用户 id
     * @return 切换后的状态与总数
     */
    InteractiveState toggle(long pictureId, int type, long userId);

    /**
     * 统计单张图片某类互动数量
     */
    long countByPicture(long pictureId, int type);

    /**
     * 批量统计多张图片某类互动数量(图片 id -> 数量,没有记录的图片不在 map 中)
     */
    Map<Long, Long> countByPictures(Collection<Long> pictureIds, int type);

    /**
     * 查询当前用户在给定图片集合中已互动(点赞/收藏)的图片 id
     */
    Set<Long> listInteractedPictureIds(long userId, int type, Collection<Long> pictureIds);

    /**
     * 分页查询某用户的互动记录(如收藏列表,按互动时间倒序)
     */
    com.baomidou.mybatisplus.extension.plugins.pagination.Page<PictureInteract> pageByUser(
            long userId, int type, long pageNum, long pageSize);

    /**
     * 删除图片的全部互动记录(图片彻底删除时调用)
     */
    void deleteByPictureIds(Collection<Long> pictureIds);

    /**
     * 互动切换结果
     */
    record InteractiveState(boolean active, long count) {
    }
}
