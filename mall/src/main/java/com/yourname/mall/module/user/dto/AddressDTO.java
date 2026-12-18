package com.yourname.mall.module.user.dto;

import jakarta.validation.constraints.*;

public record AddressDTO(@NotBlank @Size(max=50) String receiver,
                      @NotBlank @Pattern(regexp="1[3-9][0-9]{9}",message="请输入有效手机号") String phone,
                      @NotBlank @Size(max=50) String province, @NotBlank @Size(max=50) String city,
                      @NotBlank @Size(max=50) String district, @NotBlank @Size(max=255) String detail) {}
