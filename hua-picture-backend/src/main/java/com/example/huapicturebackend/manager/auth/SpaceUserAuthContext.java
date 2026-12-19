package com.example.huapicturebackend.manager.auth;

import lombok.Data;

/**
 * SpaceUserAuthContext
 * 表示用户在特定空间内的授权上下文,包括关联的图片、空间和用户信息
 * <p>
 * 安全约束: 该对象只允许包含从请求中解析出的资源标识(数字 id)和布尔标记,
 * 严禁包含实体对象(picture/space/spaceUser)等可被客户端伪造的字段,
 * 否则攻击者可在请求体里塞入 spaceUser.spaceRole=admin 绕过鉴权。
 */
@Data
public class SpaceUserAuthContext {

    /**
     * 临时参数,不同请求对应的 id 可能不同
     */
    private Long id;

    /**
     * 图片 ID
     */
    private Long pictureId;

    /**
     * 空间 ID
     */
    private Long spaceId;

    /**
     * 空间用户 ID
     */
    private Long spaceUserId;

    /**
     * 是否属于公开图库上传(无 spaceId 的图片上传)
     */
    private boolean publicGalleryUpload;
}
