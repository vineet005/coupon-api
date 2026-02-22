package com.example.couponapi.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.couponapi.dto.CartDto;
import com.example.couponapi.model.Coupon;
import com.example.couponapi.model.CouponType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Product-Wise coupon strategy.
 *
 * Applies a percentage discount to a specific product in the cart.
 *
 * Details schema:
 * {
 *   "product_id": 1,    // the target product
 *   "discount": 20.0    // percentage discount (0-100)
 * }
 *
 * The discount applies to ALL units of the matching product in the cart.
 * Only one product_id can be targeted per coupon; create multiple coupons
 * if you need to target multiple products independently.
 */
@Component
public class ProductWiseCouponStrategy implements CouponStrategy {

    private final ObjectMapper objectMapper;

    public ProductWiseCouponStrategy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public CouponType getType() {
        return CouponType.PRODUCT_WISE;
    }

    @Override
    public boolean isApplicable(Coupon coupon, List<CartDto.CartItem> items) {
        Map<String, Object> details = parseDetails(coupon.getDetails());
        long targetProductId = toLong(details.get("product_id"));
        return findItem(items, targetProductId).isPresent();
    }

    @Override
    public double calculateDiscount(Coupon coupon, List<CartDto.CartItem> items) {
        Map<String, Object> details = parseDetails(coupon.getDetails());
        long targetProductId = toLong(details.get("product_id"));
        double discountPct = toDouble(details.get("discount"));

        return findItem(items, targetProductId)
                .map(item -> round(item.getPrice() * item.getQuantity() * discountPct / 100.0))
                .orElse(0.0);
    }

    @Override
    public List<CartDto.UpdatedCartItem> applyDiscount(Coupon coupon, List<CartDto.CartItem> items) {
        Map<String, Object> details = parseDetails(coupon.getDetails());
        long targetProductId = toLong(details.get("product_id"));
        double discountPct = toDouble(details.get("discount"));

        List<CartDto.UpdatedCartItem> updatedItems = new ArrayList<>();
        for (CartDto.CartItem item : items) {
            double itemDiscount = 0.0;
            if (item.getProductId().equals(targetProductId)) {
                itemDiscount = round(item.getPrice() * item.getQuantity() * discountPct / 100.0);
            }
            updatedItems.add(CartDto.UpdatedCartItem.builder()
                    .productId(item.getProductId())
                    .quantity(item.getQuantity())
                    .price(item.getPrice())
                    .totalDiscount(itemDiscount)
                    .build());
        }
        return updatedItems;
    }

    //Helpers
    private Optional<CartDto.CartItem> findItem(List<CartDto.CartItem> items, long productId) {
        return items.stream()
                .filter(i -> i.getProductId().equals(productId))
                .findFirst();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseDetails(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid product-wise coupon details: " + e.getMessage());
        }
    }

    private long toLong(Object value) {
        if (value instanceof Number n) return n.longValue();
        throw new IllegalArgumentException("Expected numeric value, got: " + value);
    }

    private double toDouble(Object value) {
        if (value instanceof Number n) return n.doubleValue();
        throw new IllegalArgumentException("Expected numeric value, got: " + value);
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
