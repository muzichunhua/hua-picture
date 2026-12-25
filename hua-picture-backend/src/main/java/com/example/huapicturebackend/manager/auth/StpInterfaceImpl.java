package com.example.huapicturebackend.manager.auth;

import cn.dev33.satoken.stp.StpInterface;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Sa-Token 权限加载接口实现
 * <p>
 * 说明: 项目已不再使用 Sa-Token 注解做空间鉴权,
 * 所有空间/图片权限均在 Controller / Service 层根据数据库真实记录显式校验
 * (见 {@link SpaceUserAuthManager#getPermissionList}、{@link SpaceUserAuthManager#checkSpaceViewPermission})。
 * 这里保留默认 StpInterface 的空实现,只让 Sa-Token 的登录态(StpKit.SPACE)正常工作。
 */
@Component
public class StpInterfaceImpl implements StpInterface {

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return new ArrayList<>();
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        return new ArrayList<>();
    }
}
