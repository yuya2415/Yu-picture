package com.yy.yupicture.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yy.yupicture.model.dto.space.SpaceAddRequest;
import com.yy.yupicture.model.dto.space.SpaceQueryRequest;
import com.yy.yupicture.model.entity.Space;
import com.baomidou.mybatisplus.extension.service.IService;
import com.yy.yupicture.model.entity.User;
import com.yy.yupicture.model.vo.SpaceVO;

import javax.servlet.http.HttpServletRequest;

/**
* @author 86177
* @description 针对表【space(空间)】的数据库操作Service
* @createDate 2026-03-27 12:42:05
*/
public interface SpaceService extends IService<Space> {

    void validateSpace(Space space, boolean add);

    void fillSpaceBySpaceLevel(Space space);

    long addSpace(SpaceAddRequest spaceAddRequest, User loginUser);

    void checkSpaceAuth(User loginUser, Space space);

    SpaceVO getSpaceVO(Space space, HttpServletRequest request);

    Page<SpaceVO> getSpaceVOPage(Page<Space> spacePage, HttpServletRequest request);

    QueryWrapper<Space> getQueryWrapper(SpaceQueryRequest spaceQueryRequest);
}
