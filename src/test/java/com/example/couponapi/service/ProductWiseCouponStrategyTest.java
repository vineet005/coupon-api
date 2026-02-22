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

class ProductWiseCouponStrategyTest {

    private ProductWiseCouponStrategy strategy;

    @BeforeEach
    void setUp() {
        strategy = new ProductWiseCouponStrategy(new ObjectMapper());
    }

    private Coupon buildCoupon(long productId, double discount) {
        Coupon c = new Coupon();
        c.setType(CouponType.PRODUCT_WISE);
        c.setDetails(String.format("{\"product_id\": %d, \"discount\": %f}", productId, discount));
        return c;
    }

    private CartDto.CartItem item(long id, int qty, double price) {
        return CartDto.CartItem.builder().productId(id).quantity(qty).price(price).build();
    }

    @Test
    @DisplayName("Applicable when target product is in cart")
    void applicable_whenProductInCart() {
        Coupon coupon = buildCoupon(1, 20);
        assertThat(strategy.isApplicable(coupon, List.of(item(1, 2, 50)))).isTrue();
    }

    @Test
    @DisplayName("Not applicable when target product is absent from cart")
    void notApplicable_whenProductAbsent() {
        Coupon coupon = buildCoupon(99, 20);
        assertThat(strategy.isApplicable(coupon, List.of(item(1, 2, 50)))).isFalse();
    }

    @Test
    @DisplayName("Calculates 20% discount on all units of target product")
    void calculateDiscount_allUnitsDiscounted() {
        Coupon coupon = buildCoupon(1, 20);
        // Product 1: 3 units at 50 each = 150, 20% off = 30
        List<CartDto.CartItem> items = List.of(item(1, 3, 50), item(2, 2, 30));
        assertThat(strategy.calculateDiscount(coupon, items)).isEqualTo(30.0);
    }

    @Test
    @DisplayName("Only the target product receives a discount")
    void applyDiscount_onlyTargetProductDiscounted() {
        Coupon coupon = buildCoupon(1, 20);
        List<CartDto.CartItem> items = List.of(item(1, 3, 50), item(2, 2, 30));
        List<CartDto.UpdatedCartItem> result = strategy.applyDiscount(coupon, items);

        CartDto.UpdatedCartItem discountedItem = result.stream()
                .filter(i -> i.getProductId() == 1L)
                .findFirst().orElseThrow();
        CartDto.UpdatedCartItem otherItem = result.stream()
                .filter(i -> i.getProductId() == 2L)
                .findFirst().orElseThrow();

        assertThat(discountedItem.getTotalDiscount()).isEqualTo(30.0);
        assertThat(otherItem.getTotalDiscount()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Discount is 0 when product not in cart (isApplicable should have caught this)")
    void calculateDiscount_returnsZero_whenProductAbsent() {
        Coupon coupon = buildCoupon(99, 20);
        double discount = strategy.calculateDiscount(coupon, List.of(item(1, 2, 50)));
        assertThat(discount).isEqualTo(0.0);
    }
}
