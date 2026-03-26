package com.yy.yupicture.manager;

import com.qcloud.cos.COSClient;
import com.qcloud.cos.model.COSObject;
import com.qcloud.cos.model.GetObjectRequest;
import com.qcloud.cos.model.PutObjectRequest;
import com.qcloud.cos.model.PutObjectResult;
import com.qcloud.cos.model.ciModel.persistence.PicOperations;
import com.qcloud.cos.utils.IOUtils;
import com.yy.yupicture.config.COSClientConfig;
import com.yy.yupicture.exception.ErrorCode;
import com.yy.yupicture.exception.MyException;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.annotations.Select;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
@Slf4j
@Component
public class CosManager {
    @Resource
    private COSClientConfig cosClientConfig;

    @Resource
    private COSClient cosClient;

    /**
     * 上传文件
     * @param key 唯一键
     * @param file
     * @return
     */
    public PutObjectResult putObject(String key, File file){
        PutObjectRequest putObjectRequest = new PutObjectRequest(cosClientConfig.getBucket(), key, file);
        return  cosClient.putObject(putObjectRequest);
    }

    /**
     * 获取文件
     * @param key
     * @return
     */
    public COSObject getObject(String key) throws IOException {
        GetObjectRequest getObjectRequest = new GetObjectRequest(cosClientConfig.getBucket(), key);
        return cosClient.getObject(getObjectRequest);
    }

    /**
     * 上传图片 并获取图片基本信息 使用前需要开通数据万象
     * @param key
     * @param file
     * @return
     */
  public PutObjectResult putPictureObject(String key, File  file){
        PutObjectRequest putObjectRequest = new PutObjectRequest(cosClientConfig.getBucket(), key, file);

        PicOperations  picOperations = new PicOperations();
        //1.返回原图信息
        picOperations.setIsPicInfo(1);
        //2.设置图片处理参数
        putObjectRequest.setPicOperations(picOperations);
        return  cosClient.putObject(putObjectRequest);

  }


}
