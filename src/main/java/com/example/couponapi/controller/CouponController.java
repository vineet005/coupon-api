package com.example.couponapi.controller;

import com.example.couponapi.dto.CartDto;
import com.example.couponapi.dto.CouponDto;
import com.example.couponapi.service.CouponService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CouponController {

    private final CouponService couponService;

    public CouponController(CouponService couponService) {
        this.couponService = couponService;
    }


    /**
     * POST /coupons
     * Create a new coupon.
     */
    @PostMapping("/coupons")
    public ResponseEntity<CouponDto.Response> createCoupon(
            @Valid @RequestBody CouponDto.CreateRequest request) {
        CouponDto.Response response = couponService.createCoupon(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * GET /coupons
     * Retrieve all coupons (including expired).
     */
    @GetMapping("/coupons")
    public ResponseEntity<List<CouponDto.Response>> getAllCoupons() {
        return ResponseEntity.ok(couponService.getAllCoupons());
    }

    /**
     * GET /coupons/{id}
     * Retrieve a specific coupon by ID.
     */
    @GetMapping("/coupons/{id}")
    public ResponseEntity<CouponDto.Response> getCouponById(@PathVariable Long id) {
        return ResponseEntity.ok(couponService.getCouponById(id));
    }

    /**
     * PUT /coupons/{id}
     * Update a specific coupon by ID.
     */
    @PutMapping("/coupons/{id}")
    public ResponseEntity<CouponDto.Response> updateCoupon(
            @PathVariable Long id,
            @Valid @RequestBody CouponDto.CreateRequest request) {
        return ResponseEntity.ok(couponService.updateCoupon(id, request));
    }

    /**
     * DELETE /coupons/{id}
     * Delete a specific coupon by ID.
     */
    @DeleteMapping("/coupons/{id}")
    public ResponseEntity<Void> deleteCoupon(@PathVariable Long id) {
        couponService.deleteCoupon(id);
        return ResponseEntity.noContent().build();
    }


    /**
     * POST /applicable-coupons
     * Fetch all applicable coupons for a given cart and calculate discount per coupon.
     */
    @PostMapping("/applicable-coupons")
    public ResponseEntity<CartDto.ApplicableCouponsResponse> getApplicableCoupons(
            @Valid @RequestBody CartDto.CartRequest request) {
        return ResponseEntity.ok(couponService.getApplicableCoupons(request));
    }

    /**
     * POST /apply-coupon/{id}
     * Apply a specific coupon to the cart and return the updated cart.
     */
    @PostMapping("/apply-coupon/{id}")
    public ResponseEntity<CartDto.UpdatedCartResponse> applyCoupon(
            @PathVariable Long id,
            @Valid @RequestBody CartDto.CartRequest request) {
        return ResponseEntity.ok(couponService.applyCoupon(id, request));
    }
}
