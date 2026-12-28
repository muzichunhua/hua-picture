package com.example.huapicturebackend.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.huapicturebackend.model.dto.picture.PictureQueryRequest;
import com.example.huapicturebackend.model.dto.picture.PictureReviewRequest;
import com.example.huapicturebackend.model.dto.picture.PictureUploadRequest;
import com.example.huapicturebackend.model.entity.Picture;
import com.example.huapicturebackend.model.entity.Space;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.vo.PictureVO;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

/**
* @author TR
* @description 针对表【picture(图片)】的数据库操作Service
* @createDate 2026-10-27 15:05:19
*/
public interface PictureService extends IService<Picture> {

    /**
     * 上传图片
     *
     * @param multipartFile
     * @param pictureUploadRequest
     * @param loginUser
     * @return
     */
    PictureVO uploadPicture(MultipartFile multipartFile,
                            PictureUploadRequest pictureUploadRequest,
                            User loginUser);

    /**
     * 删除图片(进入回收站:逻辑删除,保留 COS 对象和空间额度,7 天后自动清理)
     *
     * @param pictureId 图片 id
     * @param loginUser 登录用户
     */
    void deletePicture(long pictureId, User loginUser);

    /**
     * 获取回收站图片列表(当前用户已删除的图片)
     *
     * @param loginUser 登录用户
     * @return 图片封装列表
     */
    List<PictureVO> getRecycleList(User loginUser);

    /**
     * 恢复回收站图片(取消逻辑删除;所属空间已删除的图片不可恢复)
     *
     * @param pictureId 图片 id
     * @param loginUser 登录用户
     */
    void restorePicture(long pictureId, User loginUser);

    /**
     * 彻底删除图片(物理删除记录、释放空间额度、清理 COS 对象,不可恢复)
     *
     * @param pictureId 图片 id
     * @param loginUser 登录用户
     */
    void permanentDeletePicture(long pictureId, User loginUser);

    /**
     * 清理回收站中删除超过保留期的图片(定时任务调用)
     */
    void cleanExpiredRecyclePictures();

    PictureVO getPictureVO(Picture picture, HttpServletRequest request);

    /**
     * 校验当前用户是否有权查看/下载指定图片
     * <p>
     * 公共图库图片(picture.spaceId 为空): 登录用户即可查看;
     * 空间图片: 以数据库中的 picture.spaceId 为准, 按所属空间校验查看权限。
     *
     * @param picture   图片
     * @param loginUser 登录用户
     * @return 图片所属空间(公共图库返回 null)
     */
    Space checkPictureViewPermission(Picture picture, User loginUser);

    /**
     * 服务端图片操作权限校验: 根据图片真实归属判定当前用户是否拥有指定权限
     * <p>
     * 公共图库图片: 仅图片本人或系统管理员可操作;
     * 空间图片: 按真实空间成员角色权限列表判定。
     *
     * @param picture    图片
     * @param loginUser  登录用户
     * @param permission 需要的权限(如 picture:edit / picture:delete)
     */
    void checkPicturePermission(Picture picture, User loginUser, String permission);

    Page<PictureVO> getPictureVOPage(Page<Picture> picturePage, HttpServletRequest request);

    void validPicture(Picture picture);

    QueryWrapper<Picture> getQueryWrapper(PictureQueryRequest pictureQueryRequest);

    /**
     * 图片审核
     *
     * @param pictureReviewRequest
     * @param loginUser
     */
    void doPictureReview(PictureReviewRequest pictureReviewRequest, User loginUser);

    void fillReviewParams(Picture picture, User loginUser);

    /**
     * 填充图片互动信息(点赞数/收藏数/当前用户是否点赞、收藏)
     *
     * @param pictureVOList 图片封装列表
     */
    void fillInteractInfo(List<PictureVO> pictureVOList);

    /**
     * 只填充当前用户的点赞/收藏状态(liked/favorited),不动数量;
     * 用于命中缓存的列表:缓存里的个人状态属于首次写入者,返回前必须按当前登录用户覆盖
     */
    void fillUserInteractState(List<PictureVO> pictureVOList);

    /**
     * 分页查询当前用户收藏的图片
     */
    Page<PictureVO> listFavoritePicturePage(long pageNum, long pageSize, User loginUser);

    /**
     * 批量审核图片(仅管理员;已是目标状态的图片自动跳过)
     *
     * @return 实际更新成功的数量
     */
    int batchReviewPictures(List<Long> ids, Integer reviewStatus, String reviewMessage, User loginUser);

    /**
     * 批量修改图片分类/标签(仅管理员;字段为 null 表示不修改)
     *
     * @return 实际更新的数量
     */
    int batchEditPictures(List<Long> ids, String category, List<String> tags, User loginUser);
}
