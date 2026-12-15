package com.example.huapicturebackend.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.huapicturebackend.model.dto.picture.PictureQueryRequest;
import com.example.huapicturebackend.model.dto.picture.PictureReviewRequest;
import com.example.huapicturebackend.model.dto.picture.PictureUploadRequest;
import com.example.huapicturebackend.model.entity.Picture;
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
}
