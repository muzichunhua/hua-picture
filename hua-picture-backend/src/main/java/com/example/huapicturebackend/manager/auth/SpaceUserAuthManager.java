package com.example.huapicturebackend.manager.auth;

import cn.hutool.core.io.resource.ResourceUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.manager.auth.model.SpaceUserAuthConfig;
import com.example.huapicturebackend.manager.auth.model.SpaceUserPermissionConstant;
import com.example.huapicturebackend.manager.auth.model.SpaceUserRole;
import com.example.huapicturebackend.model.entity.Space;
import com.example.huapicturebackend.model.entity.SpaceUser;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.enums.SpaceRoleEnum;
import com.example.huapicturebackend.model.enums.SpaceTypeEnum;
import com.example.huapicturebackend.service.SpaceUserService;
import com.example.huapicturebackend.service.UserService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 空间成员权限管理
 */
@Component
public class SpaceUserAuthManager {

    @Resource
    private UserService userService;

    @Resource
    private SpaceUserService spaceUserService;

    public static final SpaceUserAuthConfig SPACE_USER_AUTH_CONFIG;

    static {
        String json = ResourceUtil.readUtf8Str("biz/spaceUserAuthConfig.json");
        SPACE_USER_AUTH_CONFIG = JSONUtil.toBean(json, SpaceUserAuthConfig.class);
    }

    /**
     * 根据角色获取权限列表
     *
     * @param spaceUserRole 空间角色
     * @return 权限列表
     */
    public List<String> getPermissionsByRole(String spaceUserRole) {
        if (StrUtil.isBlank(spaceUserRole)) {
            return new ArrayList<>();
        }
        SpaceUserRole role = SPACE_USER_AUTH_CONFIG.getRoles()
                .stream()
                .filter(r -> r.getKey().equals(spaceUserRole))
                .findFirst()
                .orElse(null);
        if (role == null) {
            return new ArrayList<>();
        }
        return role.getPermissions();
    }

    /**
     * 获取权限列表
     *
     * @param space     空间(为空表示公共图库)
     * @param loginUser 登录用户
     * @return 权限列表
     */
    public List<String> getPermissionList(Space space, User loginUser) {
        if (loginUser == null) {
            return new ArrayList<>();
        }
        // 管理员权限
        List<String> ADMIN_PERMISSIONS = getPermissionsByRole(SpaceRoleEnum.ADMIN.getValue());
        // 公共图库
        if (space == null) {
            if (userService.isAdmin(loginUser)) {
                return ADMIN_PERMISSIONS;
            }
            return Collections.singletonList(SpaceUserPermissionConstant.PICTURE_VIEW);
        }
        SpaceTypeEnum spaceTypeEnum = SpaceTypeEnum.getEnumByValue(space.getSpaceType());
        if (spaceTypeEnum == null) {
            return new ArrayList<>();
        }
        // 根据空间获取对应的权限
        switch (spaceTypeEnum) {
            case PRIVATE:
                // 私有空间,仅本人或管理员有所有权限
                if (space.getUserId().equals(loginUser.getId()) || userService.isAdmin(loginUser)) {
                    return ADMIN_PERMISSIONS;
                } else {
                    return new ArrayList<>();
                }
            case TEAM:
                // 团队空间,查询 SpaceUser 并获取角色和权限
                SpaceUser spaceUser = spaceUserService.lambdaQuery()
                        .eq(SpaceUser::getSpaceId, space.getId())
                        .eq(SpaceUser::getUserId, loginUser.getId())
                        .one();
                if (spaceUser == null) {
                    return new ArrayList<>();
                } else {
                    return getPermissionsByRole(spaceUser.getSpaceRole());
                }
        }
        return new ArrayList<>();
    }

    /**
     * 获取用户加入的团队空间 id 列表
     */
    public List<Long> getMemberSpaceIds(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        return spaceUserService.lambdaQuery()
                .eq(SpaceUser::getUserId, userId)
                .select(SpaceUser::getSpaceId)
                .list()
                .stream()
                .map(SpaceUser::getSpaceId)
                .distinct()
                .toList();
    }

    /**
     * 校验当前用户是否可访问(查看)指定空间
     * 规则: 系统管理员 / 私有空间本人 / 团队空间成员
     *
     * @param space     空间
     * @param loginUser 当前登录用户
     */
    public void checkSpaceViewPermission(Space space, User loginUser) {
        if (space == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "空间不存在");
        }
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        if (userService.isAdmin(loginUser)) {
            return;
        }
        if (SpaceTypeEnum.PRIVATE.getValue() == space.getSpaceType()) {
            if (!space.getUserId().equals(loginUser.getId())) {
                throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权访问该私有空间");
            }
            return;
        }
        // 团队空间:必须是空间成员
        SpaceUser spaceUser = spaceUserService.lambdaQuery()
                .eq(SpaceUser::getSpaceId, space.getId())
                .eq(SpaceUser::getUserId, loginUser.getId())
                .one();
        if (spaceUser == null) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权访问该团队空间");
        }
    }
}
