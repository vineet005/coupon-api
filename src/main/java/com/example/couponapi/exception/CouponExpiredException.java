package com.example.couponapi.exception;

public class CouponExpiredException extends RuntimeException {
    public CouponExpiredException(Long id) {
        super("Coupon with id " + id + " has expired and cannot be applied.");
    }
}
