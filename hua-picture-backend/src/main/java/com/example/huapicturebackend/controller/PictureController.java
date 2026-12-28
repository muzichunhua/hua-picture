package com.example.huapicturebackend.controller;


import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.huapicturebackend.annotation.AuthCheck;
import com.example.huapicturebackend.common.BaseResponse;
import com.example.huapicturebackend.common.DeleteRequest;
import com.example.huapicturebackend.common.ResultUtils;
import com.example.huapicturebackend.constant.UserConstant;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.manager.PictureCacheManager;
import com.example.huapicturebackend.manager.SearchRateLimiter;
import com.example.huapicturebackend.manager.FileManager;
import com.example.huapicturebackend.manager.auth.SpaceUserAuthManager;
import com.example.huapicturebackend.manager.auth.StpKit;
import com.example.huapicturebackend.manager.auth.model.SpaceUserPermissionConstant;
import com.example.huapicturebackend.model.dto.picture.*;
import com.example.huapicturebackend.model.entity.Picture;
import com.example.huapicturebackend.model.entity.Space;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.enums.PictureReviewStatusEnum;
import com.example.huapicturebackend.model.vo.PictureInteractResult;
import com.example.huapicturebackend.model.vo.PictureTagCategory;
import com.example.huapicturebackend.model.vo.PictureVO;
import com.example.huapicturebackend.service.CategoryService;
import com.example.huapicturebackend.service.PictureInteractService;
import com.example.huapicturebackend.service.SpaceService;
import com.example.huapicturebackend.service.TagService;
import com.example.huapicturebackend.service.UserService;
import com.example.huapicturebackend.service.PictureService;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.util.DigestUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/picture")
public class PictureController {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(PictureController.class);

    @Resource
    private PictureService pictureService;

    @Resource
    private PictureInteractService pictureInteractService;
    @Resource
    private UserService userService;
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private FileManager fileManager;

    @Resource
    private SpaceService spaceService;

    @Resource
    private SpaceUserAuthManager spaceUserAuthManager;

    @Resource
    private SearchRateLimiter searchRateLimiter;

    @Resource
    private CategoryService categoryService;

    @Resource
    private TagService tagService;

    @Resource
    private PictureCacheManager pictureCacheManager;

    /**
     * 获取分类与标签选项(由管理员在后台「分类标签」中配置)
     */
    @GetMapping("/tag_category")
    public BaseResponse<PictureTagCategory> listPictureTagCategory() {
        PictureTagCategory pictureTagCategory = new PictureTagCategory();
        pictureTagCategory.setTagList(tagService.listNames());
        pictureTagCategory.setCategoryList(categoryService.listNames());
        return ResultUtils.success(pictureTagCategory);
    }

    /**
     * 上传图片（可重新上传）
     * <p>
     * 权限校验在服务端完成: 空间图片要求当前用户在真实空间权限列表中含 picture:upload;
     * 公共图库上传允许所有登录用户(与原有逻辑一致)。
     * 不依赖任何读取请求体的鉴权注解,防止上下文污染绕过。
     */
    @PostMapping("/upload")
    public BaseResponse<PictureVO> uploadPicture(
            @RequestPart("file") MultipartFile multipartFile,
            PictureUploadRequest pictureUploadRequest,
            HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        Long spaceId = pictureUploadRequest == null ? null : pictureUploadRequest.getSpaceId();
        if (spaceId != null) {
            Space space = spaceService.getById(spaceId);
            ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
            List<String> permissionList = spaceUserAuthManager.getPermissionList(space, loginUser);
            ThrowUtils.throwIf(!permissionList.contains(SpaceUserPermissionConstant.PICTURE_UPLOAD),
                    ErrorCode.NO_AUTH_ERROR, "无权向该空间上传图片");
        }
        PictureVO pictureVO = pictureService.uploadPicture(multipartFile, pictureUploadRequest, loginUser);
        // 上传后清缓存(新图过审上架后立即可见)
        pictureCacheManager.clearListCache();
        return ResultUtils.success(pictureVO);
    }

    /**
     * 删除图片
     * <p>
     * 服务端根据图片真实归属校验权限,不依赖任何读取请求体的鉴权注解。
     */
    @PostMapping("/delete")
    public BaseResponse<Boolean> deletePicture(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User loginUser = userService.getLoginUser(request);
        Picture picture = pictureService.getById(deleteRequest.getId());
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);
        pictureService.checkPicturePermission(picture, loginUser, SpaceUserPermissionConstant.PICTURE_DELETE);
        pictureService.deletePicture(deleteRequest.getId(), loginUser);
        // 删除后清缓存,公开列表立即消失
        pictureCacheManager.clearListCache();
        return ResultUtils.success(true);
    }
    /**
     * 更新图片（仅管理员可用）
     */
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updatePicture(@RequestBody PictureUpdateRequest pictureUpdateRequest, HttpServletRequest request) {
        if (pictureUpdateRequest == null || pictureUpdateRequest.getId() == null || pictureUpdateRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // 将实体类和 DTO 进行转换
        Picture picture = new Picture();
        BeanUtils.copyProperties(pictureUpdateRequest, picture);
        // 注意将 list 转为 string
        picture.setTags(JSONUtil.toJsonStr(pictureUpdateRequest.getTags()));
        // 数据校验
        pictureService.validPicture(picture);
        // 判断是否存在
        long id = pictureUpdateRequest.getId();
        Picture oldPicture = pictureService.getById(id);
        ThrowUtils.throwIf(oldPicture == null, ErrorCode.NOT_FOUND_ERROR);
        // 填充审核参数
        User loginUser = userService.getLoginUser(request);
        pictureService.fillReviewParams(picture, loginUser);
        // 保存或更新图片
        // 操作数据库
        boolean result = pictureService.updateById(picture);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        // 更新后清缓存
        pictureCacheManager.clearListCache();
        return ResultUtils.success(true);
    }
    /**
     * 根据 id 获取图片（仅管理员可用）
     */
    @GetMapping("/get")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Picture> getPictureById(@RequestParam("id") long id, HttpServletRequest request) {
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        // 查询数据库
        Picture picture = pictureService.getById(id);
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);
        return ResultUtils.success(picture);
    }

    /**
     * 根据 id 获取图片（封装）
     */
    @GetMapping("/get/vo")
    public BaseResponse<PictureVO> getPictureVOById(@RequestParam("id") long id, HttpServletRequest request) {
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        // 查询数据库
        Picture picture = pictureService.getById(id);
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);
        // 权限校验: 公共图库图片登录即可查看;空间图片必须通过服务端查库校验成员/归属关系
        User loginUser = userService.getLoginUser(request);
        Space space = pictureService.checkPictureViewPermission(picture, loginUser);
        // 填充当前用户对该图片的权限列表
        List<String> permissionList = spaceUserAuthManager.getPermissionList(space, loginUser);
        PictureVO pictureVO = pictureService.getPictureVO(picture, request);
        pictureVO.setPermissionList(permissionList);
        // 获取封装类
        return ResultUtils.success(pictureVO);
    }
    /**
     * 分页获取图片列表（仅管理员可用）
     */
    /**
     * 分页获取图片列表（仅管理员可用）
     */
    @PostMapping("/list/page")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<Picture>> listPictureByPage(@RequestBody PictureQueryRequest pictureQueryRequest) {
        pictureQueryRequest.normalizePageParams();
        long current = pictureQueryRequest.getPageNum();
        long size = pictureQueryRequest.getPageSize();
        // 查询数据库
        Page<Picture> picturePage = pictureService.page(new Page<>(current, size),
                pictureService.getQueryWrapper(pictureQueryRequest));
        return ResultUtils.success(picturePage);
    }

    /**
     * 分页获取图片列表（封装类）
     */
    @PostMapping("/list/page/vo")
    public BaseResponse<Page<PictureVO>> listPictureVOByPage(@RequestBody PictureQueryRequest pictureQueryRequest,
                                                             HttpServletRequest request) {
        pictureQueryRequest.normalizePageParams();
        long current = pictureQueryRequest.getPageNum();
        long size = pictureQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        // 空间权限校验
        Long spaceId = pictureQueryRequest.getSpaceId();
        if (spaceId == null) {
            // 公开图库:默认只展示已过审;登录用户查看自己的作品时不限审核状态(待审核/拒绝的也能看到)
            // 统一以 Sa-Token 登录态 + 查库结果为准,不再信任 HttpSession 里的 User 快照
            Object loginId = StpKit.SPACE.getLoginIdDefaultNull();
            boolean isSelfQuery = false;
            if (loginId != null && pictureQueryRequest.getUserId() != null) {
                try {
                    isSelfQuery = Long.valueOf(String.valueOf(loginId))
                            .equals(pictureQueryRequest.getUserId());
                } catch (NumberFormatException ignored) {
                    // 登录标识异常按未登录处理
                }
            }
            if (!isSelfQuery) {
                pictureQueryRequest.setReviewStatus(PictureReviewStatusEnum.PASS.getValue());
            }
            // 只查询公共图库(spaceId 为 null)的数据
            pictureQueryRequest.setNullSpaceId(true);
        } else {
            // 空间图片:必须登录,并且按服务端查库校验空间访问权限
            User loginUser = userService.getLoginUser(request);
            Space space = spaceService.getById(spaceId);
            ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
            spaceUserAuthManager.checkSpaceViewPermission(space, loginUser);
        }
        // 带搜索词的请求与公开搜索同源,同样受全表扫描影响,一并限流
        if (StrUtil.isNotBlank(pictureQueryRequest.getSearchText())) {
            ThrowUtils.throwIf(!searchRateLimiter.tryAcquire(request), ErrorCode.TOO_MANY_REQUEST);
        }
        // 查询数据库
        Page<Picture> picturePage = pictureService.page(new Page<>(current, size),
                pictureService.getQueryWrapper(pictureQueryRequest));
        // 获取封装类
        return ResultUtils.success(pictureService.getPictureVOPage(picturePage, request));
    }

    /**
     * 分页获取图片列表（封装类）（缓存）
     */
    @PostMapping("/list/page/vo/cache")
    public BaseResponse<Page<PictureVO>> listPictureVOByPageWithCache(@RequestBody PictureQueryRequest pictureQueryRequest,
                                                                      HttpServletRequest request) {
        pictureQueryRequest.normalizePageParams();
        long current = pictureQueryRequest.getPageNum();
        long size = pictureQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        // 普通用户默认只能查看已过审的数据
        pictureQueryRequest.setReviewStatus(PictureReviewStatusEnum.PASS.getValue());
        // 缓存接口只用于公开图库(spaceId 为 null)
        pictureQueryRequest.setNullSpaceId(true);

        // 带搜索词的请求:搜索是 LIKE '%词%' 全表扫描,必须单独设防
        if (StrUtil.isNotBlank(pictureQueryRequest.getSearchText())) {
            // 1. 限流:单 IP 窗口内超过阈值直接拒绝,避免一人拖垮连接池
            ThrowUtils.throwIf(!searchRateLimiter.tryAcquire(request), ErrorCode.TOO_MANY_REQUEST);
            // 2. 走搜索专用缓存(只缓存第一页,TTL 短)
            return ResultUtils.success(listSearchResult(pictureQueryRequest, request, current, size));
        }

        // 构建缓存 key
        String queryCondition = JSONUtil.toJsonStr(pictureQueryRequest);
        String hashKey = DigestUtils.md5DigestAsHex(queryCondition.getBytes());
        String cacheKey = "listPictureVOByPage:" + hashKey;
        // 1. 查询本地缓存（Caffeine）
        String cachedValue = pictureCacheManager.getLocal(cacheKey);
        if (cachedValue != null) {
            return ResultUtils.success(fillInteractForCachedPage(parseCachedPage(cachedValue)));
        }

        // 2. 查询分布式缓存（Redis）
        ValueOperations<String, String> valueOps = stringRedisTemplate.opsForValue();
        cachedValue = valueOps.get(cacheKey);
        if (cachedValue != null) {
            // 如果命中 Redis，存入本地缓存并返回
            pictureCacheManager.putLocal(cacheKey, cachedValue);
            return ResultUtils.success(fillInteractForCachedPage(parseCachedPage(cachedValue)));
        }

        // 3. 查询数据库
        Page<Picture> picturePage = pictureService.page(new Page<>(current, size),
                pictureService.getQueryWrapper(pictureQueryRequest));
        Page<PictureVO> pictureVOPage = pictureService.getPictureVOPage(picturePage, request);

        // 4. 更新缓存
        String cacheValue = JSONUtil.toJsonStr(pictureVOPage);
        // 更新本地缓存
        pictureCacheManager.putLocal(cacheKey, cacheValue);
        // 更新 Redis 缓存，设置过期时间为 5 分钟
        valueOps.set(cacheKey, cacheValue, 5, TimeUnit.MINUTES);


        // 返回结果
        return ResultUtils.success(pictureVOPage);
    }

    /**
     * 搜索结果查询(短 TTL 缓存 + 翻页复用总数)
     * <p>
     * 三项设计:
     * 1. 独立小容量缓存 + 30 秒 TTL:吃掉"同一热词被反复搜"的重复流量,
     *    长尾词自然淘汰,不会挤占正常列表缓存
     * 2. TTL 比列表缓存(5 分钟)短得多,保证搜索结果时效性
     * 3. 翻页跳过 COUNT:分页插件默认每页都发 COUNT(*),而搜索的 COUNT 是全表扫描,
     *    成本与主查询相当。这里把第 1 页算出的总数缓存下来,后续翻页直接复用
     */
    private Page<PictureVO> listSearchResult(PictureQueryRequest pictureQueryRequest,
                                             HttpServletRequest request,
                                             long current, long size) {
        String cacheKey = PictureCacheManager.SEARCH_CACHE_PREFIX
                + DigestUtils.md5DigestAsHex(JSONUtil.toJsonStr(pictureQueryRequest).getBytes());

        // 1. 本地缓存
        String cachedValue = pictureCacheManager.getSearch(cacheKey);
        if (cachedValue != null) {
            return fillInteractForCachedPage(parseCachedPage(cachedValue));
        }
        // 2. Redis
        ValueOperations<String, String> valueOps = stringRedisTemplate.opsForValue();
        cachedValue = valueOps.get(cacheKey);
        if (cachedValue != null) {
            pictureCacheManager.putSearch(cacheKey, cachedValue);
            return fillInteractForCachedPage(parseCachedPage(cachedValue));
        }

        // 3. 查库:第 1 页算总数,后续分页复用缓存的总数,省掉一次全表扫描
        Page<Picture> picturePage = new Page<>(current, size);
        Long cachedTotal = null;
        if (current > 1) {
            String totalValue = valueOps.get(searchTotalKey(pictureQueryRequest));
            if (StrUtil.isNotBlank(totalValue)) {
                cachedTotal = Long.valueOf(totalValue);
                picturePage.setSearchCount(false);
            }
        }
        picturePage = pictureService.page(picturePage, pictureService.getQueryWrapper(pictureQueryRequest));
        Page<PictureVO> pictureVOPage = pictureService.getPictureVOPage(picturePage, request);
        if (cachedTotal != null) {
            // 复用已知总数,页面范围由前端分页器自行约束
            pictureVOPage.setTotal(cachedTotal);
        } else {
            // 首次查询(或总数已过期)顺带刷新总数缓存
            valueOps.set(searchTotalKey(pictureQueryRequest),
                    String.valueOf(pictureVOPage.getTotal()), PictureCacheManager.SEARCH_CACHE_SECONDS, TimeUnit.SECONDS);
        }

        // 4. 写缓存
        String resultValue = JSONUtil.toJsonStr(pictureVOPage);
        pictureCacheManager.putSearch(cacheKey, resultValue);
        valueOps.set(cacheKey, resultValue, PictureCacheManager.SEARCH_CACHE_SECONDS, TimeUnit.SECONDS);
        return pictureVOPage;
    }

    /**
     * 反序列化缓存的搜索结果
     * <p>
     * 与列表缓存保持一致:JSONUtil.toBean 拿到的是原始 Page(记录元素为 JSONObject),
     * 直接透传给前端序列化即可,字段不会丢失。
     */
    @SuppressWarnings("unchecked")
    private static Page<PictureVO> parseCachedPage(String cachedValue) {
        // 反序列化为带类型的 PictureVO,便于按当前用户重新填充点赞/收藏状态
        return JSONUtil.toBean(cachedValue, new cn.hutool.core.lang.TypeReference<Page<PictureVO>>() {
        }, false);
    }

    /**
     * 命中缓存的列表页:缓存中的点赞/收藏数和个人状态可能属于首次写入者/已过期,
     * 每次返回前按当前登录用户重新填充,保证"我的点赞/收藏"状态正确、计数尽量新鲜
     */
    private Page<PictureVO> fillInteractForCachedPage(Page<PictureVO> page) {
        if (page != null && page.getRecords() != null) {
            pictureService.fillInteractInfo(page.getRecords());
        }
        return page;
    }

    /**
     * 搜索总数缓存 key:按 PAGE_SIZE 固定、页码归一为 1,
     * 使同一组搜索条件的各页共享同一份总数。
     */
    private static String searchTotalKey(PictureQueryRequest request) {
        PictureQueryRequest normalized = JSONUtil.toBean(JSONUtil.toJsonStr(request), PictureQueryRequest.class);
        normalized.setPageNum(1);
        return PictureCacheManager.SEARCH_TOTAL_PREFIX
                + DigestUtils.md5DigestAsHex(JSONUtil.toJsonStr(normalized).getBytes());
    }



    /**
     * 编辑图片（给用户使用）
     * <p>
     * 安全校验: 权限完全由服务端根据图片 id 查库判定(公共图库仅本人或管理员,
     * 空间图片按真实空间成员角色),不再依赖任何读取请求体的鉴权注解,
     * 防止请求体注入伪造管理员权限。
     */
    @PostMapping("/edit")
    public BaseResponse<Boolean> editPicture(@RequestBody PictureEditRequest pictureEditRequest, HttpServletRequest request) {
        if (pictureEditRequest == null || pictureEditRequest.getId() == null || pictureEditRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // 先鉴权再校验参数: 非本人/无权限用户立即返回 40101,不暴露参数校验结果
        User loginUser = userService.getLoginUser(request);
        long id = pictureEditRequest.getId();
        Picture oldPicture = pictureService.getById(id);
        ThrowUtils.throwIf(oldPicture == null, ErrorCode.NOT_FOUND_ERROR);
        // 服务端权限校验(基于图片真实归属查库判定)
        pictureService.checkPicturePermission(oldPicture, loginUser, SpaceUserPermissionConstant.PICTURE_EDIT);
        // 在此处将实体类和 DTO 进行转换
        Picture picture = new Picture();
        BeanUtils.copyProperties(pictureEditRequest, picture);
        // 注意将 list 转为 string
        picture.setTags(JSONUtil.toJsonStr(pictureEditRequest.getTags()));
        // 设置编辑时间
        picture.setEditTime(new Date());
        // 编辑请求不带 spaceId,回填旧值,保证空间图片审核参数判断正确
        picture.setSpaceId(oldPicture.getSpaceId());
        // 数据校验
        pictureService.validPicture(picture);
        // 填充审核参数
        pictureService.fillReviewParams(picture, loginUser);
        // 操作数据库
        boolean result = pictureService.updateById(picture);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        // 编辑后清缓存
        pictureCacheManager.clearListCache();
        return ResultUtils.success(true);
    }

    @PostMapping("/review")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> doPictureReview(@RequestBody PictureReviewRequest pictureReviewRequest,
                                                 HttpServletRequest request) {
        ThrowUtils.throwIf(pictureReviewRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        pictureService.doPictureReview(pictureReviewRequest, loginUser);
        // 审核后清缓存,通过的新图立即可见
        pictureCacheManager.clearListCache();
        return ResultUtils.success(true);
    }

    /**
     * 获取回收站图片列表(当前用户已删除的图片)
     */
    @PostMapping("/recycle/list")
    public BaseResponse<List<PictureVO>> listRecycleBin(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(pictureService.getRecycleList(loginUser));
    }

    /**
     * 恢复回收站图片
     */
    @PostMapping("/recycle/restore")
    public BaseResponse<Boolean> restorePicture(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User loginUser = userService.getLoginUser(request);
        pictureService.restorePicture(deleteRequest.getId(), loginUser);
        // 恢复的公共图片重新可见,清缓存
        pictureCacheManager.clearListCache();
        return ResultUtils.success(true);
    }

    /**
     * 切换点赞 / 收藏状态(登录用户;对空间图片需有查看权限)
     */
    @PostMapping("/interact/toggle")
    public BaseResponse<PictureInteractResult> togglePictureInteract(@RequestBody PictureInteractRequest interactRequest,
                                                                     HttpServletRequest request) {
        ThrowUtils.throwIf(interactRequest == null || interactRequest.getPictureId() == null
                || interactRequest.getPictureId() <= 0, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        Picture picture = pictureService.getById(interactRequest.getPictureId());
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR, "图片不存在");
        // 校验查看权限:不能对无权查看的空间图片点赞/收藏
        pictureService.checkPictureViewPermission(picture, loginUser);
        PictureInteractService.InteractiveState state = pictureInteractService.toggle(
                interactRequest.getPictureId(), interactRequest.getType(), loginUser.getId());
        PictureInteractResult result = new PictureInteractResult();
        result.setActive(state.active());
        result.setCount(state.count());
        return ResultUtils.success(result);
    }

    /**
     * 分页获取当前用户收藏的图片(仅登录用户,只返回仍可见的图片)
     */
    @PostMapping("/favorite/list/page")
    public BaseResponse<Page<PictureVO>> listFavoritePicturePage(@RequestBody(required = false) PictureFavoriteQueryRequest queryRequest,
                                                                 HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        int pageNum = queryRequest == null || queryRequest.getPageNum() == null || queryRequest.getPageNum() < 1
                ? 1 : queryRequest.getPageNum();
        int pageSize = queryRequest == null || queryRequest.getPageSize() == null || queryRequest.getPageSize() < 1
                ? 12 : queryRequest.getPageSize();
        // 每页最多 50 条,与全局分页上限对齐
        pageSize = Math.min(pageSize, 50);
        Page<PictureVO> page = pictureService.listFavoritePicturePage(pageNum, pageSize, loginUser);
        return ResultUtils.success(page);
    }

    /**
     * 批量审核图片(仅管理员;已是目标状态的图片自动跳过)
     */
    @PostMapping("/batch/review")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Integer> batchReviewPictures(@RequestBody PictureBatchReviewRequest batchReviewRequest,
                                                     HttpServletRequest request) {
        ThrowUtils.throwIf(batchReviewRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        int updated = pictureService.batchReviewPictures(batchReviewRequest.getIds(),
                batchReviewRequest.getReviewStatus(), batchReviewRequest.getReviewMessage(), loginUser);
        // 审核后清缓存,通过的新图立即可见
        pictureCacheManager.clearAll();
        return ResultUtils.success(updated);
    }

    /**
     * 批量修改图片分类/标签(仅管理员;字段为 null 表示不修改)
     */
    @PostMapping("/batch/edit")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Integer> batchEditPictures(@RequestBody PictureBatchEditRequest batchEditRequest,
                                                   HttpServletRequest request) {
        ThrowUtils.throwIf(batchEditRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        int updated = pictureService.batchEditPictures(batchEditRequest.getIds(),
                batchEditRequest.getCategory(), batchEditRequest.getTags(), loginUser);
        pictureCacheManager.clearAll();
        return ResultUtils.success(updated);
    }

    /**
     * 批量删除图片(仅管理员;逐条逻辑删除进回收站,保留 COS 与额度)
     */
    @PostMapping("/batch/delete")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Integer> batchDeletePictures(@RequestBody PictureBatchDeleteRequest batchDeleteRequest,
                                                     HttpServletRequest request) {
        ThrowUtils.throwIf(batchDeleteRequest == null
                || CollUtil.isEmpty(batchDeleteRequest.getIds()), ErrorCode.PARAMS_ERROR, "请选择要删除的图片");
        ThrowUtils.throwIf(batchDeleteRequest.getIds().size() > 200, ErrorCode.PARAMS_ERROR, "单次最多处理 200 张图片");
        User loginUser = userService.getLoginUser(request);
        int deleted = 0;
        for (Long id : batchDeleteRequest.getIds()) {
            if (id == null || id <= 0) {
                continue;
            }
            Picture picture = pictureService.getById(id);
            if (picture == null) {
                continue;
            }
            try {
                pictureService.deletePicture(id, loginUser);
                deleted++;
            } catch (Exception e) {
                // 单张删除失败不影响其余图片
                log.warn("批量删除图片失败, id = {}", id, e);
            }
        }
        pictureCacheManager.clearAll();
        return ResultUtils.success(deleted);
    }

    /**
     * 彻底删除回收站图片(物理删除,不可恢复)
     */
    @PostMapping("/recycle/delete")
    public BaseResponse<Boolean> permanentDeletePicture(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User loginUser = userService.getLoginUser(request);
        pictureService.permanentDeletePicture(deleteRequest.getId(), loginUser);
        return ResultUtils.success(true);
    }

}
