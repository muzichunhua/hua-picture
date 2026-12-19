package com.example.huapicturebackend.controller;

import com.example.huapicturebackend.annotation.AuthCheck;
import com.example.huapicturebackend.common.BaseResponse;
import com.example.huapicturebackend.common.ResultUtils;
import com.example.huapicturebackend.config.CosClientConfig;
import com.example.huapicturebackend.constant.UserConstant;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.manager.CosManager;
import com.example.huapicturebackend.model.entity.Picture;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.service.PictureService;
import com.example.huapicturebackend.service.UserService;
import com.qcloud.cos.model.COSObject;
import com.qcloud.cos.model.COSObjectInputStream;
import com.qcloud.cos.utils.IOUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.IOException;
import java.net.URLEncoder;

@RestController
@RequestMapping("/file")
@Slf4j
public class FileController {

    @Resource
    private CosManager cosManager;

    @Resource
    private CosClientConfig cosClientConfig;

    @Resource
    private PictureService pictureService;

    @Resource
    private UserService userService;

    /**
     * 测试文件上传(仅管理员)
     */
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @PostMapping("/test/uploadFile")
    public BaseResponse<String> testUploadFile(@RequestParam("file") MultipartFile multipartFile) {
        ThrowUtils.throwIf(multipartFile == null || multipartFile.isEmpty(), ErrorCode.PARAMS_ERROR);
        // 文件目录
        String fileName = multipartFile.getOriginalFilename();
        String filePath = String.format("/test/%s", fileName);
        File file = null;
        try {
            // MultipartFile 转临时文件(putObject 接收的是 java.io.File)
            file = File.createTempFile(filePath, null);
            multipartFile.transferTo(file);
            // 上传到 COS
            cosManager.putObject(cosClientConfig.getBucket(), filePath, file);
            // 返回可访问地址
            return ResultUtils.success( filePath);
        } catch (Exception e) {
            log.error("file upload error, filepath = " + filePath, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "上传失败");
        } finally {
            if (file != null) {
                // 删除临时文件
                boolean delete = file.delete();
                if (!delete) {
                    log.error("file delete error, filepath = {}", filePath);
                }
            }
        }
    }



    /**
     * 测试文件下载
     *
     * @param filepath 文件路径
     * @param response 响应对象
     */
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @GetMapping("/test/download/")
    public void testDownloadFile(@RequestParam("filepath") String filepath, HttpServletResponse response) throws IOException {
        COSObjectInputStream cosObjectInput = null;
        try {
            COSObject cosObject = cosManager.getObject(filepath);
            cosObjectInput = cosObject.getObjectContent();
            // 处理下载到的流
            byte[] bytes = IOUtils.toByteArray(cosObjectInput);
            // 设置响应头
            response.setContentType("application/octet-stream;charset=UTF-8");
            // 中文文件名URL编码，兼容Chrome、Edge、Firefox
            String encodedFileName = URLEncoder.encode(filepath, "UTF-8");
            response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + encodedFileName);
            // 写入响应
            response.getOutputStream().write(bytes);
            response.getOutputStream().flush();
        } catch (Exception e) {
            log.error("file download error, filepath = " + filepath, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "下载失败");
        } finally {
            if (cosObjectInput != null) {
                cosObjectInput.close();
            }
        }
    }

    /**
     * 下载图片(登录用户可用,按图片 id 下载)
     *
     * @param id       图片 id
     * @param response 响应对象
     */
    @GetMapping("/download")
    @AuthCheck(mustRole = UserConstant.DEFAULT_ROLE)
    public void downloadPicture(@RequestParam("id") long id, HttpServletRequest request, HttpServletResponse response) throws IOException {
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        Picture picture = pictureService.getById(id);
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);
        // 越权校验: 与 picture/get/vo 共用同一套查看权限校验(公共图库登录即可;空间图片按库中 spaceId 判权)
        User loginUser = userService.getLoginUser(request);
        pictureService.checkPictureViewPermission(picture, loginUser);
        // 从完整 URL 还原 COS 存储键
        String url = picture.getUrl();
        String hostPrefix = cosClientConfig.getHost() + "/";
        String key = url.startsWith(hostPrefix) ? url.substring(hostPrefix.length()) : url;
        COSObjectInputStream cosObjectInput = null;
        try {
            COSObject cosObject = cosManager.getObject(key);
            cosObjectInput = cosObject.getObjectContent();
            // 处理下载到的流
            byte[] bytes = IOUtils.toByteArray(cosObjectInput);
            // 设置响应头
            response.setContentType("application/octet-stream;charset=UTF-8");
            // 下载文件名:图片名称 + 格式,中文名 URL 编码,兼容 Chrome、Edge、Firefox
            String filename = picture.getPicFormat() != null
                    ? picture.getName() + "." + picture.getPicFormat()
                    : picture.getName();
            String encodedFileName = URLEncoder.encode(filename, "UTF-8");
            response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + encodedFileName);
            // 写入响应
            response.getOutputStream().write(bytes);
            response.getOutputStream().flush();
        } catch (Exception e) {
            log.error("picture download error, id = " + id, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "下载失败");
        } finally {
            if (cosObjectInput != null) {
                cosObjectInput.close();
            }
        }
    }

}
