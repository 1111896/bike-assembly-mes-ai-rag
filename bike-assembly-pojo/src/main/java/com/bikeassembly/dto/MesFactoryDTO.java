package com.bikeassembly.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class MesFactoryDTO {
    @NotBlank @Size(max = 64) private String factoryCode;
    @NotBlank @Size(max = 128) private String factoryName;
    @DecimalMin("-90") @DecimalMax("90") private BigDecimal latitude;
    @DecimalMin("-180") @DecimalMax("180") private BigDecimal longitude;
    @Size(max = 1) private String status = "0";
}
