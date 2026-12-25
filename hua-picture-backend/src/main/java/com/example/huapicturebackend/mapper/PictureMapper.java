package com.example.huapicturebackend.mapper;

import com.example.huapicturebackend.model.entity.Picture;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

/**
* @author TR
* @description 针对表【picture(图片)】的数据库操作Mapper
* @createDate 2026-10-27 15:05:19
* @Entity com.example.huapicturebackend.model.entity.Picture
*/
public interface PictureMapper extends BaseMapper<Picture> {

    /**
     * 查询回收站图片(逻辑删除的数据,MyBatis-Plus 查询自动过滤已删数据,这里用原生 SQL 绕过)
     *
     * @param userId 用户 id
     */
    List<Picture> listDeleted(@Param("userId") Long userId);

    /**
     * 根据 id 查询已删除(回收站)的图片
     *
     * @param id 图片 id
     */
    Picture selectDeletedById(@Param("id") Long id);

    /**
     * 查询回收站中删除时间早于 expireTime 的图片(定时彻底清理用)
     *
     * @param expireTime 过期时间(删除时间早于该时间的都会被清理)
     */
    List<Picture> listExpiredDeleted(@Param("expireTime") Date expireTime);

    /**
     * 恢复图片(取消逻辑删除)
     *
     * @param id 图片 id
     */
    int restoreById(@Param("id") Long id);

    /**
     * 物理删除图片(绕过逻辑删除,彻底删除时用)
     *
     * @param id 图片 id
     */
    int deletePhysicalById(@Param("id") Long id);

    /**
     * 批量物理删除图片(绕过逻辑删除,删除空间级联清理时用)
     *
     * @param ids 图片 id 列表
     */
    int deletePhysicalByIds(@Param("ids") List<Long> ids);

    /**
     * 统计某用户已上传图片的总大小(包含回收站中的逻辑删除图片,物理删除后才释放)
     *
     * @param userId 用户 id
     */
    Long sumPictureSizeByUserId(@Param("userId") Long userId);

    /**
     * 分类改名:同步更新所有图片(含回收站中的逻辑删除图片)的 category
     */
    int renameCategory(@Param("oldCategory") String oldCategory, @Param("newCategory") String newCategory);

    /**
     * 删除分类:把使用该分类的所有图片(含回收站)的 category 置空
     */
    int clearCategory(@Param("category") String category);

    /**
     * 按标签片段查询候选图片(含回收站中的逻辑删除图片),返回 id 与 tags
     */
    List<Picture> listByTagsLike(@Param("pattern") String pattern);

    /**
     * 更新图片的 tags JSON 字符串(绕过逻辑删除过滤,分类标签同步专用)
     */
    int updateTagsRaw(@Param("id") Long id, @Param("tags") String tags);
}
