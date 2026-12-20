package com.example.campuserrand.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class OrderMessageRequest {
    private Long receiverId;

    @NotBlank
    @Size(max = 500)
    private String content;

    @Size(max = 16)
    private String messageType;
}
