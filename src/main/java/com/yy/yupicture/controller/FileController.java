package com.yy.yupicture.controller;

import com.qcloud.cos.model.COSObject;
import com.qcloud.cos.model.COSObjectInputStream;
import com.qcloud.cos.utils.IOUtils;
import com.yy.yupicture.annotation.AuthCheck;
import com.yy.yupicture.common.BaseResponse;
import com.yy.yupicture.common.ResultUtil;
import com.yy.yupicture.constant.UserConstant;
import com.yy.yupicture.exception.ErrorCode;
import com.yy.yupicture.exception.MyException;
import com.yy.yupicture.manager.CosManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;

@Slf4j
@Deprecated
@RestController("/file")
public class FileController {
    @Resource
    private CosManager cosManager;
    /**
    * 文件上传
    * @param file
    * @return
    */
    @PostMapping("/upload")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<String> uploadFile(@RequestPart("file")MultipartFile  file) throws IOException {
        //1.确定文件目录
         String fileName = file.getOriginalFilename();
         String key = "yupicture/" + fileName;
         File  newFile = null;
        try {
            //2.创建临时文件
            newFile =File.createTempFile(key,null);
            file.transferTo(newFile);
            //3.上传文件
            cosManager.putObject(key,newFile);
            return ResultUtil.success(key);
        } catch (Exception e) {
            log.error("文件上传失败：{},路径"+key,e);
            throw new MyException(ErrorCode.SYSTEM_ERROR,"上传失败");
        }
        finally {
            if (newFile != null) {
                //删除临时文件
             boolean delete = newFile.delete();
                 if (!delete) {
                    log.error("删除临时文件失败");
                }
            }
        }
    }

    /**
     * 文件下载
     * @param key
     * @param response
     * @return
     */
    @PostMapping("/download")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public void downLoadFile(String key, HttpServletResponse  response) throws IOException {

        InputStream cosObjectInput = null;
        try {
            //1.获取文件流
            COSObject cosObject = cosManager.getObject(key);
            cosObjectInput = cosObject.getObjectContent();
            byte[] bytes = IOUtils.toByteArray(cosObjectInput);
            //2.设置响应头
            response.setContentType("application/octet-stream;charest=UTF-8");
            response.setHeader("Content-Disposition", "attachment;filename=" + key);
            //3.写入响应
            response.getOutputStream().write(bytes);
        } catch (Exception e) {
            log.error("download error,path:{}" + key, e);
            throw new MyException(ErrorCode.SYSTEM_ERROR);
        } finally {
            if(cosObjectInput != null) cosObjectInput.close();
        }

    }


}
