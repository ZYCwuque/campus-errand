package com.example.campuserrand.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 常用地址新增/编辑请求。
 *
 * 所属用户由当前登录 token 决定，前端不需要也不能传 userId。
 */
@Data
public class CommonAddressRequest {
    @NotBlank
    @Size(max = 64)
    private String name;
    @NotBlank
    @Size(max = 255)
    private String address;
    private BigDecimal latitude;
    private BigDecimal longitude;
    @Size(max = 64)
    private String contactName;
    @Size(max = 32)
    private String contactPhone;
    @Size(max = 255)
    private String remark;
    private Integer isDefault;
}
