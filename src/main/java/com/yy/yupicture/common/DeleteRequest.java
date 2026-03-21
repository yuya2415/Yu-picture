package com.yy.yupicture.common;

import lombok.Data;

import java.io.Serializable;

/**
 * 通用的删除请求
 *
 */
@Data
public class DeleteRequest implements Serializable {

    private long id;
    private static final long serialVersionUID = 1L;
}
