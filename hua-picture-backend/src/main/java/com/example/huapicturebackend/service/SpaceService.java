package com.example.huapicturebackend.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.huapicturebackend.model.dto.space.SpaceAddRequest;
import com.example.huapicturebackend.model.dto.space.SpaceQueryRequest;
import com.example.huapicturebackend.model.entity.Space;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.vo.SpaceVO;

import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

/**
* @author TR
* @description 针对表【space(空间)】的数据库操作Service
* @createDate 2026-11-04
*/
public interface SpaceService extends IService<Space> {

    /**
     * 创建空间
     *
     * @param spaceAddRequest 创建空间请求
     * @param loginUser       登录用户
     * @return 新空间 id
     */
    long addSpace(SpaceAddRequest spaceAddRequest, User loginUser);

    /**
     * 校验空间
     *
     * @param space 空间
     * @param add   是否为创建时检验
     */
    void validSpace(Space space, boolean add);

    /**
     * 获取空间包装类(单条)
     *
     * @param space   空间
     * @param request 请求
     * @return 包装类
     */
    SpaceVO getSpaceVO(Space space, HttpServletRequest request);

    /**
     * 分页查询当前用户可见的空间:自己创建的空间 + 自己加入的团队空间
     *
     * @param spaceQueryRequest 查询条件(会忽略其中的 userId 字段)
     * @param current           页码
     * @param size              每页大小
     * @param loginUserId       当前登录用户 id
     * @param memberSpaceIds    当前用户加入的团队空间 id 列表
     * @return 空间分页封装
     */
    Page<SpaceVO> listSpaceVOByPageForUser(SpaceQueryRequest spaceQueryRequest, long current, long size,
                                           Long loginUserId, List<Long> memberSpaceIds);

    /**
     * 获取空间包装类(分页)
     *
     * @param spacePage 分页结果
     * @param request   请求
     * @return 分页包装类
     */
    Page<SpaceVO> getSpaceVOPage(Page<Space> spacePage, HttpServletRequest request);

    /**
     * 获取查询对象
     *
     * @param spaceQueryRequest 查询请求
     * @return 查询对象
     */
    QueryWrapper<Space> getQueryWrapper(SpaceQueryRequest spaceQueryRequest);

    /**
     * 根据空间级别填充空间对象
     *
     * @param space 空间
     */
    void fillSpaceBySpaceLevel(Space space);

    /**
     * 校验空间权限
     *
     * @param loginUser 登录用户
     * @param space     空间
     */
    void checkSpaceAuth(User loginUser, Space space);

    /**
     * 删除空间(级联删除空间内全部图片记录并清理 COS 对象,同时移除团队成员)
     *
     * @param spaceId   空间 id
     * @param loginUser 登录用户
     */
    void deleteSpace(long spaceId, User loginUser);
}
