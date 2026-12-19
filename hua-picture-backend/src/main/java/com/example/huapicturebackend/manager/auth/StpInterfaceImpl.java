package com.example.huapicturebackend.manager.auth;

import cn.dev33.satoken.stp.StpInterface;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.ContentType;
import cn.hutool.http.Header;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.example.huapicturebackend.constant.UserConstant;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.manager.auth.model.SpaceUserPermissionConstant;
import com.example.huapicturebackend.model.entity.Picture;
import com.example.huapicturebackend.model.entity.Space;
import com.example.huapicturebackend.model.entity.SpaceUser;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.enums.SpaceRoleEnum;
import com.example.huapicturebackend.model.enums.SpaceTypeEnum;
import com.example.huapicturebackend.service.PictureService;
import com.example.huapicturebackend.service.SpaceService;
import com.example.huapicturebackend.service.SpaceUserService;
import com.example.huapicturebackend.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 自定义权限加载接口实现类
 * <p>
 * 安全原则:
 * 1. 只信任请求里业务接口本身使用的资源 id,不信任任何"角色/实体"字段;
 * 2. 鉴权时先查库拿到真实资源(图片/空间/成员),再按归属/成员关系判权;
 * 3. 解析不到任何资源上下文时一律拒绝,绝不当作管理员放行;
 * 4. 空间成员权限全部以数据库记录为准。
 */
@Component
public class StpInterfaceImpl implements StpInterface {

    // 默认是 /api
    @Value("${server.servlet.context-path}")
    private String contextPath;

    @Resource
    private UserService userService;

    @Resource
    private SpaceService spaceService;

    @Resource
    private SpaceUserService spaceUserService;

    @Resource
    private PictureService pictureService;

    @Resource
    private SpaceUserAuthManager spaceUserAuthManager;

    /**
     * 返回一个账号所拥有的权限码集合
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        // 判断 loginType,仅对类型为 "space" 进行权限校验
        if (!StpKit.SPACE_TYPE.equals(loginType)) {
            return new ArrayList<>();
        }
        // 获取登录用户(以 Sa-Token Session 为准,拿不到直接拒绝)
        User loginUser = getLoginUserFromSession(loginId);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "用户未登录");
        }
        // 获取上下文对象(只包含请求中解析出的资源 id)
        SpaceUserAuthContext authContext = getAuthContextByRequest();
        // 没有任何资源上下文时,说明不是空间相关的业务请求,拒绝而不是放行
        if (isAllFieldsNull(authContext)) {
            return new ArrayList<>();
        }
        Long userId = loginUser.getId();

        // 1. 通过 spaceUserId 定位团队空间成员记录
        Long spaceUserId = authContext.getSpaceUserId();
        if (spaceUserId != null) {
            SpaceUser spaceUser = spaceUserService.getById(spaceUserId);
            if (spaceUser == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "未找到空间用户信息");
            }
            // 校验操作者在该空间内的真实成员身份
            SpaceUser loginSpaceUser = spaceUserService.lambdaQuery()
                    .eq(SpaceUser::getSpaceId, spaceUser.getSpaceId())
                    .eq(SpaceUser::getUserId, userId)
                    .one();
            if (loginSpaceUser == null) {
                return new ArrayList<>();
            }
            return spaceUserAuthManager.getPermissionsByRole(loginSpaceUser.getSpaceRole());
        }

        // 2. 通过 pictureId 定位图片所属空间
        Long spaceId = authContext.getSpaceId();
        Long pictureId = authContext.getPictureId();
        if (spaceId == null && pictureId != null) {
            Picture picture = pictureService.lambdaQuery()
                    .eq(Picture::getId, pictureId)
                    .select(Picture::getId, Picture::getSpaceId, Picture::getUserId)
                    .one();
            if (picture == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "未找到图片信息");
            }
            spaceId = picture.getSpaceId();
            // 公共图库图片:仅本人或管理员可操作,其他登录用户仅可查看
            if (spaceId == null) {
                if (picture.getUserId().equals(userId) || userService.isAdmin(loginUser)) {
                    return spaceUserAuthManager.getPermissionsByRole(SpaceRoleEnum.ADMIN.getValue());
                }
                return Collections.singletonList(SpaceUserPermissionConstant.PICTURE_VIEW);
            }
        }

        // 3. 通过 spaceId 定位空间
        if (spaceId != null) {
            Space space = spaceService.getById(spaceId);
            if (space == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "未找到空间信息");
            }
            if (space.getSpaceType() == SpaceTypeEnum.PRIVATE.getValue()) {
                // 私有空间,仅本人或管理员有权限
                if (space.getUserId().equals(userId) || userService.isAdmin(loginUser)) {
                    return spaceUserAuthManager.getPermissionsByRole(SpaceRoleEnum.ADMIN.getValue());
                }
                return new ArrayList<>();
            }
            // 团队空间,按数据库中的成员记录获取角色和权限
            SpaceUser spaceUser = spaceUserService.lambdaQuery()
                    .eq(SpaceUser::getSpaceId, spaceId)
                    .eq(SpaceUser::getUserId, userId)
                    .one();
            if (spaceUser == null) {
                return new ArrayList<>();
            }
            return spaceUserAuthManager.getPermissionsByRole(spaceUser.getSpaceRole());
        }

        // 4. 公共图库上传:没有 spaceId 的图片上传
        if (authContext.isPublicGalleryUpload()) {
            return spaceUserAuthManager.getPermissionsByRole(SpaceRoleEnum.ADMIN.getValue());
        }

        // 5. 其他无法定位资源的请求一律拒绝
        return new ArrayList<>();
    }

    /**
     * 本项目中不使用。返回一个账号所拥有的角色标识集合 (权限与角色可分开校验)
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        return new ArrayList<>();
    }

    /**
     * 从 Sa-Token Session 中获取登录用户信息
     */
    private User getLoginUserFromSession(Object loginId) {
        Object session = StpKit.SPACE.getSessionByLoginId(loginId);
        if (!(session instanceof cn.dev33.satoken.session.SaSession saSession)) {
            return null;
        }
        Object user = saSession.get(UserConstant.USER_LOGIN_STATE);
        return user instanceof User ? (User) user : null;
    }

    /**
     * 从请求中获取上下文对象
     * <p>
     * 注意: 只读取业务接口本身需要的资源 id,忽略请求体中任何 spaceUser/space/picture 实体字段,
     * 防止通过 authz context pollution 伪造管理员角色。
     */
    private SpaceUserAuthContext getAuthContextByRequest() {
        HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
        String contentType = request.getHeader(Header.CONTENT_TYPE.getValue());
        SpaceUserAuthContext authRequest = new SpaceUserAuthContext();
        // 获取请求参数
        if (contentType != null && contentType.toLowerCase().contains(ContentType.JSON.getValue())) {
            // 读取请求体(Hutool 的 ServletUtil 仍基于 javax.servlet,不兼容 Boot 3,直接使用 Jakarta API)
            String body;
            try {
                body = StreamUtils.copyToString(request.getInputStream(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new BusinessException(ErrorCode.SYSTEM_ERROR, "读取请求体失败");
            }
            // 用 Json 解析为 Map,只取已知的 id 字段,避免未知字段被映射
            Map<String, Object> bodyMap = parseJsonMap(body);
            if (bodyMap != null) {
                authRequest.setId(toLong(bodyMap.get("id")));
                authRequest.setSpaceId(toLong(bodyMap.get("spaceId")));
                authRequest.setSpaceUserId(toLong(bodyMap.get("spaceUserId")));
                authRequest.setPictureId(toLong(bodyMap.get("pictureId")));
            }
        } else {
            Map<String, String> paramMap = new HashMap<>();
            request.getParameterMap().forEach((k, v) -> paramMap.put(k, v.length > 0 ? v[0] : null));
            authRequest.setId(toLong(paramMap.get("id")));
            authRequest.setSpaceId(toLong(paramMap.get("spaceId")));
            authRequest.setSpaceUserId(toLong(paramMap.get("spaceUserId")));
            authRequest.setPictureId(toLong(paramMap.get("pictureId")));
        }
        // 根据请求路径区分 id 字段的含义
        Long id = authRequest.getId();
        if (ObjUtil.isNotNull(id)) {
            // 获取到请求路径的业务前缀,/api/picture/aaa?a=1
            String requestURI = request.getRequestURI();
            // 先替换掉上下文,剩下的就是前缀
            String partURI = requestURI.replace(contextPath + "/", "");
            // 获取前缀的第一个斜杠前的字符串
            String moduleName = StrUtil.subBefore(partURI, "/", false);
            switch (moduleName) {
                case "picture":
                    // 图片上传接口没有 id,这里只在有 id 时赋值
                    if (authRequest.getPictureId() == null) {
                        authRequest.setPictureId(id);
                    }
                    break;
                case "spaceUser":
                    if (authRequest.getSpaceUserId() == null) {
                        authRequest.setSpaceUserId(id);
                    }
                    break;
                case "space":
                    if (authRequest.getSpaceId() == null) {
                        authRequest.setSpaceId(id);
                    }
                    break;
                default:
            }
        }
        // 特殊处理: 图片上传到公共图库(没有 spaceId 也没有 id)
        String requestURI = request.getRequestURI();
        if (requestURI != null && requestURI.endsWith("/picture/upload")
                && authRequest.getSpaceId() == null && authRequest.getId() == null) {
            authRequest.setPublicGalleryUpload(true);
        }
        return authRequest;
    }

    /**
     * 安全解析 JSON 对象,失败或非对象返回 null
     */
    private Map<String, Object> parseJsonMap(String body) {
        if (StrUtil.isBlank(body)) {
            return null;
        }
        try {
            JSONObject jsonObject = JSONUtil.parseObj(body);
            return jsonObject;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 将任意对象安全转为 Long,失败返回 null
     */
    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            String str = String.valueOf(value).trim();
            if (str.isEmpty()) {
                return null;
            }
            return Long.valueOf(str);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 判断对象的所有字段是否为空
     */
    private boolean isAllFieldsNull(Object object) {
        if (object == null) {
            return true;
        }
        SpaceUserAuthContext ctx = (SpaceUserAuthContext) object;
        return ctx.getId() == null && ctx.getSpaceId() == null
                && ctx.getSpaceUserId() == null && ctx.getPictureId() == null
                && !ctx.isPublicGalleryUpload();
    }
}
