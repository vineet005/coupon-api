package com.example.couponapi.service;

import com.example.couponapi.config.CouponMapper;
import com.example.couponapi.dto.CartDto;
import com.example.couponapi.dto.CouponDto;
import com.example.couponapi.exception.CouponExpiredException;
import com.example.couponapi.exception.CouponNotFoundException;
import com.example.couponapi.exception.CouponNotApplicableException;
import com.example.couponapi.model.Coupon;
import com.example.couponapi.model.CouponType;
import com.example.couponapi.repository.CouponRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class CouponService {

    private static final Logger log = LoggerFactory.getLogger(CouponService.class);

    private final CouponRepository couponRepository;
    private final CouponMapper couponMapper;

    /**
     * Strategy registry: maps CouponType → CouponStrategy.
     * New strategies are auto-registered via Spring DI (just implement CouponStrategy).
     */
    private final Map<CouponType, CouponStrategy> strategyRegistry;

    public CouponService(
            CouponRepository couponRepository,
            CouponMapper couponMapper,
            List<CouponStrategy> strategies
    ) {
        this.couponRepository = couponRepository;
        this.couponMapper = couponMapper;
        this.strategyRegistry = strategies.stream()
                .collect(Collectors.toMap(CouponStrategy::getType, Function.identity()));
        log.info("Registered coupon strategies: {}", strategyRegistry.keySet());
    }

    //CRUD
    public CouponDto.Response createCoupon(CouponDto.CreateRequest request) {
        validateCouponDetails(request.getType(), request.getDetails());

        Coupon coupon = Coupon.builder()
                .type(request.getType())
                .details(couponMapper.serializeDetails(request.getDetails()))
                .expirationDate(request.getExpirationDate())
                .build();

        Coupon saved = couponRepository.save(coupon);
        log.info("Created coupon id={} type={}", saved.getId(), saved.getType());
        return couponMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CouponDto.Response> getAllCoupons() {
        return couponRepository.findAll().stream()
                .map(couponMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CouponDto.Response getCouponById(Long id) {
        return couponMapper.toResponse(findCouponOrThrow(id));
    }

    public CouponDto.Response updateCoupon(Long id, CouponDto.CreateRequest request) {
        Coupon existing = findCouponOrThrow(id);
        validateCouponDetails(request.getType(), request.getDetails());

        existing.setType(request.getType());
        existing.setDetails(couponMapper.serializeDetails(request.getDetails()));
        existing.setExpirationDate(request.getExpirationDate());

        Coupon saved = couponRepository.save(existing);
        log.info("Updated coupon id={}", id);
        return couponMapper.toResponse(saved);
    }

    public void deleteCoupon(Long id) {
        findCouponOrThrow(id); // ensure it exists
        couponRepository.deleteById(id);
        log.info("Deleted coupon id={}", id);
    }

    //Coupon Application
    @Transactional(readOnly = true)
    public CartDto.ApplicableCouponsResponse getApplicableCoupons(CartDto.CartRequest request) {
        List<CartDto.CartItem> items = request.getCart().getItems();
        validateCartItems(items);

        List<Coupon> activeCoupons = couponRepository.findAllActive(LocalDateTime.now());
        List<CartDto.ApplicableCoupon> applicable = new ArrayList<>();

        for (Coupon coupon : activeCoupons) {
            CouponStrategy strategy = strategyRegistry.get(coupon.getType());
            if (strategy == null) {
                log.warn("No strategy registered for coupon type: {}", coupon.getType());
                continue;
            }
            try {
                if (strategy.isApplicable(coupon, items)) {
                    double discount = strategy.calculateDiscount(coupon, items);
                    applicable.add(CartDto.ApplicableCoupon.builder()
                            .couponId(coupon.getId())
                            .type(coupon.getType())
                            .discount(discount)
                            .build());
                }
            } catch (Exception e) {
                log.warn("Error evaluating coupon id={}: {}", coupon.getId(), e.getMessage());
            }
        }

        log.debug("Found {} applicable coupons out of {} total", applicable.size(), activeCoupons.size());
        return CartDto.ApplicableCouponsResponse.builder()
                .applicableCoupons(applicable)
                .build();
    }

    @Transactional(readOnly = true)
    public CartDto.UpdatedCartResponse applyCoupon(Long couponId, CartDto.CartRequest request) {
        Coupon coupon = findCouponOrThrow(couponId);

        if (coupon.isExpired()) {
            throw new CouponExpiredException(couponId);
        }

        List<CartDto.CartItem> items = request.getCart().getItems();
        validateCartItems(items);

        CouponStrategy strategy = strategyRegistry.get(coupon.getType());
        if (strategy == null) {
            throw new CouponNotApplicableException(
                    "No strategy registered for coupon type: " + coupon.getType());
        }

        if (!strategy.isApplicable(coupon, items)) {
            throw new CouponNotApplicableException(
                    "Coupon id=" + couponId + " is not applicable to the current cart.");
        }

        List<CartDto.UpdatedCartItem> updatedItems = strategy.applyDiscount(coupon, items);

        double totalPrice = items.stream()
                .mapToDouble(i -> i.getPrice() * i.getQuantity())
                .sum();
        double totalDiscount = updatedItems.stream()
                .mapToDouble(CartDto.UpdatedCartItem::getTotalDiscount)
                .sum();
        double finalPrice = Math.max(0, totalPrice - totalDiscount);

        return CartDto.UpdatedCartResponse.builder()
                .updatedCart(CartDto.UpdatedCart.builder()
                        .items(updatedItems)
                        .totalPrice(round(totalPrice))
                        .totalDiscount(round(totalDiscount))
                        .finalPrice(round(finalPrice))
                        .build())
                .build();
    }

    //Validation
    private void validateCouponDetails(CouponType type, Map<String, Object> details) {
        switch (type) {
            case CART_WISE -> {
                requireKey(details, "threshold", "Cart-wise coupon requires 'threshold'");
                requireKey(details, "discount", "Cart-wise coupon requires 'discount'");
                double discount = toDouble(details.get("discount"));
                if (discount <= 0 || discount > 100) {
                    throw new IllegalArgumentException("Discount must be between 0 and 100");
                }
                double threshold = toDouble(details.get("threshold"));
                if (threshold < 0) {
                    throw new IllegalArgumentException("Threshold must be non-negative");
                }
            }
            case PRODUCT_WISE -> {
                requireKey(details, "product_id", "Product-wise coupon requires 'product_id'");
                requireKey(details, "discount", "Product-wise coupon requires 'discount'");
                double discount = toDouble(details.get("discount"));
                if (discount <= 0 || discount > 100) {
                    throw new IllegalArgumentException("Discount must be between 0 and 100");
                }
            }
            case BXGY -> {
                requireKey(details, "buy_products", "BxGy coupon requires 'buy_products'");
                requireKey(details, "get_products", "BxGy coupon requires 'get_products'");
                if (!(details.get("buy_products") instanceof List<?> buy) || buy.isEmpty()) {
                    throw new IllegalArgumentException("'buy_products' must be a non-empty list");
                }
                if (!(details.get("get_products") instanceof List<?> get) || get.isEmpty()) {
                    throw new IllegalArgumentException("'get_products' must be a non-empty list");
                }
            }
        }
    }

    private void validateCartItems(List<CartDto.CartItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Cart must contain at least one item");
        }
    }

    private void requireKey(Map<String, Object> map, String key, String message) {
        if (!map.containsKey(key) || map.get(key) == null) {
            throw new IllegalArgumentException(message);
        }
    }

    private double toDouble(Object value) {
        if (value instanceof Number n) return n.doubleValue();
        throw new IllegalArgumentException("Expected numeric value, got: " + value);
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private Coupon findCouponOrThrow(Long id) {
        return couponRepository.findById(id)
                .orElseThrow(() -> new CouponNotFoundException(id));
    }
}
