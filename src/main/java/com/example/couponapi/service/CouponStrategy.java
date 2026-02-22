package com.example.couponapi.service;

import com.example.couponapi.dto.CartDto;
import com.example.couponapi.model.Coupon;
import com.example.couponapi.model.CouponType;

import java.util.List;

/**
 * Strategy interface for coupon discount calculations.
 * Implement this interface to add support for new coupon types
 * without modifying existing code (Open/Closed Principle).
 */
public interface CouponStrategy {

    /**
     * Returns the coupon type this strategy handles.
     */
    CouponType getType();

    /**
     * Checks whether this coupon is applicable to the given cart.
     *
     * @param coupon  the coupon to check
     * @param items   cart items
     * @return true if the coupon can be applied
     */
    boolean isApplicable(Coupon coupon, List<CartDto.CartItem> items);

    /**
     * Calculates the total discount this coupon provides for the given cart.
     * Assumes isApplicable() returned true.
     *
     * @param coupon  the coupon to apply
     * @param items   cart items
     * @return total discount amount (non-negative)
     */
    double calculateDiscount(Coupon coupon, List<CartDto.CartItem> items);

    /**
     * Applies the coupon to the cart and returns updated items with individual discounts.
     * Assumes isApplicable() returned true.
     *
     * @param coupon  the coupon to apply
     * @param items   cart items
     * @return updated cart items with per-item discounts populated
     */
    List<CartDto.UpdatedCartItem> applyDiscount(Coupon coupon, List<CartDto.CartItem> items);
}
