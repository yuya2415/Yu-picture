package com.yy.yupicture.manager;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpStatus;
import cn.hutool.http.HttpUtil;
import cn.hutool.http.Method;
import com.qcloud.cos.COSClient;
import com.qcloud.cos.model.COSObject;
import com.qcloud.cos.model.GetObjectRequest;
import com.qcloud.cos.model.PutObjectRequest;
import com.qcloud.cos.model.PutObjectResult;
import com.qcloud.cos.model.ciModel.persistence.ImageInfo;
import com.yy.yupicture.common.ResultUtil;
import com.yy.yupicture.config.COSClientConfig;
import com.yy.yupicture.exception.ErrorCode;
import com.yy.yupicture.exception.MyException;
import com.yy.yupicture.exception.ThrowUtil;
import com.yy.yupicture.model.dto.file.UploadPictureResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.text.DateFormat;
import java.util.Date;

/**
 * 基于CosManager的文件通用代码,封装了上传图片的逻辑, 偏向业务
 *
 */

@Slf4j
@Deprecated // 废弃
@Service
public class FileManager {
    @Resource
    private COSClientConfig cosClientConfig;

    @Resource
    private CosManager cosManager;

    public UploadPictureResult uploadPicture(MultipartFile multipartFile, String uploadPathPrefix) {
        {
            //1.校验图片
            validPicture(multipartFile);
            //2.自己拼接文件名，让文件更安全
            String uuid = RandomUtil.randomString(16);
            String uploadFileName = String.format("%s_%s.%s", DateUtil.formatDate(new Date()), uuid, FileUtil.getSuffix(multipartFile.getOriginalFilename()));
            //3.上传文件地址
            String key = String.format("/%s/%s", uploadPathPrefix, uploadFileName);
            //4.上传文件
            File newFile = null;
            try {
                //2.创建临时文件
                newFile = File.createTempFile(key, null);
                multipartFile.transferTo(newFile);
                //3.上传文件
                PutObjectResult putObjectResult = cosManager.putPictureObject(key, newFile);//这个是自定义类的方法，注意方法的返回的对象
                //获取图片信息对象
                ImageInfo imageInfo = putObjectResult.getCiUploadResult().getOriginalInfo().getImageInfo();
                int picWidth = imageInfo.getWidth();
                int picHeight = imageInfo.getHeight();
                Double picScale = NumberUtil.round(picWidth * 1.0 / picHeight, 2).doubleValue();
                //封装返回结果 使用Hutool工具类的FileUtil和图片信息对象
                UploadPictureResult uploadPictureResult = new UploadPictureResult();
                uploadPictureResult.setUrl(cosClientConfig.getHost() + "/" + key);
                uploadPictureResult.setName(FileUtil.mainName(multipartFile.getOriginalFilename()));
                uploadPictureResult.setPicSize(FileUtil.size(newFile));
                uploadPictureResult.setPicWidth(picWidth);
                uploadPictureResult.setPicHeight(picHeight);
                uploadPictureResult.setPicScale(picScale);
                uploadPictureResult.setPicFormat(FileUtil.extName(multipartFile.getOriginalFilename()));
                return uploadPictureResult;
            } catch (Exception e) {
                log.error("文件上传失败：{},路径" + key, e);
                throw new MyException(ErrorCode.SYSTEM_ERROR, "上传失败");
            } finally {
                deleteTempFile(newFile);
            }
        }
    }

    /**
      * 通过图片url上传图片
      * @param fileUrl
      * @param uploadPathPrefix
      * @return
      */
     public UploadPictureResult uploadPictureByUrl(String fileUrl, String uploadPathPrefix) {
        // 校验图片
        // validPicture(multipartFile);
        validPicture(fileUrl);

        // 拿信息拼接文件名和上传地址
        String uuid = RandomUtil.randomString(16);
        // String originFilename = multipartFile.getOriginalFilename();
        String originFilename = FileUtil.mainName(fileUrl);
        String key = String.format("%s_%s.%s", DateUtil.formatDate(new Date()), uuid, FileUtil.getSuffix(originFilename));
        String uploadPath = String.format("/%s/%s", uploadPathPrefix, key);

        File newFile = null;
        try {
            // 创建临时文件
            newFile = File.createTempFile(uploadPath, null);
            HttpUtil.downloadFile(fileUrl, newFile);
            // 上传图片
            PutObjectResult putObjectResult = cosManager.putPictureObject(key, newFile);//这个是自定义类的方法，注意方法的返回的对象
            //解析并保存图片信息
            ImageInfo imageInfo = putObjectResult.getCiUploadResult().getOriginalInfo().getImageInfo();
            int picWidth = imageInfo.getWidth();
            int picHeight = imageInfo.getHeight();
            Double picScale = NumberUtil.round(picWidth * 1.0 / picHeight, 2).doubleValue();
            //封装返回结果 使用Hutool工具类的FileUtil和图片信息对象
            UploadPictureResult uploadPictureResult = new UploadPictureResult();
            uploadPictureResult.setUrl(cosClientConfig.getHost() + "/" + key);
            uploadPictureResult.setName(FileUtil.mainName(originFilename));
            uploadPictureResult.setPicSize(FileUtil.size(newFile));
            uploadPictureResult.setPicWidth(picWidth);
            uploadPictureResult.setPicHeight(picHeight);
            uploadPictureResult.setPicScale(picScale);
            uploadPictureResult.setPicFormat(FileUtil.extName(originFilename));
            return uploadPictureResult;

        } catch (Exception e) {
            log.error("图片上传到对象存储失败", e);
            throw new MyException(ErrorCode.SYSTEM_ERROR, "上传失败");
        } finally {
            deleteTempFile(newFile);
        }

    }


     /**
      * 校验图片
      * @param multipartFile
      */
     public void validPicture(MultipartFile multipartFile){
        //1.检验文件是否存在与大小
         ThrowUtil.throwIf(multipartFile == null, ErrorCode.PARAMS_ERROR, "上传文件不能为空");
         ThrowUtil.throwIf(multipartFile.getSize() > 1024 * 1024 * 2, ErrorCode.PARAMS_ERROR, "文件大小不能超过2M");
         //2.检验文件类型
         String fileSuffix = FileUtil.getSuffix(multipartFile.getOriginalFilename());
         ThrowUtil.throwIf(!fileSuffix.matches("(png)|(jpg)|(jpeg)|(gif)|(webp)"), ErrorCode.PARAMS_ERROR, "文件类型错误");

     }

     /**
      * 校验图片URL
      * @param fileUrl
      */
     public void validPicture(String fileUrl){
        //1.检验文件是否存在与大小
         ThrowUtil.throwIf(StrUtil.isBlank(fileUrl), ErrorCode.PARAMS_ERROR, "文件地址不能为空");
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
             if(StrUtil.isNotBlank(contentType))
                 ThrowUtil.throwIf(!contentType.matches("(image/png)|(image/jpg)|(image/jpeg)|(image/gif)|(image/webp)"), ErrorCode.PARAMS_ERROR, "文件类型错误");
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
     /**
      * 删除临时文件
      * @param file
      */
     public static void deleteTempFile(File file) {
        if (file != null) {
           return;
        }
         boolean delete = file.delete();
         if (!delete) {
             log.error("delete file error ,path:"+file.getAbsolutePath());
         }
     }







}



