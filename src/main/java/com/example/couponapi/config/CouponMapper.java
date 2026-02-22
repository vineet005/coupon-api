package com.example.couponapi.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.couponapi.dto.CouponDto;
import com.example.couponapi.model.Coupon;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class CouponMapper {

    private final ObjectMapper objectMapper;

    public CouponMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public CouponDto.Response toResponse(Coupon coupon) {
        return CouponDto.Response.builder()
                .id(coupon.getId())
                .type(coupon.getType())
                .details(parseDetails(coupon.getDetails()))
                .expirationDate(coupon.getExpirationDate())
                .createdAt(coupon.getCreatedAt())
                .updatedAt(coupon.getUpdatedAt())
                .expired(coupon.isExpired())
                .build();
    }

    public String serializeDetails(Map<String, Object> details) {
        try {
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Failed to serialize coupon details: " + e.getMessage());
        }
    }

    public Map<String, Object> parseDetails(String detailsJson) {
        try {
            return objectMapper.readValue(detailsJson, new TypeReference<>() {});
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Failed to parse coupon details: " + e.getMessage());
        }
    }
}
