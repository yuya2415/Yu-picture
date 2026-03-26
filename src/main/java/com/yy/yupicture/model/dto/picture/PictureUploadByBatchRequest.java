package com.yy.yupicture.model.dto.picture;

import lombok.Data;

@Data
/**
 * @description: 图片批量上传请求
 * @author: yangyu
 * @date: 2023/5/7 17:05
 */
public class PictureUploadByBatchRequest {
   private String searchText;
   private Integer count =5;
   private String  namePrefix;
}
