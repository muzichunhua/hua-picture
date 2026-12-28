package com.example.huapicturebackend.manager;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.RandomUtil;
import com.example.huapicturebackend.config.CosClientConfig;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.model.dto.picture.UploadPictureResult;
import com.qcloud.cos.model.PutObjectResult;
import com.qcloud.cos.model.ciModel.persistence.ImageInfo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import java.io.File;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

@Service
@Slf4j
public class FileManager {

    /**
     * 单张图片最大 20MB
     */
    private static final long MAX_FILE_SIZE = 20 * 1024 * 1024L;

    /**
     * 管理员单张图片最大 50MB(不受 20MB 限制)
     */
    private static final long ADMIN_MAX_FILE_SIZE = 50 * 1024 * 1024L;

    @Resource
    private CosClientConfig cosClientConfig;

    @Resource
    private CosManager cosManager;

    /**
     * 上传图片(普通用户单张不超过 20MB)
     *
     * @param multipartFile    文件
     * @param uploadPathPrefix 上传路径前缀
     * @return
     */
    public UploadPictureResult uploadPicture(MultipartFile multipartFile, String uploadPathPrefix) {
        return uploadPicture(multipartFile, uploadPathPrefix, false);
    }

    /**
     * 上传图片
     *
     * @param multipartFile    文件
     * @param uploadPathPrefix 上传路径前缀
     * @param isAdmin          是否管理员(管理员单张上限放宽到 50MB)
     * @return
     */
    public UploadPictureResult uploadPicture(MultipartFile multipartFile, String uploadPathPrefix, boolean isAdmin) {
        // 校验图片
        validPicture(multipartFile, isAdmin);
        // 图片上传地址
        String uuid = RandomUtil.randomString(16);
        String originFilename = multipartFile.getOriginalFilename();
        String uploadFilename = String.format("%s_%s.%s", DateUtil.formatDate(new Date()), uuid,
                FileUtil.getSuffix(originFilename));
        String uploadPath = String.format("/%s/%s", uploadPathPrefix, uploadFilename);
        File file = null;
        try {
            // 创建临时文件
            file = File.createTempFile(uploadPath, null);
            multipartFile.transferTo(file);
            // 上传图片
            PutObjectResult putObjectResult = cosManager.putPictureObject(uploadPath, file);
            ImageInfo imageInfo = putObjectResult.getCiUploadResult().getOriginalInfo().getImageInfo();
            // 封装返回结果
            UploadPictureResult uploadPictureResult = new UploadPictureResult();
            int picWidth = imageInfo.getWidth();
            int picHeight = imageInfo.getHeight();
            double picScale = NumberUtil.round(picWidth * 1.0 / picHeight, 2).doubleValue();
            uploadPictureResult.setPicName(FileUtil.mainName(originFilename));
            uploadPictureResult.setPicWidth(picWidth);
            uploadPictureResult.setPicHeight(picHeight);
            uploadPictureResult.setPicScale(picScale);
            uploadPictureResult.setPicFormat(imageInfo.getFormat());
            uploadPictureResult.setPicSize(FileUtil.size(file));
            uploadPictureResult.setUrl(cosClientConfig.getHost() + "/" + uploadPath);
            return uploadPictureResult;
        } catch (Exception e) {
            log.error("图片上传到对象存储失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "上传失败");
        } finally {
            this.deleteTempFile(file);
        }
    }

    /**
     * 删除图片的 COS 对象
     * <p>
     * 上传时开启了数据万象压缩,原图旁会多一个 `.webp` 变体对象和一个 `_thumb.webp` 缩略图对象,
     * 一并删除(删除不存在的对象无副作用)。
     *
     * @param pictureUrl 数据库中的完整 url
     */
    public void deletePictureObject(String pictureUrl) {
        if (pictureUrl == null || pictureUrl.isEmpty()) {
            return;
        }
        String hostPrefix = cosClientConfig.getHost() + "/";
        String key = pictureUrl.startsWith(hostPrefix) ? pictureUrl.substring(hostPrefix.length()) : pictureUrl;
        // 原图 + 数据万象压缩生成的 webp 变体 + 列表缩略图变体
        // (同路径,扩展名换成 .webp / _thumb.webp;实测规则,如 xxx.jpg -> xxx.webp)
        int dotIndex = key.lastIndexOf('.');
        String base = dotIndex > 0 ? key.substring(0, dotIndex) : key;
        String[] keys = {key, base + ".webp", base + "_thumb.webp"};
        for (String k : keys) {
            try {
                cosManager.deleteObject(k);
            } catch (Exception e) {
                log.error("删除 COS 对象失败, key = {}", k, e);
            }
        }
    }

    /**
     * 校验文件(普通用户单张不超过 20MB)
     *
     * @param multipartFile multipart 文件
     */
    public void validPicture(MultipartFile multipartFile) {
        validPicture(multipartFile, false);
    }

    /**
     * 校验文件
     *
     * @param multipartFile multipart 文件
     * @param isAdmin       是否管理员(管理员单张上限放宽到 50MB)
     */
    public void validPicture(MultipartFile multipartFile, boolean isAdmin) {
        ThrowUtils.throwIf(multipartFile == null, ErrorCode.PARAMS_ERROR, "文件不能为空");
        // 1. 校验文件大小(管理员单张上限放宽到 50MB)
        long fileSize = multipartFile.getSize();
        long maxSize = isAdmin ? ADMIN_MAX_FILE_SIZE : MAX_FILE_SIZE;
        ThrowUtils.throwIf(fileSize > maxSize, ErrorCode.PARAMS_ERROR,
                isAdmin ? "单张图片大小不能超过 50MB" : "单张图片大小不能超过 20MB");
        // 2. 校验文件后缀
        String fileSuffix = FileUtil.getSuffix(multipartFile.getOriginalFilename());
        if (fileSuffix != null) {
            fileSuffix = fileSuffix.toLowerCase();
        }
        // 允许上传的文件后缀
        final List<String> ALLOW_FORMAT_LIST = Arrays.asList("jpeg", "jpg", "png", "webp");
        ThrowUtils.throwIf(fileSuffix == null || !ALLOW_FORMAT_LIST.contains(fileSuffix),
                ErrorCode.PARAMS_ERROR, "文件类型错误");
        // 3. 校验文件内容魔数,防止伪造后缀的恶意文件被上传到 COS
        ThrowUtils.throwIf(!isAllowedImageMagic(multipartFile),
                ErrorCode.PARAMS_ERROR, "文件内容不是合法的图片格式");
    }

    /**
     * 通过文件头魔数判断是否为合法的 jpg / png / webp 图片
     */
    private boolean isAllowedImageMagic(MultipartFile multipartFile) {
        byte[] header = new byte[12];
        try (java.io.InputStream in = multipartFile.getInputStream()) {
            int read = in.read(header);
            if (read < 4) {
                return false;
            }
        } catch (java.io.IOException e) {
            log.error("读取上传文件头失败", e);
            return false;
        }
        // JPEG: FF D8 FF
        if ((header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
            return true;
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if ((header[0] & 0xFF) == 0x89 && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47) {
            return true;
        }
        // WEBP: RIFF....WEBP
        if (header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P') {
            return true;
        }
        return false;
    }

    /**
     * 删除临时文件
     */
    public void deleteTempFile(File file) {
        if (file == null) {
            return;
        }
        // 删除临时文件
        boolean deleteResult = file.delete();
        if (!deleteResult) {
            log.error("file delete error, filepath = {}", file.getAbsolutePath());
        }
    }

}
