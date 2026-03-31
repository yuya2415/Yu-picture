package com.yy.yupicture.model.vo;

import cn.hutool.json.JSONUtil;
import com.yy.yupicture.model.entity.Picture;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Data
public class PictureVO {
    private Long id;

    /**
     * 图片 url
     */
    private String url;

    /**
     * 图片名称
     */
    private String name;

    /**
     * 简介
     */
    private String introduction;

    /**
     * 分类
     */
    private String category;

    /**
     * 标签 (JSON 数组)
     */
    private List<String> tags;

    /**
     * 图片体积
     */
    private Long picSize;

    /**
     * 图片宽度
     */
    private Integer picWidth;

    /**
     * 图片高度
     */
    private Integer picHeight;

    /**
     * 图片宽高比例
     */
    private Double picScale;

    /**
     * 图片格式
     */
    private String picFormat;

    /**
     * 创建用户 id
     */
    private Long userId;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 编辑时间
     */
    private Date editTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    /**
     * 创建用户信息
     */
    private UserVO user;

    /**
     * 空间 id
     */
    private Long spaceId;

    /**
     * 缩略图 url
     */
    private String thumbnailUrl;

    /**
     * 图片颜色
     */
    private String picColor;

    /**
     * 权限列表
     */
    private  List<String> permissionList = new ArrayList<>();


    /**
     * Tag转换
     *
     * @param picture
     * @return  PictureVO
     */

    public static PictureVO objToVo(Picture picture) {
        if (picture == null) {
            return null;
        }
        PictureVO pictureVO = new PictureVO();
        BeanUtils.copyProperties(picture, pictureVO);
        pictureVO.setTags(JSONUtil.toList(picture.getTags(), String.class));
        pictureVO.setPicFormat(picture.getPicFormat());
        return pictureVO;
    }

    /**
     * 转换
     *
     * @param pictureVO
     * @return  Picture
     */
    public static Picture voToObj(PictureVO pictureVO) {
        if (pictureVO == null) {
            return null;
        }
        Picture picture = new Picture();
        BeanUtils.copyProperties(pictureVO, picture);
        picture.setTags(JSONUtil.toJsonStr(pictureVO.getTags()));
        picture.setPicFormat(pictureVO.getPicFormat());
        return picture;
    }




}
