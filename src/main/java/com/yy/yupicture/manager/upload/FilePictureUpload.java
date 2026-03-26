package com.yy.yupicture.manager.upload;

import cn.hutool.core.io.FileUtil;
import com.yy.yupicture.exception.ErrorCode;
import com.yy.yupicture.exception.ThrowUtil;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.File;
import java.util.Arrays;
import java.util.List;
@Service
public class FilePictureUpload extends PictureUploadTemplate{

    @Override
    protected void validPicture(Object source) {
        MultipartFile multipartFile = (MultipartFile) source;
        ThrowUtil.throwIf(multipartFile == null, ErrorCode.PARAMS_ERROR, "上传文件不能为空");
        ThrowUtil.throwIf(multipartFile.getSize() > 1024 * 1024 * 2, ErrorCode.PARAMS_ERROR, "文件大小不能超过2M");
        final List<String> fileSuffixList = Arrays.asList("jpg", "jpeg", "png", "gif");
        ThrowUtil.throwIf(!fileSuffixList.contains(FileUtil.getSuffix(multipartFile.getOriginalFilename())), ErrorCode.PARAMS_ERROR, "文件格式错误");
    }

    @Override
    protected String getOriginFilename(Object inputSource) {
        MultipartFile multipartFile = (MultipartFile) inputSource;
        return multipartFile.getOriginalFilename();
    }

    @Override
    protected void processFile(Object inputSource, File file) throws Exception {
        MultipartFile multipartFile = (MultipartFile) inputSource;
        multipartFile.transferTo(file);
    }
}
