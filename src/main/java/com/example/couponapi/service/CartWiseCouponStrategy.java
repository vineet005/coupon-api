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

/**
 * Cart-Wise coupon strategy.
 *
 * Applies a percentage discount to the entire cart when the cart total
 * exceeds a specified threshold.
 *
 * Details schema:
 * {
 *   "threshold": 100.0,   // minimum cart total required
 *   "discount": 10.0      // percentage discount (0-100)
 * }
 *
 * Discount is distributed proportionally across all items.
 */
@Component
public class CartWiseCouponStrategy implements CouponStrategy {

    private final ObjectMapper objectMapper;

    public CartWiseCouponStrategy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public CouponType getType() {
        return CouponType.CART_WISE;
    }

    @Override
    public boolean isApplicable(Coupon coupon, List<CartDto.CartItem> items) {
        Map<String, Object> details = parseDetails(coupon.getDetails());
        double threshold = toDouble(details.get("threshold"));
        double cartTotal = computeCartTotal(items);
        return cartTotal > threshold;
    }

    @Override
    public double calculateDiscount(Coupon coupon, List<CartDto.CartItem> items) {
        Map<String, Object> details = parseDetails(coupon.getDetails());
        double discountPct = toDouble(details.get("discount"));
        double cartTotal = computeCartTotal(items);
        return round(cartTotal * discountPct / 100.0);
    }

    @Override
    public List<CartDto.UpdatedCartItem> applyDiscount(Coupon coupon, List<CartDto.CartItem> items) {
        Map<String, Object> details = parseDetails(coupon.getDetails());
        double discountPct = toDouble(details.get("discount"));
        double cartTotal = computeCartTotal(items);
        double totalDiscount = round(cartTotal * discountPct / 100.0);

        List<CartDto.UpdatedCartItem> updatedItems = new ArrayList<>();
        double remainingDiscount = totalDiscount;

        for (int i = 0; i < items.size(); i++) {
            CartDto.CartItem item = items.get(i);
            double itemTotal = item.getPrice() * item.getQuantity();

            double itemDiscount;
            if (i == items.size() - 1) {
                // Assign remaining discount to last item to avoid rounding drift
                itemDiscount = round(remainingDiscount);
            } else {
                // Proportional share of total discount
                itemDiscount = round(totalDiscount * (itemTotal / cartTotal));
                remainingDiscount -= itemDiscount;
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
    private double computeCartTotal(List<CartDto.CartItem> items) {
        return items.stream()
                .mapToDouble(i -> i.getPrice() * i.getQuantity())
                .sum();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseDetails(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid cart-wise coupon details: " + e.getMessage());
        }
    }

    private double toDouble(Object value) {
        if (value instanceof Number n) return n.doubleValue();
        throw new IllegalArgumentException("Expected numeric value, got: " + value);
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
