package com.example.couponapi.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.example.couponapi.model.CouponType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;


public class CouponDto {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateRequest {
        @NotNull(message = "Coupon type is required")
        private CouponType type;

        @NotNull(message = "Coupon details are required")
        private Map<String, Object> details;

        @JsonProperty("expiration_date")
        private LocalDateTime expirationDate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Response {
        private Long id;
        private CouponType type;
        private Map<String, Object> details;

        @JsonProperty("expiration_date")
        private LocalDateTime expirationDate;

        @JsonProperty("created_at")
        private LocalDateTime createdAt;

        @JsonProperty("updated_at")
        private LocalDateTime updatedAt;

        private boolean expired;
    }
}
