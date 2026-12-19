package com.example.huapicturebackend.service.impl;

import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.manager.FileManager;
import com.example.huapicturebackend.manager.auth.SpaceUserAuthManager;
import com.example.huapicturebackend.manager.auth.model.SpaceUserPermissionConstant;
import com.example.huapicturebackend.mapper.PictureMapper;
import com.example.huapicturebackend.model.dto.picture.PictureUploadRequest;
import com.example.huapicturebackend.model.entity.Picture;
import com.example.huapicturebackend.model.entity.Space;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.enums.SpaceTypeEnum;
import com.example.huapicturebackend.service.SpaceService;
import com.example.huapicturebackend.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 校验上传换图(id 分支)必须先做图片所有权校验
 */
@ExtendWith(MockitoExtension.class)
class PictureServiceUploadPermissionTest {

    @Mock
    private PictureMapper pictureMapper;

    @Mock
    private FileManager fileManager;

    @Mock
    private UserService userService;

    @Mock
    private SpaceService spaceService;

    @Mock
    private SpaceUserAuthManager spaceUserAuthManager;

    private PictureServiceImpl pictureService;

    private User attacker;

    @BeforeEach
    void setUp() {
        pictureService = new PictureServiceImpl();
        ReflectionTestUtils.setField(pictureService, "baseMapper", pictureMapper);
        ReflectionTestUtils.setField(pictureService, "fileManager", fileManager);
        ReflectionTestUtils.setField(pictureService, "userService", userService);
        ReflectionTestUtils.setField(pictureService, "spaceService", spaceService);
        ReflectionTestUtils.setField(pictureService, "spaceUserAuthManager", spaceUserAuthManager);

        attacker = new User();
        attacker.setId(200L);
    }

    @Test
    void reuploadOthersPublicPictureRejectedBeforeFileValidation() {
        Picture othersPicture = new Picture();
        othersPicture.setId(10L);
        othersPicture.setUserId(100L);
        othersPicture.setSpaceId(null);
        when(pictureMapper.selectById(10L)).thenReturn(othersPicture);

        PictureUploadRequest req = new PictureUploadRequest();
        req.setId(10L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> pictureService.uploadPicture(null, req, attacker));

        assertEquals(ErrorCode.NO_AUTH_ERROR.getCode(), ex.getCode());
        verify(fileManager, never()).uploadPicture(any(), any());
    }

    @Test
    void reuploadOthersPublicPictureWithAttackerSpaceRejectedByOwnershipFirst() {
        Picture othersPicture = new Picture();
        othersPicture.setId(10L);
        othersPicture.setUserId(100L);
        othersPicture.setSpaceId(null);
        when(pictureMapper.selectById(10L)).thenReturn(othersPicture);

        PictureUploadRequest req = new PictureUploadRequest();
        req.setId(10L);
        req.setSpaceId(999L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> pictureService.uploadPicture(null, req, attacker));

        assertEquals(ErrorCode.NO_AUTH_ERROR.getCode(), ex.getCode());
        verify(fileManager, never()).uploadPicture(any(), any());
    }

    @Test
    void reuploadSpacePictureWithoutEditPermissionRejected() {
        Picture picture = new Picture();
        picture.setId(11L);
        picture.setUserId(100L);
        picture.setSpaceId(9L);
        Space space = new Space();
        space.setId(9L);
        space.setSpaceType(SpaceTypeEnum.TEAM.getValue());
        when(pictureMapper.selectById(11L)).thenReturn(picture);
        when(spaceService.getById(9L)).thenReturn(space);
        // 被移出团队空间后权限列表为空
        when(spaceUserAuthManager.getPermissionList(space, attacker)).thenReturn(Collections.emptyList());

        PictureUploadRequest req = new PictureUploadRequest();
        req.setId(11L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> pictureService.uploadPicture(null, req, attacker));

        assertEquals(ErrorCode.NO_AUTH_ERROR.getCode(), ex.getCode());
        verify(fileManager, never()).uploadPicture(any(), any());
    }
}
