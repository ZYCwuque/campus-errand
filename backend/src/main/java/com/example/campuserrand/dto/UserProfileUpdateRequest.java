package com.example.campuserrand.dto;

import lombok.Data;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 用户资料更新请求。
 *
 * 只允许更新当前登录用户自己的昵称、手机号、学号等基础资料。
 */
@Data
public class UserProfileUpdateRequest {
    @Size(min = 2, max = 20)
    private String nickname;
    @Pattern(regexp = "^$|^1\\d{10}$", message = "手机号格式不正确，请填写 11 位手机号")
    private String phone;
    @Size(max = 20)
    private String studentNo;
}
