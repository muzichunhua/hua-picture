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
import com.example.huapicturebackend.mapper.PictureMapper;
import com.example.huapicturebackend.model.dto.picture.PictureQueryRequest;
import com.example.huapicturebackend.model.dto.picture.PictureReviewRequest;
import com.example.huapicturebackend.model.dto.picture.PictureUploadRequest;
import com.example.huapicturebackend.model.dto.picture.UploadPictureResult;
import com.example.huapicturebackend.model.entity.Picture;
import com.example.huapicturebackend.model.entity.Space;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.enums.PictureReviewStatusEnum;
import com.example.huapicturebackend.model.vo.PictureVO;
import com.example.huapicturebackend.model.vo.UserVO;
import com.example.huapicturebackend.service.PictureService;
import com.example.huapicturebackend.service.PictureAiService;
import com.example.huapicturebackend.service.SpaceService;
import com.example.huapicturebackend.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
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

    @Resource
    private FileManager fileManager;

    @Resource
    private UserService userService;

    @Resource
    private SpaceService spaceService;

    @Resource
    private TransactionTemplate transactionTemplate;

    @Resource
    private PictureAiService pictureAiService;

    @Override
    public PictureVO uploadPicture(MultipartFile multipartFile, PictureUploadRequest pictureUploadRequest, User loginUser) {
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        // 校验空间是否存在(权限校验已由 @SaSpaceCheckPermission 注解完成)
        Long spaceId = null;
        if (pictureUploadRequest != null) {
            spaceId = pictureUploadRequest.getSpaceId();
        }
        if (spaceId != null) {
            Space space = spaceService.getById(spaceId);
            ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
            // 校验额度
            if (space.getTotalCount() >= space.getMaxCount()) {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "空间条数不足");
            }
            if (space.getTotalSize() >= space.getMaxSize()) {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "空间大小不足");
            }
        }
        // 用于判断是新增还是更新图片
        Long pictureId = null;
        if (pictureUploadRequest != null) {
            pictureId = pictureUploadRequest.getId();
        }
        // 如果是更新图片,需要校验图片是否存在(旧图信息留到换图成功后清理 COS 用)
        Picture oldPicture = null;
        if (pictureId != null) {
            oldPicture = this.getById(pictureId);
            ThrowUtils.throwIf(oldPicture == null, ErrorCode.NOT_FOUND_ERROR, "图片不存在");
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

        // 上传图片,得到信息
        // 按照空间划分目录:空间图片存 space/{spaceId},公共图库按用户 id 划分
        String uploadPathPrefix;
        if (spaceId == null) {
            uploadPathPrefix = String.format("public/%s", loginUser.getId());
        } else {
            uploadPathPrefix = String.format("space/%s", spaceId);
        }
        UploadPictureResult uploadPictureResult = fileManager.uploadPicture(multipartFile, uploadPathPrefix);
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
                picture.setCategory(pictureUploadRequest.getCategory());
            }
            if (CollUtil.isNotEmpty(pictureUploadRequest.getTags())) {
                picture.setTags(JSONUtil.toJsonStr(pictureUploadRequest.getTags()));
            }
        }
        // 如果 pictureId 不为空,表示更新,否则是新增
        if (pictureId != null) {
            // 如果是更新,需要补充 id 和编辑时间
            picture.setId(pictureId);
            picture.setEditTime(new Date());
        }
        // 填充审核参数
        fillReviewParams(picture, loginUser);
        // 开启事务,保存图片 + 更新空间额度
        Long finalSpaceId = spaceId;
        Long finalPictureId = pictureId;
        Long finalOldSpaceId = oldPicture != null ? oldPicture.getSpaceId() : null;
        Long finalOldPicSize = oldPicture != null ? oldPicture.getPicSize() : null;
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
                // 计入新额度
                boolean update = spaceService.lambdaUpdate()
                        .eq(Space::getId, finalSpaceId)
                        .setSql("totalSize = totalSize + " + picture.getPicSize())
                        .setSql("totalCount = totalCount + 1")
                        .update();
                ThrowUtils.throwIf(!update, ErrorCode.OPERATION_ERROR, "额度更新失败");
            }
            return picture;
        });
        // 换图成功后清理旧图的 COS 对象
        if (pictureId != null && oldPicture != null) {
            fileManager.deletePictureObject(oldPicture.getUrl());
        }
        // 触发 AI 打标(异步,失败绝不影响上传结果)
        triggerAiTagging(picture.getId());
        return PictureVO.objToVo(picture);
    }

    /**
     * 触发 AI 打标
     * <p>
     * 刻意用一个独立的私有方法 + try-catch 包住:AI 是增强能力,
     * 任何一个环节出错(配置缺失、服务不可用、额度耗尽)都不能让上传失败。
     */
    private void triggerAiTagging(Long pictureId) {
        try {
            pictureAiService.submitTagTask(pictureId);
        } catch (Exception e) {
            log.warn("提交 AI 打标任务失败,不影响上传结果, pictureId={}", pictureId, e);
        }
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
        // 权限校验已由 @SaSpaceCheckPermission 注解完成
        // 逻辑删除,进入回收站(额度继续占用,恢复时无需重新校验)
        boolean result = this.removeById(pictureId);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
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
            } catch (Exception e) {
                // 单张失败不影响整体,下个周期继续尝试
                log.error("回收站清理图片失败, id = {}", picture.getId(), e);
            }
        }
    }

    @Override
    public PictureVO getPictureVO(Picture picture, HttpServletRequest request) {
        // 对象转封装类
        PictureVO pictureVO = PictureVO.objToVo(picture);
        // 关联查询用户信息
        Long userId = picture.getUserId();
        if (userId != null && userId > 0) {
            User user = userService.getById(userId);
            UserVO userVO = userService.getUserVO(user);
            pictureVO.setUser(userVO);
        }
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
        // 1. 关联查询用户信息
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
            pictureVO.setUser(userService.getUserVO(user));
        });
        pictureVOPage.setRecords(pictureVOList);
        return pictureVOPage;
    }

    @Override
    public void validPicture(Picture picture) {
        ThrowUtils.throwIf(picture == null, ErrorCode.PARAMS_ERROR);
        // 从对象中取值
        Long id = picture.getId();
        String url = picture.getUrl();
        String introduction = picture.getIntroduction();
        // 修改数据时,id 不能为空,有参数则校验
        ThrowUtils.throwIf(ObjUtil.isNull(id), ErrorCode.PARAMS_ERROR, "id 不能为空");
        if (StrUtil.isNotBlank(url)) {
            ThrowUtils.throwIf(url.length() > 1024, ErrorCode.PARAMS_ERROR, "url 过长");
        }
        if (StrUtil.isNotBlank(introduction)) {
            ThrowUtils.throwIf(introduction.length() > 800, ErrorCode.PARAMS_ERROR, "简介过长");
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

        // 多字段模糊搜索
        if (StrUtil.isNotBlank(searchText)) {
            queryWrapper.and(qw -> qw.like("name", searchText)
                    .or()
                    .like("introduction", searchText)
            );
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
                queryWrapper.like("tags", "\"" + tag + "\"");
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
