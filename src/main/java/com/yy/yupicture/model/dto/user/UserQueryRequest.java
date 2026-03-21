package com.yy.yupicture.model.dto.user;

import com.yy.yupicture.common.PageRequest;
import lombok.Data;
import java.io.Serializable;


/**
 * 用户查询请求
 */

@Data
public class UserQueryRequest extends PageRequest implements Serializable {


    private static final long serialVersionUID = -7378990129001465205L;

    private Long id;
    private String userName;
    private String userAccount;
    private String userProfile;
    private String userRole;
}
