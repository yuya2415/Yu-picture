package com.yy.yupicture.manager.upload;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpStatus;
import cn.hutool.http.HttpUtil;
import cn.hutool.http.Method;
import com.yy.yupicture.exception.ErrorCode;
import com.yy.yupicture.exception.MyException;
import com.yy.yupicture.exception.ThrowUtil;
import org.springframework.stereotype.Service;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.Arrays;
import java.util.List;

@Service
public class UrlPictureUpload extends PictureUploadTemplate{
    @Override
    protected void validPicture(Object source) {
        String fileUrl = (String) source;
        ThrowUtil.throwIf(StrUtil.isBlank(fileUrl), ErrorCode.PARAMS_ERROR, "图片url不能为空");
        //2.检验Url是否合法
        try {
            new URL(fileUrl);
        } catch (MalformedURLException e) {
            throw new MyException(ErrorCode.PARAMS_ERROR, "文件地址不合法");
        }
        //3.检验URL协议
        ThrowUtil.throwIf(!fileUrl.startsWith("http://") && !fileUrl.startsWith("https://"), ErrorCode.PARAMS_ERROR, "文件地址不支持");
        //4.发送Head建议文件是否存在
        HttpResponse response = null;
        try{
            response= HttpUtil.createRequest(Method.HEAD, fileUrl).execute();
            if(response.getStatus()!= HttpStatus.HTTP_OK)
                return;
            //5.检验文件类型
            String contentType = response.header("Content-Type");
            if (StrUtil.isNotBlank(contentType)) {
                // 允许的图片类型
                final List<String> ALLOW_CONTENT_TYPES = Arrays.asList("image/jpeg", "image/jpg", "image/png", "image/webp");
                ThrowUtil.throwIf(!ALLOW_CONTENT_TYPES.contains(contentType.toLowerCase()),
                        ErrorCode.PARAMS_ERROR, "文件类型错误");
            }

            //6.检验文件大小
            String contentLength = response.header("Content-Length");
            if(StrUtil.isNotBlank(contentLength))
                try {
                    ThrowUtil.throwIf(Integer.parseInt(contentLength) > 1024 * 1024 * 2, ErrorCode.PARAMS_ERROR, "文件大小不能超过2M");
                } catch (NumberFormatException e) {
                    throw new MyException(ErrorCode.PARAMS_ERROR, "文件大小格式错误");
                }

        }
        finally {
            if (response != null)
                response.close();
        }
    }

//    @Override
//    protected String getOriginFilename(Object inputSource) {
//        String url = (String) inputSource;
//        return FileUtil.mainName(url);
//    }
@Override
protected String getOriginFilename(Object inputSource) {
    String url = (String) inputSource;
    // 1. 提取 URL 路径最后一部分作为文件名（含查询参数）
    String fileName = FileUtil.getName(url);

    // 2. 去除查询参数（如果有）
    int queryIndex = fileName.indexOf('?');
    if (queryIndex > -1) {
        fileName = fileName.substring(0, queryIndex);
    }

    // 3. 清洗文件名：去除常见的尺寸后缀，如 _wh数字、_w数字、_h数字 等
    //    注意：需要保留扩展名，因此匹配后缀前要确保扩展名不被误删
    //    例如：0985.jpg_wh860 -> 0985.jpg
    //          image_1234.png_w800 -> image_1234.png
    //          photo_wh1200.jpg -> photo.jpg
    //    正则解释：
    //       (?:            # 非捕获分组
    //         _wh\d+       # _wh数字
    //         |_w\d+       # 或 _w数字
    //         |_h\d+       # 或 _h数字
    //       )
    //       (\.\w+)?       # 可选地捕获扩展名（被保留）
    //       注意：实际匹配时，我们需要将这类后缀整体删除，并保留扩展名部分。
    //       但文件名的扩展名可能已经在清洗过程中被包含，所以我们要使用正则定位到后缀并移除。
    // 更稳健的做法：匹配文件名末尾的 _wh数字 或 _w数字 或 _h数字，然后保留其后的扩展名（如果存在）。
    // 下面采用两步：先移除尺寸后缀，再确保扩展名正确。

    // 移除尺寸后缀（支持形如 .jpg_wh860 或 _wh860.jpg 两种形式，但多数是 .jpg_wh860）
    // 情况1: 扩展名后紧接尺寸后缀，如 .jpg_wh860 -> 删除 _wh860
    // 情况2: 尺寸后缀后跟扩展名，如 _wh860.jpg -> 删除 _wh860
    // 使用正则替换
    // 匹配 _wh数字、_w数字、_h数字，且这些后缀前可能有 '.' 或直接跟在主文件名后
    // 最终目标：将这样的后缀删除，使文件名恢复正常。

    // 正则：匹配以下模式之一：
    //   (\.\w+)?       - 可选扩展名部分（例如 .jpg）
    //   (_wh\d+|_w\d+|_h\d+) - 尺寸后缀
    //   (\.\w+)?       - 可选扩展名部分（可能出现在后缀之后）
    // 但我们只需移除尺寸后缀本身，保留其前后的扩展名（但通常扩展名只有一个）
    // 简单起见，直接匹配 _wh\d+ 或 _w\d+ 或 _h\d+ 并将其替换为空。
    fileName = fileName.replaceAll("(_wh\\d+|_w\\d+|_h\\d+)", "");

    // 4. 确保文件名不为空，并返回（仍保留扩展名）
    if (StrUtil.isBlank(fileName)) {
        // 兜底：使用 URL 的 MD5 或其他默认值
        fileName = RandomUtil.randomString(16);
    }

    return fileName;
}
    @Override
    protected void processFile(Object inputSource, File file) throws Exception {
        String url = (String) inputSource;
        HttpUtil.downloadFile(url, file);
    }
}
