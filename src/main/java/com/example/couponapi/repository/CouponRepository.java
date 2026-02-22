package com.example.couponapi.repository;

import com.example.couponapi.model.Coupon;
import com.example.couponapi.model.CouponType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CouponRepository extends JpaRepository<Coupon, Long> {

    List<Coupon> findByType(CouponType type);

    /**
     * Retrieve all non-expired coupons (includes coupons with no expiration date).
     */
    @Query("SELECT c FROM Coupon c WHERE c.expirationDate IS NULL OR c.expirationDate > :now")
    List<Coupon> findAllActive(LocalDateTime now);

    /**
     * Retrieve all non-expired coupons by type.
     */
    @Query("SELECT c FROM Coupon c WHERE c.type = :type AND (c.expirationDate IS NULL OR c.expirationDate > :now)")
    List<Coupon> findActiveByType(CouponType type, LocalDateTime now);
}
