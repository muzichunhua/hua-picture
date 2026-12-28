package com.example.huapicturebackend.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.manager.FileManager;
import com.example.huapicturebackend.manager.auth.SpaceUserAuthManager;
import com.example.huapicturebackend.manager.auth.model.SpaceUserPermissionConstant;
import com.example.huapicturebackend.mapper.PictureMapper;
import com.example.huapicturebackend.model.dto.picture.PictureQueryRequest;
import com.example.huapicturebackend.model.dto.picture.PictureReviewRequest;
import com.example.huapicturebackend.model.dto.picture.PictureUploadRequest;
import com.example.huapicturebackend.model.dto.picture.UploadPictureResult;
import com.example.huapicturebackend.manager.auth.StpKit;
import com.example.huapicturebackend.model.entity.Picture;
import com.example.huapicturebackend.model.entity.PictureInteract;
import com.example.huapicturebackend.model.entity.Space;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.enums.PictureReviewStatusEnum;
import com.example.huapicturebackend.model.vo.PictureVO;
import com.example.huapicturebackend.model.vo.UserVO;
import com.example.huapicturebackend.service.CategoryService;
import com.example.huapicturebackend.service.PictureInteractService;
import com.example.huapicturebackend.service.PictureService;
import com.example.huapicturebackend.service.SpaceService;
import com.example.huapicturebackend.service.TagService;
import com.example.huapicturebackend.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
* @author TR
* @description 针对表【picture(图片)】的数据库操作Service实现
* @createDate 2026-10-27 15:05:19
*/
@Service
@Slf4j
public class PictureServiceImpl extends ServiceImpl<PictureMapper, Picture>
    implements PictureService {

    /**
     * 允许排序的字段白名单,防止 sortField 直接拼接进 SQL 造成注入
     */
    private static final List<String> ALLOWED_SORT_FIELDS = Arrays.asList(
            "id", "url", "name", "introduction", "category", "tags",
            "picSize", "picWidth", "picHeight", "picScale", "picFormat",
            "userId", "spaceId", "createTime", "editTime", "reviewStatus", "reviewMessage", "reviewerId", "reviewTime");

    /**
     * 每个用户累计可上传的图片总大小上限:300MB(管理员不受此限制)
     * <p>
     * 口径:该用户名下所有图片(含公共图库、私有空间、团队空间、回收站中的逻辑删除图片)的 picSize 之和,
     * 物理删除(彻底删除/空间删除/过期清理)后才释放。
     * 这是后端兜底限制,不在前端展示,避免用户感知到"隐形限制"。
     */
    private static final long USER_UPLOAD_MAX_SIZE = 300L * 1024 * 1024;

    /** 单张图片最多可选的标签数量 */
    private static final int MAX_TAG_COUNT = 10;

    /** 单个分类 / 标签名称最大长度,与表字段 varchar(64) 对齐 */
    private static final int MAX_TAXONOMY_NAME_LENGTH = 64;

    @Resource
    private FileManager fileManager;

    @Resource
    private UserService userService;

    @Resource
    private SpaceService spaceService;

    @Resource
    private SpaceUserAuthManager spaceUserAuthManager;

    @Resource
    private CategoryService categoryService;

    @Resource
    private TagService tagService;

    @Resource
    private TransactionTemplate transactionTemplate;

    @Resource
    private PictureInteractService pictureInteractService;

    /** 批量操作单次最多处理的图片数量 */
    private static final int MAX_BATCH_SIZE = 200;

    @Override
    public PictureVO uploadPicture(MultipartFile multipartFile, PictureUploadRequest pictureUploadRequest, User loginUser) {
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        // 校验空间是否存在(权限校验已由 Controller 层服务端查库完成)
        Long spaceId = null;
        if (pictureUploadRequest != null) {
            spaceId = pictureUploadRequest.getSpaceId();
        }
        // 用于判断是新增还是更新图片
        Long pictureId = null;
        if (pictureUploadRequest != null) {
            pictureId = pictureUploadRequest.getId();
        }
        // 如果是更新图片,先校验图片存在性与操作权限(换图本质是编辑已有图片),
        // 权限校验要先于空间校验,避免越权者通过返回信息探测空间是否存在
        Picture oldPicture = null;
        if (pictureId != null) {
            oldPicture = this.getById(pictureId);
            ThrowUtils.throwIf(oldPicture == null, ErrorCode.NOT_FOUND_ERROR, "图片不存在");
            // 必须对原图有 picture:edit 权限(公共图库仅本人/管理员;空间图片按成员角色)
            this.checkPicturePermission(oldPicture, loginUser, SpaceUserPermissionConstant.PICTURE_EDIT);
            // 校验空间是否一致
            // 没传 spaceId,则复用原有图片的 spaceId(这样也兼容了公共图库)
            if (spaceId == null) {
                if (oldPicture.getSpaceId() != null) {
                    spaceId = oldPicture.getSpaceId();
                }
            } else {
                // 传了 spaceId,必须和原图片的空间 id 一致
                if (ObjUtil.notEqual(spaceId, oldPicture.getSpaceId())) {
                    throw new BusinessException(ErrorCode.PARAMS_ERROR, "空间 id 不一致");
                }
            }
        }
        if (spaceId != null) {
            Space space = spaceService.getById(spaceId);
            ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
            // 空间上传/换图要求拥有 picture:upload 权限
            List<String> permissionList = spaceUserAuthManager.getPermissionList(space, loginUser);
            if (!permissionList.contains(SpaceUserPermissionConstant.PICTURE_UPLOAD)) {
                throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权向该空间上传图片");
            }
            // 仅新增到空间时校验额度;换图沿用原图额度,不重复占用
            if (pictureId == null) {
                if (space.getTotalCount() >= space.getMaxCount()) {
                    throw new BusinessException(ErrorCode.OPERATION_ERROR, "空间条数不足");
                }
                if (space.getTotalSize() >= space.getMaxSize()) {
                    throw new BusinessException(ErrorCode.OPERATION_ERROR, "空间大小不足");
                }
            }
        }

        // 上传图片,得到信息
        // 按照空间划分目录:空间图片存 space/{spaceId},公共图库按用户 id 划分
        String uploadPathPrefix;
        if (spaceId == null) {
            uploadPathPrefix = String.format("public/%s", loginUser.getId());
        } else {
            uploadPathPrefix = String.format("space/%s", spaceId);
        }
        // 个人累计上传额度校验(300MB)与单张大小校验(普通用户 20MB,管理员 50MB):
        // 管理员两项都不受限
        // 先做便宜的大小/额度预检,避免大文件白白传到 COS
        boolean isAdmin = userService.isAdmin(loginUser);
        long currentUserTotalSize = isAdmin ? 0L : this.getUserUploadTotalSize(loginUser.getId());
        long oldPicSizeForQuota = oldPicture != null && oldPicture.getPicSize() != null
                ? oldPicture.getPicSize() : 0L;
        long newFileSize = multipartFile == null ? 0L : multipartFile.getSize();
        long maxSingleFileSize = isAdmin ? 50L * 1024 * 1024 : 20L * 1024 * 1024;
        ThrowUtils.throwIf(newFileSize > maxSingleFileSize,
                ErrorCode.PARAMS_ERROR,
                isAdmin ? "单张图片大小不能超过 50MB" : "单张图片大小不能超过 20MB");
        ThrowUtils.throwIf(!isAdmin && currentUserTotalSize - oldPicSizeForQuota + newFileSize > USER_UPLOAD_MAX_SIZE,
                ErrorCode.OPERATION_ERROR, "个人累计上传空间不足");
        UploadPictureResult uploadPictureResult = fileManager.uploadPicture(multipartFile, uploadPathPrefix, isAdmin);
        // 构造要入库的图片信息
        Picture picture = new Picture();
        picture.setSpaceId(spaceId);
        picture.setUrl(uploadPictureResult.getUrl());
        // 名称:上传时填了就用填的,否则默认取文件名
        String name = pictureUploadRequest != null && StrUtil.isNotBlank(pictureUploadRequest.getName())
                ? pictureUploadRequest.getName()
                : uploadPictureResult.getPicName();
        picture.setName(name);
        picture.setPicSize(uploadPictureResult.getPicSize());
        picture.setPicWidth(uploadPictureResult.getPicWidth());
        picture.setPicHeight(uploadPictureResult.getPicHeight());
        picture.setPicScale(uploadPictureResult.getPicScale());
        picture.setPicFormat(uploadPictureResult.getPicFormat());
        picture.setUserId(loginUser.getId());
        // 上传时一并填写的元信息:仅在非空时赋值,重传(更新)时留空则保持原值
        if (pictureUploadRequest != null) {
            if (StrUtil.isNotBlank(pictureUploadRequest.getIntroduction())) {
                picture.setIntroduction(pictureUploadRequest.getIntroduction());
            }
            if (StrUtil.isNotBlank(pictureUploadRequest.getCategory())) {
                // 分类必须来自管理员配置的分类列表
                validCategory(pictureUploadRequest.getCategory());
                picture.setCategory(pictureUploadRequest.getCategory().trim());
            }
            if (CollUtil.isNotEmpty(pictureUploadRequest.getTags())) {
                // 标签必须来自管理员配置的标签列表
                validTags(pictureUploadRequest.getTags());
                picture.setTags(JSONUtil.toJsonStr(pictureUploadRequest.getTags()));
            }
        }
        // 如果 pictureId 不为空,表示更新,否则是新增
        if (pictureId != null) {
            // 如果是更新,需要补充 id 和编辑时间
            picture.setId(pictureId);
            picture.setEditTime(new Date());
        }
        // 用上传后的真实大小(压缩后的 picSize)做最终额度校验(管理员不受限):
        // 预检用的是原始文件大小,这里用落库后的 picSize 兜底,避免大图预检通过、实际入库超限
        long finalPicSizeForQuota = picture.getPicSize() == null ? 0L : picture.getPicSize();
        long newUserTotalSize = currentUserTotalSize - oldPicSizeForQuota + finalPicSizeForQuota;
        ThrowUtils.throwIf(!isAdmin && newUserTotalSize > USER_UPLOAD_MAX_SIZE,
                ErrorCode.OPERATION_ERROR, "个人累计上传空间不足");
        // 填充审核参数
        fillReviewParams(picture, loginUser);
        // 开启事务,保存图片 + 更新空间额度
        Long finalSpaceId = spaceId;
        Long finalPictureId = pictureId;
        Long finalOldSpaceId = oldPicture != null ? oldPicture.getSpaceId() : null;
        Long finalOldPicSize = oldPicture != null ? oldPicture.getPicSize() : null;
        Space finalSpace = finalSpaceId == null ? null : spaceService.getById(finalSpaceId);
        Long finalMaxCount = finalSpace == null ? null : finalSpace.getMaxCount();
        Long finalMaxSize = finalSpace == null ? null : finalSpace.getMaxSize();
        transactionTemplate.execute(status -> {
            // 保存或更新图片
            boolean result = this.saveOrUpdate(picture);
            ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "图片上传失败");
            if (finalSpaceId != null) {
                // 换图(更新)且旧图属于空间时,先释放旧额度
                if (finalPictureId != null && finalOldSpaceId != null) {
                    boolean release = spaceService.lambdaUpdate()
                            .eq(Space::getId, finalOldSpaceId)
                            .setSql("totalSize = totalSize - " + (finalOldPicSize != null ? finalOldPicSize : 0))
                            .setSql("totalCount = totalCount - 1")
                            .update();
                    ThrowUtils.throwIf(!release, ErrorCode.OPERATION_ERROR, "额度释放失败");
                }
                // 计入新额度:新增上传时把额度校验下推到 UPDATE 的 WHERE 条件,
                // 并发场景下由数据库行锁保证不会超卖
                boolean isNewUpload = finalPictureId == null;
                long picSize = picture.getPicSize() == null ? 0L : picture.getPicSize();
                boolean update = spaceService.lambdaUpdate()
                        .eq(Space::getId, finalSpaceId)
                        .lt(isNewUpload, Space::getTotalCount, finalMaxCount)
                        .le(isNewUpload, Space::getTotalSize, (finalMaxSize == null ? Long.MAX_VALUE : finalMaxSize) - picSize)
                        .setSql("totalSize = totalSize + " + picSize)
                        .setSql("totalCount = totalCount + 1")
                        .update();
                ThrowUtils.throwIf(!update, ErrorCode.OPERATION_ERROR, "空间额度不足或更新失败");
            }
            return picture;
        });
        // 换图成功后清理旧图的 COS 对象
        if (pictureId != null && oldPicture != null) {
            fileManager.deletePictureObject(oldPicture.getUrl());
        }
        return PictureVO.objToVo(picture);
    }

    /**
     * 获取用户累计已上传图片总大小(包含回收站中的逻辑删除图片,物理删除后才释放)
     */
    private long getUserUploadTotalSize(Long userId) {
        if (userId == null) {
            return 0L;
        }
        Long total = baseMapper.sumPictureSizeByUserId(userId);
        return total == null ? 0L : total;
    }

    /**
     * 删除图片(进入回收站)
     * <p>
     * 仅逻辑删除:COS 对象和空间额度均保留,支持 7 天内恢复;
     * 彻底删除/到期自动清理时才释放额度、清理 COS。
     *
     * @param pictureId 图片 id
     * @param loginUser 登录用户
     */
    @Override
    public void deletePicture(long pictureId, User loginUser) {
        ThrowUtils.throwIf(pictureId <= 0, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        // 判断是否存在
        Picture oldPicture = this.getById(pictureId);
        ThrowUtils.throwIf(oldPicture == null, ErrorCode.NOT_FOUND_ERROR);
        // 服务端权限校验: 公共图库仅本人或管理员可删除,空间图片按真实空间成员角色
        // (统一由服务端查库判定,不依赖请求体上下文)
        this.checkPictureDeletePermission(oldPicture, loginUser);
        // 逻辑删除,进入回收站(额度继续占用,恢复时无需重新校验)
        boolean result = this.removeById(pictureId);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
    }

    /**
     * 校验当前用户是否有权删除指定图片
     */
    private void checkPictureDeletePermission(Picture picture, User loginUser) {
        Long spaceId = picture.getSpaceId();
        if (spaceId == null) {
            if (!picture.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser)) {
                throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权操作该图片");
            }
            return;
        }
        Space space = spaceService.getById(spaceId);
        ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
        List<String> permissionList = spaceUserAuthManager.getPermissionList(space, loginUser);
        if (!permissionList.contains(SpaceUserPermissionConstant.PICTURE_DELETE)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权操作该空间图片");
        }
    }

    /**
     * 获取回收站图片列表(当前用户已删除的图片)
     *
     * @param loginUser 登录用户
     * @return 图片封装列表
     */
    @Override
    public List<PictureVO> getRecycleList(User loginUser) {
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        List<Picture> pictureList = baseMapper.listDeleted(loginUser.getId());
        if (CollUtil.isEmpty(pictureList)) {
            return Collections.emptyList();
        }
        return pictureList.stream().map(PictureVO::objToVo).collect(Collectors.toList());
    }

    /**
     * 恢复回收站图片(取消逻辑删除;所属空间已删除的图片不可恢复)
     *
     * @param pictureId 图片 id
     * @param loginUser 登录用户
     */
    @Override
    public void restorePicture(long pictureId, User loginUser) {
        ThrowUtils.throwIf(pictureId <= 0, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        // 查询回收站中的图片(逻辑删除的数据,getById 查不到)
        Picture picture = baseMapper.selectDeletedById(pictureId);
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR, "回收站中不存在该图片");
        // 仅本人或管理员可恢复
        if (!picture.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 所属空间已删除(级联清理)的图片不可恢复
        if (picture.getSpaceId() != null) {
            Space space = spaceService.getById(picture.getSpaceId());
            ThrowUtils.throwIf(space == null, ErrorCode.OPERATION_ERROR, "所属空间已删除,无法恢复,请彻底删除");
        }
        // 取消逻辑删除(额度在删除时一直占用,恢复无需变更)
        int result = baseMapper.restoreById(pictureId);
        ThrowUtils.throwIf(result <= 0, ErrorCode.OPERATION_ERROR, "恢复失败");
    }

    /**
     * 彻底删除图片(物理删除记录、释放空间额度、清理 COS 对象,不可恢复)
     *
     * @param pictureId 图片 id
     * @param loginUser 登录用户
     */
    @Override
    public void permanentDeletePicture(long pictureId, User loginUser) {
        ThrowUtils.throwIf(pictureId <= 0, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        // 查询回收站中的图片
        Picture picture = baseMapper.selectDeletedById(pictureId);
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR, "回收站中不存在该图片");
        // 仅本人或管理员可彻底删除
        if (!picture.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        // 物理删除 + 释放空间额度
        Long spaceId = picture.getSpaceId();
        Long picSize = picture.getPicSize();
        transactionTemplate.execute(status -> {
            int result = baseMapper.deletePhysicalById(pictureId);
            ThrowUtils.throwIf(result <= 0, ErrorCode.OPERATION_ERROR, "删除失败");
            // 空间仍存在时释放额度(空间已删除则无需处理)
            if (spaceId != null && spaceService.getById(spaceId) != null) {
                boolean update = spaceService.lambdaUpdate()
                        .eq(Space::getId, spaceId)
                        .setSql("totalSize = totalSize - " + (picSize != null ? picSize : 0))
                        .setSql("totalCount = totalCount - 1")
                        .update();
                ThrowUtils.throwIf(!update, ErrorCode.OPERATION_ERROR, "额度更新失败");
            }
            return true;
        });
        // 清理 COS 对象(物理删除,不可恢复)
        fileManager.deletePictureObject(picture.getUrl());
        // 清理互动记录(点赞/收藏)
        pictureInteractService.deleteByPictureIds(Collections.singletonList(pictureId));
    }

    /**
     * 清理回收站中删除超过保留期的图片(定时任务调用)
     */
    @Override
    public void cleanExpiredRecyclePictures() {
        // 保留 7 天,删除时间早于该时间的都会被清理
        Date expireTime = DateUtil.offsetDay(new Date(), -7);
        List<Picture> expiredList = baseMapper.listExpiredDeleted(expireTime);
        if (CollUtil.isEmpty(expiredList)) {
            return;
        }
        log.info("回收站定时清理:{} 张过期图片", expiredList.size());
        for (Picture picture : expiredList) {
            try {
                // 物理删除 + 释放空间额度(空间仍存在时)
                Long spaceId = picture.getSpaceId();
                Long picSize = picture.getPicSize();
                transactionTemplate.execute(status -> {
                    int result = baseMapper.deletePhysicalById(picture.getId());
                    ThrowUtils.throwIf(result <= 0, ErrorCode.OPERATION_ERROR, "删除失败");
                    if (spaceId != null && spaceService.getById(spaceId) != null) {
                        spaceService.lambdaUpdate()
                                .eq(Space::getId, spaceId)
                                .setSql("totalSize = totalSize - " + (picSize != null ? picSize : 0))
                                .setSql("totalCount = totalCount - 1")
                                .update();
                    }
                    return true;
                });
                // 清理 COS 对象
                fileManager.deletePictureObject(picture.getUrl());
                // 清理互动记录(点赞/收藏)
                pictureInteractService.deleteByPictureIds(Collections.singletonList(picture.getId()));
            } catch (Exception e) {
                // 单张失败不影响整体,下个周期继续尝试
                log.error("回收站清理图片失败, id = {}", picture.getId(), e);
            }
        }
    }

    @Override
    public void checkPicturePermission(Picture picture, User loginUser, String permission) {
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        Long spaceId = picture.getSpaceId();
        Space space = spaceId == null ? null : spaceService.getById(spaceId);
        if (spaceId != null && space == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "空间不存在");
        }
        if (spaceId == null) {
            // 公共图库: 仅图片本人或系统管理员可操作
            if (!picture.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser)) {
                throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权操作该图片");
            }
            return;
        }
        // 空间图片: 按真实空间权限列表判定
        List<String> permissionList = spaceUserAuthManager.getPermissionList(space, loginUser);
        if (!permissionList.contains(permission)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权操作该空间图片");
        }
    }

    @Override
    public Space checkPictureViewPermission(Picture picture, User loginUser) {
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        // 以数据库中的 picture.spaceId 为准,防止前端伪造空间归属
        Long spaceId = picture.getSpaceId();
        if (spaceId == null) {
            // 公共图库图片: 登录用户即可查看
            return null;
        }
        Space space = spaceService.getById(spaceId);
        ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
        spaceUserAuthManager.checkSpaceViewPermission(space, loginUser);
        return space;
    }

    @Override
    public PictureVO getPictureVO(Picture picture, HttpServletRequest request) {
        // 对象转封装类
        PictureVO pictureVO = PictureVO.objToVo(picture);
        // 关联查询用户信息(仅返回公开展示字段)
        Long userId = picture.getUserId();
        if (userId != null && userId > 0) {
            User user = userService.getById(userId);
            pictureVO.setUser(buildPublicUserVO(user));
        }
        // 填充点赞/收藏信息(单条查询)
        fillInteractInfo(Collections.singletonList(pictureVO));
        return pictureVO;
    }

    /**
     * 分页获取图片封装
     */
    @Override
    public Page<PictureVO> getPictureVOPage(Page<Picture> picturePage, HttpServletRequest request) {
        List<Picture> pictureList = picturePage.getRecords();
        Page<PictureVO> pictureVOPage = new Page<>(picturePage.getCurrent(), picturePage.getSize(), picturePage.getTotal());
        if (CollUtil.isEmpty(pictureList)) {
            return pictureVOPage;
        }
        // 对象列表 => 封装对象列表
        List<PictureVO> pictureVOList = pictureList.stream()
                .map(PictureVO::objToVo)
                .collect(Collectors.toList());
        // 1. 关联查询用户信息(仅返回公开展示字段,避免暴露账号、角色等敏感信息)
        Set<Long> userIdSet = pictureList.stream()
                .map(Picture::getUserId)
                .collect(Collectors.toSet());
        Map<Long, List<User>> userIdUserListMap = userService.listByIds(userIdSet).stream()
                .collect(Collectors.groupingBy(User::getId));
        // 2. 填充信息
        pictureVOList.forEach(pictureVO -> {
            Long userId = pictureVO.getUserId();
            User user = null;
            if (userIdUserListMap.containsKey(userId)) {
                user = userIdUserListMap.get(userId).get(0);
            }
            pictureVO.setUser(buildPublicUserVO(user));
        });
        // 3. 批量填充点赞/收藏数及当前用户状态(避免 N+1 查询)
        fillInteractInfo(pictureVOList);
        pictureVOPage.setRecords(pictureVOList);
        return pictureVOPage;
    }

    /**
     * 批量填充图片互动信息(点赞数/收藏数/当前登录用户是否点赞、收藏)
     */
    @Override
    public void fillInteractInfo(List<PictureVO> pictureVOList) {
        if (CollUtil.isEmpty(pictureVOList)) {
            return;
        }
        List<Long> pictureIds = pictureVOList.stream()
                .map(PictureVO::getId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toList());
        if (CollUtil.isEmpty(pictureIds)) {
            return;
        }
        // 1. 批量统计点赞数 / 收藏数
        Map<Long, Long> likeCountMap = pictureInteractService.countByPictures(pictureIds, PictureInteract.TYPE_LIKE);
        Map<Long, Long> favoriteCountMap = pictureInteractService.countByPictures(pictureIds, PictureInteract.TYPE_FAVORITE);
        for (PictureVO vo : pictureVOList) {
            Long id = vo.getId();
            vo.setLikeCount(likeCountMap.getOrDefault(id, 0L));
            vo.setFavoriteCount(favoriteCountMap.getOrDefault(id, 0L));
        }
        // 2. 按当前登录用户填充已点赞 / 收藏状态
        fillUserInteractState(pictureVOList);
    }

    /**
     * 只填充当前用户的点赞/收藏状态(liked/favorited),不动数量
     */
    @Override
    public void fillUserInteractState(List<PictureVO> pictureVOList) {
        if (CollUtil.isEmpty(pictureVOList)) {
            return;
        }
        List<Long> pictureIds = pictureVOList.stream()
                .map(PictureVO::getId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toList());
        if (CollUtil.isEmpty(pictureIds)) {
            return;
        }
        Set<Long> likedIds = Collections.emptySet();
        Set<Long> favoritedIds = Collections.emptySet();
        Object loginId = StpKit.SPACE.getLoginIdDefaultNull();
        if (loginId != null) {
            try {
                long loginUserId = Long.parseLong(String.valueOf(loginId));
                likedIds = pictureInteractService.listInteractedPictureIds(loginUserId, PictureInteract.TYPE_LIKE, pictureIds);
                favoritedIds = pictureInteractService.listInteractedPictureIds(loginUserId, PictureInteract.TYPE_FAVORITE, pictureIds);
            } catch (NumberFormatException ignored) {
                // 登录标识异常按未登录处理
            }
        }
        for (PictureVO vo : pictureVOList) {
            Long id = vo.getId();
            vo.setLiked(likedIds.contains(id));
            vo.setFavorited(favoritedIds.contains(id));
        }
    }

    /**
     * 分页查询当前用户收藏的图片(按收藏时间倒序)
     */
    @Override
    public Page<PictureVO> listFavoritePicturePage(long pageNum, long pageSize, User loginUser) {
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        // 1. 查询收藏关系(按收藏时间倒序分页)
        Page<PictureInteract> interactPage = pictureInteractService.pageByUser(
                loginUser.getId(), PictureInteract.TYPE_FAVORITE, pageNum, pageSize);
        Page<PictureVO> result = new Page<>(pageNum, pageSize, interactPage.getTotal());
        List<Long> pictureIds = interactPage.getRecords().stream()
                .map(PictureInteract::getPictureId)
                .collect(Collectors.toList());
        if (CollUtil.isEmpty(pictureIds)) {
            result.setRecords(Collections.emptyList());
            return result;
        }
        // 2. 仅返回仍存在且当前用户可见的图片(公共图库已过审,或本人作品;空间图片需有查看权限)
        List<Picture> pictures = this.listByIds(pictureIds);
        Map<Long, Picture> pictureMap = pictures.stream().collect(Collectors.toMap(Picture::getId, p -> p));
        List<Picture> visiblePictures = new ArrayList<>();
        for (Long id : pictureIds) {
            Picture picture = pictureMap.get(id);
            if (picture == null) {
                continue;
            }
            if (!canViewPicture(picture, loginUser)) {
                continue;
            }
            visiblePictures.add(picture);
        }
        if (CollUtil.isEmpty(visiblePictures)) {
            result.setRecords(Collections.emptyList());
            return result;
        }
        // 3. 关联作者 + 互动信息
        Set<Long> userIdSet = visiblePictures.stream().map(Picture::getUserId).collect(Collectors.toSet());
        Map<Long, List<User>> userIdUserListMap = userService.listByIds(userIdSet).stream()
                .collect(Collectors.groupingBy(User::getId));
        List<PictureVO> voList = visiblePictures.stream().map(PictureVO::objToVo).collect(Collectors.toList());
        for (PictureVO vo : voList) {
            List<User> users = userIdUserListMap.get(vo.getUserId());
            vo.setUser(buildPublicUserVO(users == null || users.isEmpty() ? null : users.get(0)));
        }
        fillInteractInfo(voList);
        result.setRecords(voList);
        return result;
    }

    /**
     * 判断图片是否对当前用户可见(用于收藏列表等跨图库聚合场景)
     * 公共图库: 已过审 或 本人作品 或 管理员;空间图片: 校验空间查看权限
     */
    private boolean canViewPicture(Picture picture, User loginUser) {
        Long spaceId = picture.getSpaceId();
        if (spaceId == null) {
            if (userService.isAdmin(loginUser)) {
                return true;
            }
            if (picture.getUserId() != null && picture.getUserId().equals(loginUser.getId())) {
                return true;
            }
            return Integer.valueOf(PictureReviewStatusEnum.PASS.getValue()).equals(picture.getReviewStatus());
        }
        Space space = spaceService.getById(spaceId);
        if (space == null) {
            return false;
        }
        try {
            spaceUserAuthManager.checkSpaceViewPermission(space, loginUser);
            return true;
        } catch (BusinessException e) {
            return false;
        }
    }

    /**
     * 批量审核图片(仅管理员;已是目标状态的图片自动跳过)
     */
    @Override
    public int batchReviewPictures(List<Long> ids, Integer reviewStatus, String reviewMessage, User loginUser) {
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        ThrowUtils.throwIf(!userService.isAdmin(loginUser), ErrorCode.NO_AUTH_ERROR);
        ThrowUtils.throwIf(CollUtil.isEmpty(ids), ErrorCode.PARAMS_ERROR, "请选择要审核的图片");
        ThrowUtils.throwIf(ids.size() > MAX_BATCH_SIZE, ErrorCode.PARAMS_ERROR,
                "单次最多处理 " + MAX_BATCH_SIZE + " 张图片");
        PictureReviewStatusEnum statusEnum = PictureReviewStatusEnum.getEnumByValue(reviewStatus);
        ThrowUtils.throwIf(statusEnum == null || PictureReviewStatusEnum.REVIEWING.equals(statusEnum),
                ErrorCode.PARAMS_ERROR, "审核状态只能是通过或拒绝");
        String message = StrUtil.isBlank(reviewMessage) ? null : reviewMessage.trim();
        ThrowUtils.throwIf(message != null && message.length() > 512, ErrorCode.PARAMS_ERROR, "审核备注过长");
        List<Picture> pictures = this.listByIds(ids);
        ThrowUtils.throwIf(CollUtil.isEmpty(pictures), ErrorCode.NOT_FOUND_ERROR, "图片不存在");
        Date now = new Date();
        int updated = 0;
        for (Picture picture : pictures) {
            // 已是目标状态则跳过,统计实际变更数量
            if (reviewStatus.equals(picture.getReviewStatus())) {
                continue;
            }
            boolean result = this.lambdaUpdate()
                    .eq(Picture::getId, picture.getId())
                    .set(Picture::getReviewStatus, reviewStatus)
                    .set(Picture::getReviewMessage, message)
                    .set(Picture::getReviewerId, loginUser.getId())
                    .set(Picture::getReviewTime, now)
                    .update();
            if (result) {
                updated++;
            }
        }
        return updated;
    }

    /**
     * 批量修改图片分类 / 标签(仅管理员;字段为 null 表示不修改)
     */
    @Override
    public int batchEditPictures(List<Long> ids, String category, List<String> tags, User loginUser) {
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        ThrowUtils.throwIf(!userService.isAdmin(loginUser), ErrorCode.NO_AUTH_ERROR);
        ThrowUtils.throwIf(CollUtil.isEmpty(ids), ErrorCode.PARAMS_ERROR, "请选择要修改的图片");
        ThrowUtils.throwIf(ids.size() > MAX_BATCH_SIZE, ErrorCode.PARAMS_ERROR,
                "单次最多处理 " + MAX_BATCH_SIZE + " 张图片");
        ThrowUtils.throwIf(category == null && tags == null, ErrorCode.PARAMS_ERROR, "请至少指定要修改的字段");
        // 分类为空字符串表示清空分类;非空时必须来自管理员配置的分类列表
        if (category != null && StrUtil.isNotBlank(category)) {
            validCategory(category);
        }
        if (tags != null && !tags.isEmpty()) {
            validTags(tags);
        }
        List<Picture> pictures = this.listByIds(ids);
        ThrowUtils.throwIf(CollUtil.isEmpty(pictures), ErrorCode.NOT_FOUND_ERROR, "图片不存在");
        String categoryToSet = category == null ? null : (StrUtil.isBlank(category) ? null : category.trim());
        String tagsToSet = tags == null ? null : (tags.isEmpty() ? null : JSONUtil.toJsonStr(tags));
        int updated = 0;
        for (Picture picture : pictures) {
            boolean result = this.lambdaUpdate()
                    .eq(Picture::getId, picture.getId())
                    .set(category != null, Picture::getCategory, categoryToSet)
                    .set(tags != null, Picture::getTags, tagsToSet)
                    .set(Picture::getEditTime, new Date())
                    .update();
            if (result) {
                updated++;
            }
        }
        return updated;
    }

    /**
     * 构造图片作者的公开信息(只包含头像、昵称等展示字段,不包含账号、角色等)
     */
    private UserVO buildPublicUserVO(User user) {
        if (user == null) {
            return null;
        }
        UserVO userVO = new UserVO();
        userVO.setId(user.getId());
        userVO.setUserName(user.getUserName());
        userVO.setUserAvatar(user.getUserAvatar());
        userVO.setUserProfile(user.getUserProfile());
        return userVO;
    }

    @Override
    public void validPicture(Picture picture) {
        ThrowUtils.throwIf(picture == null, ErrorCode.PARAMS_ERROR);
        // 从对象中取值
        Long id = picture.getId();
        String url = picture.getUrl();
        String introduction = picture.getIntroduction();
        String category = picture.getCategory();
        String tagsJson = picture.getTags();
        // 修改数据时,id 不能为空,有参数则校验
        ThrowUtils.throwIf(ObjUtil.isNull(id), ErrorCode.PARAMS_ERROR, "id 不能为空");
        if (StrUtil.isNotBlank(url)) {
            ThrowUtils.throwIf(url.length() > 1024, ErrorCode.PARAMS_ERROR, "url 过长");
        }
        if (StrUtil.isNotBlank(introduction)) {
            ThrowUtils.throwIf(introduction.length() > 800, ErrorCode.PARAMS_ERROR, "简介过长");
        }
        // 分类必须来自管理员配置的分类列表
        if (StrUtil.isNotBlank(category)) {
            validCategory(category);
        }
        // 标签必须来自管理员配置的标签列表
        if (StrUtil.isNotBlank(tagsJson) && !"null".equals(tagsJson.trim())) {
            List<String> tags;
            try {
                tags = JSONUtil.toList(tagsJson, String.class);
            } catch (Exception e) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "标签格式错误");
            }
            if (CollUtil.isNotEmpty(tags)) {
                validTags(tags);
            }
        }
    }

    /**
     * 校验分类:必须存在于管理员配置的分类表中
     */
    private void validCategory(String category) {
        String name = category == null ? "" : category.trim();
        ThrowUtils.throwIf(StrUtil.isBlank(name), ErrorCode.PARAMS_ERROR, "分类名称不能为空");
        ThrowUtils.throwIf(name.length() > MAX_TAXONOMY_NAME_LENGTH, ErrorCode.PARAMS_ERROR, "分类名称过长");
        boolean exists = categoryService.listNames().contains(name);
        ThrowUtils.throwIf(!exists, ErrorCode.PARAMS_ERROR, "分类「" + name + "」不存在,请从已配置的分类中选择");
    }

    /**
     * 校验标签:数量不超过上限,且每个标签都必须存在于管理员配置的标签表中
     */
    private void validTags(List<String> tags) {
        ThrowUtils.throwIf(tags.size() > MAX_TAG_COUNT, ErrorCode.PARAMS_ERROR,
                "最多只能选择 " + MAX_TAG_COUNT + " 个标签");
        List<String> allowedTags = tagService.listNames();
        for (String tag : tags) {
            String name = tag == null ? "" : tag.trim();
            ThrowUtils.throwIf(StrUtil.isBlank(name), ErrorCode.PARAMS_ERROR, "标签名称不能为空");
            ThrowUtils.throwIf(name.length() > MAX_TAXONOMY_NAME_LENGTH, ErrorCode.PARAMS_ERROR, "标签名称过长");
            ThrowUtils.throwIf(!allowedTags.contains(name), ErrorCode.PARAMS_ERROR,
                    "标签「" + name + "」不存在,请从已配置的标签中选择");
        }
    }
    @Override
    public QueryWrapper<Picture> getQueryWrapper(PictureQueryRequest pictureQueryRequest) {
        QueryWrapper<Picture> queryWrapper = new QueryWrapper<>();
        if (pictureQueryRequest == null) {
            return queryWrapper;
        }
        // 从对象中取值
        Long id = pictureQueryRequest.getId();
        String name = pictureQueryRequest.getName();
        String introduction = pictureQueryRequest.getIntroduction();
        String category = pictureQueryRequest.getCategory();
        List<String> tags = pictureQueryRequest.getTags();
        Long picSize = pictureQueryRequest.getPicSize();
        Integer picWidth = pictureQueryRequest.getPicWidth();
        Integer picHeight = pictureQueryRequest.getPicHeight();
        Double picScale = pictureQueryRequest.getPicScale();
        String picFormat = pictureQueryRequest.getPicFormat();
        String searchText = pictureQueryRequest.getSearchText();
        Long userId = pictureQueryRequest.getUserId();
        Long spaceId = pictureQueryRequest.getSpaceId();
        boolean nullSpaceId = pictureQueryRequest.isNullSpaceId();
        String sortField = pictureQueryRequest.getSortField();
        String sortOrder = pictureQueryRequest.getSortOrder();
        Integer reviewStatus = pictureQueryRequest.getReviewStatus();
        String reviewMessage = pictureQueryRequest.getReviewMessage();
        Long reviewerId = pictureQueryRequest.getReviewerId();

        // 综合搜索:搜索词同时匹配名称、简介、分类与发布者
        if (StrUtil.isNotBlank(searchText)) {
            String keyword = searchText.trim();
            // 发布者匹配:先在 user 表里按昵称/账号捞出用户 id
            // 上限 200 个,避免模糊词匹配到海量用户后拼出超长 in 列表
            List<Long> matchedUserIds = userService.list(new QueryWrapper<User>()
                            .select("id")
                            .and(qw -> qw.like("userName", escapeLike(keyword)).or().like("userAccount", escapeLike(keyword)))
                            .last("limit 200"))
                    .stream()
                    .map(User::getId)
                    .collect(Collectors.toList());
            // ngram 全文索引按 2-gram 切词,单字无法命中,退回 LIKE
            String booleanKeyword = toBooleanKeyword(keyword);
            boolean useFullText = booleanKeyword != null;
            queryWrapper.and(qw -> {
                if (useFullText) {
                    if (CollUtil.isEmpty(matchedUserIds)) {
                        // MATCH ... AGAINST 走倒排索引,不再全表扫描
                        // 列顺序必须与 ft_picture_search 索引一致
                        qw.apply("MATCH(name, introduction, category) AGAINST ({0} IN BOOLEAN MODE)",
                                booleanKeyword);
                    } else {
                        // 全文命中 与 发布者命中 用 UNION 子查询合并成 id 集合。
                        // 直接写成 MATCH(...) OR userId IN (...) 时 MySQL 会放弃全文索引
                        // (实测回退到 idx_reviewStatus 做过滤);
                        // 外层再套一层派生表,避免 IN 子查询被优化成逐行相关子查询。
                        String userIdList = matchedUserIds.stream()
                                .map(String::valueOf)
                                .collect(Collectors.joining(","));
                        qw.apply("id IN (SELECT id FROM ("
                                        + "SELECT id FROM picture WHERE isDelete = 0 AND MATCH(name, introduction, category) AGAINST ({0} IN BOOLEAN MODE)"
                                        + " UNION SELECT id FROM picture WHERE isDelete = 0 AND userId IN (" + userIdList + ")) t)",
                                booleanKeyword);
                    }
                } else {
                    String likeKeyword = escapeLike(keyword);
                    qw.like("name", likeKeyword)
                            .or()
                            .like("introduction", likeKeyword)
                            .or()
                            .like("category", likeKeyword);
                    if (CollUtil.isNotEmpty(matchedUserIds)) {
                        qw.or().in("userId", matchedUserIds);
                    }
                }
            });
        }
        queryWrapper.eq(ObjUtil.isNotEmpty(id), "id", id);
        queryWrapper.eq(ObjUtil.isNotEmpty(userId), "userId", userId);
        queryWrapper.eq(ObjUtil.isNotEmpty(spaceId), "spaceId", spaceId);
        queryWrapper.isNull(nullSpaceId, "spaceId");
        queryWrapper.like(StrUtil.isNotBlank(name), "name", name);
        queryWrapper.like(StrUtil.isNotBlank(introduction), "introduction", introduction);
        queryWrapper.like(StrUtil.isNotBlank(picFormat), "picFormat", picFormat);
        queryWrapper.eq(StrUtil.isNotBlank(category), "category", category);
        queryWrapper.eq(ObjUtil.isNotEmpty(picWidth), "picWidth", picWidth);
        queryWrapper.eq(ObjUtil.isNotEmpty(picHeight), "picHeight", picHeight);
        queryWrapper.eq(ObjUtil.isNotEmpty(picSize), "picSize", picSize);
        queryWrapper.eq(ObjUtil.isNotEmpty(picScale), "picScale", picScale);
        queryWrapper.eq(ObjUtil.isNotEmpty(reviewStatus), "reviewStatus", reviewStatus);
        queryWrapper.like(StrUtil.isNotBlank(reviewMessage), "reviewMessage", reviewMessage);
        queryWrapper.eq(ObjUtil.isNotEmpty(reviewerId), "reviewerId", reviewerId);


        // JSON数组查询(tags存JSON字符串,如 ["风景","治愈"])
        if (CollUtil.isNotEmpty(tags)) {
            for (String tag : tags) {
                // 转义 LIKE 通配符与引号,避免用户输入 % _ " 导致误匹配
                String escapedTag = escapeLike(tag).replace("\"", "\\\"");
                queryWrapper.like("tags", "\"" + escapedTag + "\"");
            }
        }
        // 排序:仅允许白名单字段参与排序,防止 SQL 注入
        if (StrUtil.isNotBlank(sortField)) {
            ThrowUtils.throwIf(!ALLOWED_SORT_FIELDS.contains(sortField),
                    ErrorCode.PARAMS_ERROR, "不支持的排序字段: " + sortField);
            // ascend 或未传时升序,descend 降序
            queryWrapper.orderBy(true, !"descend".equals(sortOrder), sortField);
        }
        return queryWrapper;
    }

    /**
     * 转义 LIKE 通配符,避免用户输入的 % 、_ 被当作通配符导致误匹配。
     * 反斜杠需最先替换(MySQL 默认以 \ 作为 LIKE 转义符)。
     */
    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    /**
     * 把用户输入转成 BOOLEAN MODE 的安全表达式。
     * <p>
     * BOOLEAN MODE 下 + - > < ( ) ~ * " @ 都有特殊含义,直接拼接会改变语义甚至报错,
     * 这里先全部剥离,只保留文字与空白;再用双引号包裹成短语,保证多词按顺序匹配。
     * <p>
     * 返回 null 表示无法使用全文索引(如只有一个字),调用方应退回 LIKE:
     * ngram_token_size 默认为 2,单字无法切成 token。
     *
     * @param keyword 已 trim 的原始搜索词
     * @return 可直接放入 AGAINST 的表达式,或 null
     */
    private static String toBooleanKeyword(String keyword) {
        String cleaned = keyword.replaceAll("[+\\-><()~*\"@]", " ").replaceAll("\\s+", " ").trim();
        if (cleaned.isEmpty() || cleaned.codePointCount(0, cleaned.length()) < 2) {
            return null;
        }
        // 双引号短语匹配:避免 ngram 把词切散后产生大量无关命中
        return "\"" + cleaned + "\"";
    }

    @Override
    public void doPictureReview(PictureReviewRequest pictureReviewRequest, User loginUser) {
        Long id = pictureReviewRequest.getId();
        Integer reviewStatus = pictureReviewRequest.getReviewStatus();
        PictureReviewStatusEnum reviewStatusEnum = PictureReviewStatusEnum.getEnumByValue(reviewStatus);
        if (id == null || reviewStatusEnum == null || PictureReviewStatusEnum.REVIEWING.equals(reviewStatusEnum)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // 判断是否存在
        Picture oldPicture = this.getById(id);
        ThrowUtils.throwIf(oldPicture == null, ErrorCode.NOT_FOUND_ERROR);
        // 已是该状态
        if (oldPicture.getReviewStatus().equals(reviewStatus)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请勿重复审核");
        }
        // 更新审核状态
        Picture updatePicture = new Picture();
        BeanUtils.copyProperties(pictureReviewRequest, updatePicture);
        updatePicture.setReviewerId(loginUser.getId());
        updatePicture.setReviewTime(new Date());
        boolean result = this.updateById(updatePicture);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
    }

    @Override
    public void fillReviewParams(Picture picture, User loginUser) {
        if (userService.isAdmin(loginUser)) {
            // 管理员自动过审
            picture.setReviewStatus(PictureReviewStatusEnum.PASS.getValue());
            picture.setReviewerId(loginUser.getId());
            picture.setReviewMessage("管理员自动过审");
            picture.setReviewTime(new Date());
        } else if (picture.getSpaceId() != null) {
            // 空间图片(私有/团队)不对外公开,无需管理员审核,自动通过
            picture.setReviewStatus(PictureReviewStatusEnum.PASS.getValue());
            picture.setReviewerId(loginUser.getId());
            picture.setReviewMessage("空间图片自动过审");
            picture.setReviewTime(new Date());
        } else {
            // 非管理员,公开图库需要审核
            picture.setReviewStatus(PictureReviewStatusEnum.REVIEWING.getValue());
        }
    }
}
