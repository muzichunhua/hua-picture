package com.example.huapicturebackend.service.impl;

import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.manager.auth.SpaceUserAuthManager;
import com.example.huapicturebackend.model.entity.Picture;
import com.example.huapicturebackend.model.entity.Space;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.enums.SpaceTypeEnum;
import com.example.huapicturebackend.service.SpaceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 校验 picture/get/vo 与 file/download 共用的查看权限逻辑
 */
@ExtendWith(MockitoExtension.class)
class PictureServiceViewPermissionTest {

    @Mock
    private SpaceService spaceService;

    @Mock
    private SpaceUserAuthManager spaceUserAuthManager;

    @InjectMocks
    private PictureServiceImpl pictureService;

    private User loginUser;

    @BeforeEach
    void setUp() {
        loginUser = new User();
        loginUser.setId(100L);
        ReflectionTestUtils.setField(pictureService, "spaceService", spaceService);
        ReflectionTestUtils.setField(pictureService, "spaceUserAuthManager", spaceUserAuthManager);
    }

    @Test
    void publicPictureAllowedForAnyLoginUser() {
        Picture picture = new Picture();
        picture.setId(1L);
        picture.setSpaceId(null);

        Space space = pictureService.checkPictureViewPermission(picture, loginUser);

        assertNull(space);
        verify(spaceService, never()).getById(any());
    }

    @Test
    void spacePictureChecksDatabaseSpaceViewPermission() {
        Long spaceId = 9L;
        Picture picture = new Picture();
        picture.setId(2L);
        picture.setSpaceId(spaceId);
        Space space = new Space();
        space.setId(spaceId);
        space.setSpaceType(SpaceTypeEnum.TEAM.getValue());
        when(spaceService.getById(spaceId)).thenReturn(space);

        Space result = pictureService.checkPictureViewPermission(picture, loginUser);

        assertSame(space, result);
        verify(spaceUserAuthManager).checkSpaceViewPermission(space, loginUser);
    }

    @Test
    void removedTeamMemberIsRejected() {
        Long spaceId = 9L;
        Picture picture = new Picture();
        picture.setId(3L);
        picture.setSpaceId(spaceId);
        Space space = new Space();
        space.setId(spaceId);
        when(spaceService.getById(spaceId)).thenReturn(space);
        doThrow(new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权访问该团队空间"))
                .when(spaceUserAuthManager).checkSpaceViewPermission(space, loginUser);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> pictureService.checkPictureViewPermission(picture, loginUser));
        assertEquals(ErrorCode.NO_AUTH_ERROR.getCode(), ex.getCode());
    }

    @Test
    void missingSpaceIsRejected() {
        Long spaceId = 404L;
        Picture picture = new Picture();
        picture.setId(4L);
        picture.setSpaceId(spaceId);
        when(spaceService.getById(spaceId)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> pictureService.checkPictureViewPermission(picture, loginUser));
        assertEquals(ErrorCode.NOT_FOUND_ERROR.getCode(), ex.getCode());
    }
}
