package com.example.couponapi.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.couponapi.dto.CartDto;
import com.example.couponapi.model.Coupon;
import com.example.couponapi.model.CouponType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CartWiseCouponStrategyTest {

    private CartWiseCouponStrategy strategy;

    @BeforeEach
    void setUp() {
        strategy = new CartWiseCouponStrategy(new ObjectMapper());
    }

    private Coupon buildCoupon(double threshold, double discount) {
        Coupon c = new Coupon();
        c.setType(CouponType.CART_WISE);
        c.setDetails(String.format("{\"threshold\": %f, \"discount\": %f}", threshold, discount));
        return c;
    }

    private CartDto.CartItem item(long id, int qty, double price) {
        return CartDto.CartItem.builder().productId(id).quantity(qty).price(price).build();
    }

    @Test
    @DisplayName("Applicable when cart total exceeds threshold")
    void applicable_whenCartTotalExceedsThreshold() {
        Coupon coupon = buildCoupon(100, 10);
        List<CartDto.CartItem> items = List.of(item(1, 3, 50)); // total = 150
        assertThat(strategy.isApplicable(coupon, items)).isTrue();
    }

    @Test
    @DisplayName("Not applicable when cart total equals threshold")
    void notApplicable_whenCartTotalEqualsThreshold() {
        Coupon coupon = buildCoupon(100, 10);
        List<CartDto.CartItem> items = List.of(item(1, 2, 50)); // total = 100 (not > 100)
        assertThat(strategy.isApplicable(coupon, items)).isFalse();
    }

    @Test
    @DisplayName("Not applicable when cart total is below threshold")
    void notApplicable_whenCartTotalBelowThreshold() {
        Coupon coupon = buildCoupon(100, 10);
        List<CartDto.CartItem> items = List.of(item(1, 1, 50)); // total = 50
        assertThat(strategy.isApplicable(coupon, items)).isFalse();
    }

    @Test
    @DisplayName("Calculates correct 10% discount on cart total of 400")
    void calculateDiscount_correctAmount() {
        Coupon coupon = buildCoupon(100, 10);
        List<CartDto.CartItem> items = List.of(
                item(1, 6, 50),  // 300
                item(2, 1, 30),  // 30
                item(3, 2, 35)   // 70
        ); // total = 400
        double discount = strategy.calculateDiscount(coupon, items);
        assertThat(discount).isEqualTo(40.0);
    }

    @Test
    @DisplayName("Apply distributes discount proportionally across items")
    void applyDiscount_proportionalDistribution() {
        Coupon coupon = buildCoupon(0, 10); // 10% off, no threshold
        List<CartDto.CartItem> items = List.of(
                item(1, 1, 100), // 100 → discount = 10
                item(2, 1, 100)  // 100 → discount = 10
        );
        List<CartDto.UpdatedCartItem> result = strategy.applyDiscount(coupon, items);
        double totalDiscount = result.stream().mapToDouble(CartDto.UpdatedCartItem::getTotalDiscount).sum();
        assertThat(totalDiscount).isEqualTo(20.0);
    }
}
