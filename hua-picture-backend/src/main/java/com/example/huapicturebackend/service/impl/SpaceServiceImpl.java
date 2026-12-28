package com.example.huapicturebackend.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.manager.FileManager;
import com.example.huapicturebackend.mapper.PictureMapper;
import com.example.huapicturebackend.mapper.SpaceMapper;
import com.example.huapicturebackend.model.dto.space.SpaceAddRequest;
import com.example.huapicturebackend.model.dto.space.SpaceQueryRequest;
import com.example.huapicturebackend.model.entity.Picture;
import com.example.huapicturebackend.model.entity.Space;
import com.example.huapicturebackend.model.entity.SpaceUser;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.enums.SpaceLevelEnum;
import com.example.huapicturebackend.model.enums.SpaceRoleEnum;
import com.example.huapicturebackend.model.enums.SpaceTypeEnum;
import com.example.huapicturebackend.model.vo.SpaceVO;
import com.example.huapicturebackend.model.vo.UserVO;
import com.example.huapicturebackend.service.PictureInteractService;
import com.example.huapicturebackend.service.PictureService;
import com.example.huapicturebackend.service.SpaceService;
import com.example.huapicturebackend.service.SpaceUserService;
import com.example.huapicturebackend.service.UserService;
import org.springframework.beans.BeanUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
* @author TR
* @description 针对表【space(空间)】的数据库操作Service实现
* @createDate 2026-11-04
*/
@Service
public class SpaceServiceImpl extends ServiceImpl<SpaceMapper, Space>
    implements SpaceService {

    /**
     * 允许排序的字段白名单,防止 sortField 直接拼接进 SQL 造成注入
     */
    private static final List<String> ALLOWED_SORT_FIELDS = Arrays.asList(
            "id", "spaceName", "spaceLevel", "spaceType", "maxSize", "maxCount",
            "totalSize", "totalCount", "userId", "createTime", "editTime", "updateTime");

    @Resource
    private UserService userService;

    @Resource
    private SpaceUserService spaceUserService;

    @Resource
    private FileManager fileManager;

    // PictureService 依赖 SpaceService,用 @Lazy 打破循环依赖
    @Resource
    @Lazy
    private PictureService pictureService;

    // Mapper 不参与服务层依赖链,直接注入用于物理删除
    @Resource
    private PictureMapper pictureMapper;

    @Resource
    private PictureInteractService pictureInteractService;

    @Resource
    private TransactionTemplate transactionTemplate;

    /**
     * 创建空间
     *
     * @param spaceAddRequest 创建空间请求
     * @param loginUser       登录用户
     * @return 新空间 id
     */
    @Override
    public long addSpace(SpaceAddRequest spaceAddRequest, User loginUser) {
        // 1. 填充参数默认值
        // 转换实体类和 DTO
        Space space = new Space();
        BeanUtils.copyProperties(spaceAddRequest, space);
        if (StrUtil.isBlank(space.getSpaceName())) {
            space.setSpaceName("默认空间");
        }
        if (space.getSpaceLevel() == null) {
            space.setSpaceLevel(SpaceLevelEnum.COMMON.getValue());
        }
        if (space.getSpaceType() == null) {
            space.setSpaceType(SpaceTypeEnum.PRIVATE.getValue());
        }
        // 填充容量和大小
        this.fillSpaceBySpaceLevel(space);
        // 2. 校验参数
        this.validSpace(space, true);
        // 3. 校验权限,非管理员只能创建普通级别的空间
        Long userId = loginUser.getId();
        space.setUserId(userId);
        if (SpaceLevelEnum.COMMON.getValue() != space.getSpaceLevel() && !userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限创建指定级别的空间");
        }
        // 4. 控制同一用户只能创建一个私有空间、以及一个团队空间
        // 依赖数据库唯一索引 uk_userId_spaceType_active(userId, spaceType, activeFlag) 兜底并发,
        // 仅约束未删除的空间(软删除的行 activeFlag 为 NULL,不占用唯一约束)
        // 不再使用 JVM 内 synchronized(多实例部署无效且 intern 字符串池有内存压力)
        Long newSpaceId;
        try {
            newSpaceId = transactionTemplate.execute(status -> {
                // 判断是否已有空间
                boolean exists = this.lambdaQuery()
                        .eq(Space::getUserId, userId)
                        .eq(Space::getSpaceType, space.getSpaceType())
                        .exists();
                // 如果已有空间,就不能再创建
                ThrowUtils.throwIf(exists, ErrorCode.OPERATION_ERROR, "每个用户每类空间只能创建一个");
                // 创建
                boolean result = this.save(space);
                ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "保存空间到数据库失败");
                // 创建成功后,如果是团队空间,关联新增团队成员记录
                if (SpaceTypeEnum.TEAM.getValue() == space.getSpaceType()) {
                    SpaceUser spaceUser = new SpaceUser();
                    spaceUser.setSpaceId(space.getId());
                    spaceUser.setUserId(userId);
                    spaceUser.setSpaceRole(SpaceRoleEnum.ADMIN.getValue());
                    result = spaceUserService.save(spaceUser);
                    ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "创建团队成员记录失败");
                }
                // 返回新写入的数据 id
                return space.getId();
            });
        } catch (DuplicateKeyException e) {
            // 并发场景下由唯一索引兜底,统一返回友好提示
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "每个用户每类空间只能创建一个");
        }
        return Optional.ofNullable(newSpaceId).orElse(-1L);
    }

    @Override
    public void validSpace(Space space, boolean add) {
        ThrowUtils.throwIf(space == null, ErrorCode.PARAMS_ERROR);
        // 从对象中取值
        String spaceName = space.getSpaceName();
        Integer spaceLevel = space.getSpaceLevel();
        SpaceLevelEnum spaceLevelEnum = SpaceLevelEnum.getEnumByValue(spaceLevel);
        Integer spaceType = space.getSpaceType();
        SpaceTypeEnum spaceTypeEnum = SpaceTypeEnum.getEnumByValue(spaceType);
        // 创建时校验
        if (add) {
            if (StrUtil.isBlank(spaceName)) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "空间名称不能为空");
            }
            if (spaceLevel == null) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "空间级别不能为空");
            }
            if (spaceType == null) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "空间类别不能为空");
            }
        }
        // 修改数据时,空间名称进行校验
        if (StrUtil.isNotBlank(spaceName) && spaceName.length() > 30) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "空间名称过长");
        }
        // 修改数据时,空间级别进行校验
        if (spaceLevel != null && spaceLevelEnum == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "空间级别不存在");
        }
        // 修改数据时,空间类别进行校验
        if (spaceType != null && spaceTypeEnum == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "空间类别不存在");
        }
    }

    @Override
    public Page<SpaceVO> listSpaceVOByPageForUser(SpaceQueryRequest spaceQueryRequest, long current, long size,
                                                  Long loginUserId, List<Long> memberSpaceIds) {
        // 构造基础查询条件(忽略 userId,强制按归属过滤)
        QueryWrapper<Space> queryWrapper = new QueryWrapper<>();
        Long id = spaceQueryRequest.getId();
        String spaceName = spaceQueryRequest.getSpaceName();
        Integer spaceLevel = spaceQueryRequest.getSpaceLevel();
        Integer spaceType = spaceQueryRequest.getSpaceType();
        String sortField = spaceQueryRequest.getSortField();
        String sortOrder = spaceQueryRequest.getSortOrder();
        queryWrapper.eq(ObjUtil.isNotEmpty(id), "id", id);
        queryWrapper.like(StrUtil.isNotBlank(spaceName), "spaceName", spaceName);
        queryWrapper.eq(ObjUtil.isNotEmpty(spaceLevel), "spaceLevel", spaceLevel);
        queryWrapper.eq(ObjUtil.isNotEmpty(spaceType), "spaceType", spaceType);
        if (StrUtil.isNotBlank(sortField)) {
            ThrowUtils.throwIf(!ALLOWED_SORT_FIELDS.contains(sortField),
                    ErrorCode.PARAMS_ERROR, "不支持的排序字段: " + sortField);
            queryWrapper.orderBy(true, !"descend".equals(sortOrder), sortField);
        }
        // 归属限制: (userId = 当前用户) OR (id IN 已加入团队空间)
        List<Long> memberIds = memberSpaceIds == null ? List.of() : memberSpaceIds;
        queryWrapper.and(wrapper -> {
            wrapper.eq("userId", loginUserId);
            if (!memberIds.isEmpty()) {
                wrapper.or().in("id", memberIds);
            }
        });
        Page<Space> spacePage = this.page(new Page<>(current, size), queryWrapper);
        return this.getSpaceVOPage(spacePage, null);
    }

    @Override
    public SpaceVO getSpaceVO(Space space, HttpServletRequest request) {
        // 对象转封装类
        SpaceVO spaceVO = SpaceVO.objToVo(space);
        // 关联查询用户信息
        Long userId = space.getUserId();
        if (userId != null && userId > 0) {
            User user = userService.getById(userId);
            spaceVO.setUser(buildPublicUserVO(user));
        }
        return spaceVO;
    }

    @Override
    public Page<SpaceVO> getSpaceVOPage(Page<Space> spacePage, HttpServletRequest request) {
        List<Space> spaceList = spacePage.getRecords();
        Page<SpaceVO> spaceVOPage = new Page<>(spacePage.getCurrent(), spacePage.getSize(), spacePage.getTotal());
        if (CollUtil.isEmpty(spaceList)) {
            return spaceVOPage;
        }
            // 对象列表 => 封装对象列表
        List<SpaceVO> spaceVOList = spaceList.stream()
                .map(SpaceVO::objToVo)
                .collect(Collectors.toList());
        // 1. 关联查询用户信息(仅返回公开展示字段,避免暴露账号、角色等敏感信息)
        Set<Long> userIdSet = spaceList.stream().map(Space::getUserId).collect(Collectors.toSet());
        Map<Long, List<User>> userIdUserListMap = userService.listByIds(userIdSet).stream()
                .collect(Collectors.groupingBy(User::getId));
        // 2. 填充信息
        spaceVOList.forEach(spaceVO -> {
            Long userId = spaceVO.getUserId();
            User user = null;
            if (userIdUserListMap.containsKey(userId)) {
                user = userIdUserListMap.get(userId).get(0);
            }
            spaceVO.setUser(buildPublicUserVO(user));
        });
        spaceVOPage.setRecords(spaceVOList);
        return spaceVOPage;
    }

    /**
     * 构造空间创建者的公开信息(只包含头像、昵称等展示字段,不包含账号、角色等)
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
    public QueryWrapper<Space> getQueryWrapper(SpaceQueryRequest spaceQueryRequest) {
        QueryWrapper<Space> queryWrapper = new QueryWrapper<>();
        if (spaceQueryRequest == null) {
            return queryWrapper;
        }
        // 从对象中取值
        Long id = spaceQueryRequest.getId();
        Long userId = spaceQueryRequest.getUserId();
        String spaceName = spaceQueryRequest.getSpaceName();
        Integer spaceLevel = spaceQueryRequest.getSpaceLevel();
        Integer spaceType = spaceQueryRequest.getSpaceType();
        String sortField = spaceQueryRequest.getSortField();
        String sortOrder = spaceQueryRequest.getSortOrder();
        // 拼接查询条件
        queryWrapper.eq(ObjUtil.isNotEmpty(id), "id", id);
        queryWrapper.eq(ObjUtil.isNotEmpty(userId), "userId", userId);
        queryWrapper.like(StrUtil.isNotBlank(spaceName), "spaceName", spaceName);
        queryWrapper.eq(ObjUtil.isNotEmpty(spaceLevel), "spaceLevel", spaceLevel);
        queryWrapper.eq(ObjUtil.isNotEmpty(spaceType), "spaceType", spaceType);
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
    public void fillSpaceBySpaceLevel(Space space) {
        SpaceLevelEnum spaceLevelEnum = SpaceLevelEnum.getEnumByValue(space.getSpaceLevel());
        if (spaceLevelEnum != null) {
            long maxSize = spaceLevelEnum.getMaxSize();
            if (space.getMaxSize() == null) {
                space.setMaxSize(maxSize);
            }
            long maxCount = spaceLevelEnum.getMaxCount();
            if (space.getMaxCount() == null) {
                space.setMaxCount(maxCount);
            }
        }
    }

    @Override
    public void checkSpaceAuth(User loginUser, Space space) {
        // 仅本人或管理员可编辑
        if (!space.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
    }

    @Override
    public void deleteSpace(long spaceId, User loginUser) {
        ThrowUtils.throwIf(spaceId <= 0, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NO_AUTH_ERROR);
        // 判断是否存在
        Space oldSpace = this.getById(spaceId);
        ThrowUtils.throwIf(oldSpace == null, ErrorCode.NOT_FOUND_ERROR);
        // 仅本人或管理员可删除
        checkSpaceAuth(loginUser, oldSpace);
        // 查询空间下的图片(留到事务外清理 COS 对象用)
        List<Picture> pictureList = pictureService.lambdaQuery()
                .eq(Picture::getSpaceId, spaceId)
                .list();
        // 事务:逻辑删除空间 + 移除团队成员 + 逻辑删除空间内全部图片
        transactionTemplate.execute(status -> {
            boolean result = this.removeById(spaceId);
            ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "删除空间失败");
            // 移除团队成员记录(物理删除,避免残留)
            spaceUserService.lambdaUpdate()
                    .eq(SpaceUser::getSpaceId, spaceId)
                    .remove();
            // 物理删除空间内全部图片(空间删除会清理 COS,
            // 图片不进回收站,避免出现"所属空间已删除"的死数据)
            if (CollUtil.isNotEmpty(pictureList)) {
                List<Long> pictureIdList = pictureList.stream()
                        .map(Picture::getId)
                        .collect(Collectors.toList());
                pictureMapper.deletePhysicalByIds(pictureIdList);
                // 清理空间内图片的互动记录(点赞/收藏)
                pictureInteractService.deleteByPictureIds(pictureIdList);
            }
            return true;
        });
        // 清理 COS 对象(物理删除,不可恢复;失败只记日志不阻断)
        if (CollUtil.isNotEmpty(pictureList)) {
            for (Picture picture : pictureList) {
                fileManager.deletePictureObject(picture.getUrl());
            }
        }
    }
}
