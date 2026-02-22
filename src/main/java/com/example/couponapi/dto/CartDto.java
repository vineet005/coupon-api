package com.example.couponapi.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.example.couponapi.model.CouponType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

public class CartDto {

    //Cart Input
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CartRequest {
        @NotNull
        @Valid
        private Cart cart;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Cart {
        @NotNull
        @Valid
        private List<CartItem> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CartItem {
        @NotNull
        @JsonProperty("product_id")
        private Long productId;

        @Min(value = 1, message = "Quantity must be at least 1")
        private int quantity;

        @Min(value = 0, message = "Price must be non-negative")
        private double price;
    }

    //Applicable Coupons Response
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ApplicableCouponsResponse {
        @JsonProperty("applicable_coupons")
        private List<ApplicableCoupon> applicableCoupons;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ApplicableCoupon {
        @JsonProperty("coupon_id")
        private Long couponId;

        private CouponType type;

        private double discount;
    }

    //Updated Cart Response
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdatedCartResponse {
        @JsonProperty("updated_cart")
        private UpdatedCart updatedCart;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdatedCart {
        private List<UpdatedCartItem> items;

        @JsonProperty("total_price")
        private double totalPrice;

        @JsonProperty("total_discount")
        private double totalDiscount;

        @JsonProperty("final_price")
        private double finalPrice;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdatedCartItem {
        @JsonProperty("product_id")
        private Long productId;

        private int quantity;

        private double price;

        @JsonProperty("total_discount")
        private double totalDiscount;
    }
}
