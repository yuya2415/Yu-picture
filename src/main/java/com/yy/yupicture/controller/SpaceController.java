package com.yy.yupicture.controller;

import com.yy.yupicture.annotation.AuthCheck;
import com.yy.yupicture.common.BaseResponse;
import com.yy.yupicture.common.ResultUtil;
import com.yy.yupicture.constant.UserConstant;
import com.yy.yupicture.exception.ErrorCode;
import com.yy.yupicture.exception.MyException;
import com.yy.yupicture.exception.ThrowUtil;
import com.yy.yupicture.model.dto.space.SpaceUpdateRequest;
import com.yy.yupicture.model.entity.Space;
import com.yy.yupicture.model.enums.SpaceLevelEnum;
import com.yy.yupicture.model.vo.SpaceLevelVO;
import com.yy.yupicture.service.SpaceService;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@RestController
public class SpaceController {
    @Resource
    private SpaceService spaceService;
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updateSpace(@RequestBody SpaceUpdateRequest spaceUpdateRequest) {
        if (spaceUpdateRequest == null || spaceUpdateRequest.getId() <= 0) {
            throw new MyException(ErrorCode.PARAMS_ERROR);
        }
        // 将实体类和DTO进行转换
        Space space = new Space();
        BeanUtils.copyProperties(spaceUpdateRequest, space);
        // 自动填充数据
        spaceService.fillSpaceBySpaceLevel(space);
        // 数据校验
        spaceService.validateSpace(space, false);
        // 判断是否存在
        long id = spaceUpdateRequest.getId();
        Space oldSpace = spaceService.getById(id);
        ThrowUtil.throwIf(oldSpace == null, ErrorCode.NOT_FOUND_ERROR);
        // 操作数据库
        boolean result = spaceService.updateById(space);
        ThrowUtil.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtil.success(true);
    }
    @GetMapping("/list/level")
    public BaseResponse<List<SpaceLevelVO>> listSpaceLevel() {
        List<SpaceLevelVO> spaceLevelVOList = Arrays.stream(SpaceLevelEnum.values())
                .map(spaceLevelEnum -> new SpaceLevelVO(spaceLevelEnum.getCode(), spaceLevelEnum.getText(), spaceLevelEnum.getMaxCount(), spaceLevelEnum.getMaxSize()))
                .collect(Collectors.toList());
        return ResultUtil.success(spaceLevelVOList);
    }
}
