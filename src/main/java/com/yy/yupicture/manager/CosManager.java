package com.yy.yupicture.manager;

import cn.hutool.core.io.FileUtil;
import com.qcloud.cos.COSClient;
import com.qcloud.cos.model.COSObject;
import com.qcloud.cos.model.GetObjectRequest;
import com.qcloud.cos.model.PutObjectRequest;
import com.qcloud.cos.model.PutObjectResult;
import com.qcloud.cos.model.ciModel.persistence.PicOperations;
import com.yy.yupicture.config.COSClientConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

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
     * 上传图片 并获取图片基本信息 使用前需要开通数据万象 ；对图片进行略缩处理
     * @param key
     * @param file
     * @return
     */
  public PutObjectResult putPictureObject(String key, File  file){
        PutObjectRequest putObjectRequest = new PutObjectRequest(cosClientConfig.getBucket(), key, file);

        PicOperations  picOperations = new PicOperations();
        //1.返回原图信息
        picOperations.setIsPicInfo(1);
           //2.设置图片处理规则,图片压缩（webp格式），压缩图
        List<PicOperations.Rule> rules = new ArrayList<>();
        String webpKey= FileUtil.mainName(key)+".webp";
        PicOperations.Rule compressedRule = new PicOperations.Rule();
        compressedRule.setFileId(webpKey);
        compressedRule.setRule("imageMogr2/format/webp");
        compressedRule.setBucket(cosClientConfig.getBucket());
        rules.add(compressedRule);
        //3.略缩图处理,仅对大于20kb的图片进行处理
      if(FileUtil.size( file)>2*1024)
      {PicOperations.Rule thumbnailRule = new PicOperations.Rule();
        thumbnailRule.setBucket(cosClientConfig.getBucket());
        thumbnailRule.setFileId(FileUtil.mainName(key)+"_thumbnail."+FileUtil.getSuffix(key));
           //缩放规则，thumbnail/<<width>x<height>>/ 如果大于原图宽高，则不处理
        thumbnailRule.setRule(String.format("imageMogr2/thumbnail/%sx%s>",128,128));
        rules.add(thumbnailRule);}
        //4.设置图片处理参数
        picOperations.setRules(rules);
        putObjectRequest.setPicOperations(picOperations);
        return  cosClient.putObject(putObjectRequest);

  }

  /**
   * 删除文件
   * @param key
   */
  public void deleteObject(String key){
      cosClient.deleteObject(cosClientConfig.getBucket(), key);
  }


}
