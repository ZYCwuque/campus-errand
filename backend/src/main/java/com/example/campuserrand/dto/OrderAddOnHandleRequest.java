package com.example.campuserrand.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class OrderAddOnHandleRequest {
    @NotBlank
    @Size(max = 16)
    private String action;

    @Size(max = 300)
    private String remark;
}
