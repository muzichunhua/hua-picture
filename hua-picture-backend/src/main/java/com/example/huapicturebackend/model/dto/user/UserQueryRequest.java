package com.example.huapicturebackend.model.dto.user;

import com.example.huapicturebackend.common.PageRequest;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

import lombok.Data;

/**
 * 用户查询请求
 * */
@EqualsAndHashCode(callSuper = true)
@Data
public class UserQueryRequest extends PageRequest implements Serializable {

    /**
     * id
     */
    private Long id;
    /**
     * 用户名称
     */
    private String userName;
    /**
     * 用户账号
     */
    private String userAccount;
    /**
     * 用户简介
     */
    private String userProfile;
    /**
     * 用户角色：user/admin
     */
    private String userRole;

    private static final long serialVersionUID = 1L;

}
