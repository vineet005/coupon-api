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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CouponServiceTest {

    @Mock
    private CouponRepository couponRepository;

    @Mock
    private CouponMapper couponMapper;

    @Mock
    private CouponStrategy cartWiseStrategy;

    @Mock
    private CouponStrategy productWiseStrategy;

    private CouponService couponService;

    private Coupon buildCoupon(Long id, CouponType type) {
        Coupon coupon = new Coupon();
        coupon.setId(id);
        coupon.setType(type);
        coupon.setDetails("{\"threshold\": 100, \"discount\": 10}");
        return coupon;
    }

    private Coupon buildExpiredCoupon(Long id) {
        Coupon coupon = buildCoupon(id, CouponType.CART_WISE);
        coupon.setExpirationDate(LocalDateTime.now().minusDays(1));
        return coupon;
    }

    private CouponDto.CreateRequest buildCartWiseRequest() {
        return CouponDto.CreateRequest.builder()
                .type(CouponType.CART_WISE)
                .details(Map.of("threshold", 100, "discount", 10))
                .build();
    }

    private CouponDto.CreateRequest buildProductWiseRequest() {
        return CouponDto.CreateRequest.builder()
                .type(CouponType.PRODUCT_WISE)
                .details(Map.of("product_id", 1, "discount", 20))
                .build();
    }

    private CouponDto.CreateRequest buildBxGyRequest() {
        return CouponDto.CreateRequest.builder()
                .type(CouponType.BXGY)
                .details(Map.of(
                        "buy_products", List.of(Map.of("product_id", 1, "quantity", 2)),
                        "get_products", List.of(Map.of("product_id", 2, "quantity", 1))
                ))
                .build();
    }

    private CouponDto.Response buildCouponResponse(Long id, CouponType type) {
        return CouponDto.Response.builder()
                .id(id)
                .type(type)
                .details(Map.of("threshold", 100, "discount", 10))
                .build();
    }

    private CartDto.CartRequest buildCartRequest() {
        return CartDto.CartRequest.builder()
                .cart(CartDto.Cart.builder()
                        .items(List.of(
                                CartDto.CartItem.builder().productId(1L).quantity(3).price(50.0).build()
                        ))
                        .build())
                .build();
    }


    @BeforeEach
    void setUp() {
        given(cartWiseStrategy.getType()).willReturn(CouponType.CART_WISE);
        given(productWiseStrategy.getType()).willReturn(CouponType.PRODUCT_WISE);

        couponService = new CouponService(
                couponRepository,
                couponMapper,
                List.of(cartWiseStrategy, productWiseStrategy)
        );
    }


    @Test
    @DisplayName("createCoupon: saves and returns cart-wise coupon")
    void createCoupon_cartWise_success() {
        CouponDto.CreateRequest request = buildCartWiseRequest();
        Coupon saved = buildCoupon(1L, CouponType.CART_WISE);
        CouponDto.Response expected = buildCouponResponse(1L, CouponType.CART_WISE);

        given(couponMapper.serializeDetails(any())).willReturn("{\"threshold\":100,\"discount\":10}");
        given(couponRepository.save(any())).willReturn(saved);
        given(couponMapper.toResponse(saved)).willReturn(expected);

        CouponDto.Response result = couponService.createCoupon(request);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getType()).isEqualTo(CouponType.CART_WISE);
        verify(couponRepository).save(any());
    }

    @Test
    @DisplayName("createCoupon: saves and returns product-wise coupon")
    void createCoupon_productWise_success() {
        CouponDto.CreateRequest request = buildProductWiseRequest();
        Coupon saved = buildCoupon(2L, CouponType.PRODUCT_WISE);
        CouponDto.Response expected = buildCouponResponse(2L, CouponType.PRODUCT_WISE);

        given(couponMapper.serializeDetails(any())).willReturn("{\"product_id\":1,\"discount\":20}");
        given(couponRepository.save(any())).willReturn(saved);
        given(couponMapper.toResponse(saved)).willReturn(expected);

        CouponDto.Response result = couponService.createCoupon(request);

        assertThat(result.getId()).isEqualTo(2L);
        assertThat(result.getType()).isEqualTo(CouponType.PRODUCT_WISE);
    }

    @Test
    @DisplayName("createCoupon: saves and returns bxgy coupon")
    void createCoupon_bxgy_success() {
        CouponDto.CreateRequest request = buildBxGyRequest();
        Coupon saved = buildCoupon(3L, CouponType.BXGY);
        CouponDto.Response expected = buildCouponResponse(3L, CouponType.BXGY);

        given(couponMapper.serializeDetails(any())).willReturn("{}");
        given(couponRepository.save(any())).willReturn(saved);
        given(couponMapper.toResponse(saved)).willReturn(expected);

        CouponDto.Response result = couponService.createCoupon(request);

        assertThat(result.getId()).isEqualTo(3L);
    }

    @Test
    @DisplayName("createCoupon: throws when cart-wise discount is 0")
    void createCoupon_cartWise_invalidDiscount_zero() {
        CouponDto.CreateRequest request = CouponDto.CreateRequest.builder()
                .type(CouponType.CART_WISE)
                .details(Map.of("threshold", 100, "discount", 0))
                .build();

        assertThatThrownBy(() -> couponService.createCoupon(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Discount must be between 0 and 100");
    }

    @Test
    @DisplayName("createCoupon: throws when cart-wise discount exceeds 100")
    void createCoupon_cartWise_invalidDiscount_over100() {
        CouponDto.CreateRequest request = CouponDto.CreateRequest.builder()
                .type(CouponType.CART_WISE)
                .details(Map.of("threshold", 100, "discount", 110))
                .build();

        assertThatThrownBy(() -> couponService.createCoupon(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Discount must be between 0 and 100");
    }

    @Test
    @DisplayName("createCoupon: throws when cart-wise threshold is negative")
    void createCoupon_cartWise_negativeThreshold() {
        CouponDto.CreateRequest request = CouponDto.CreateRequest.builder()
                .type(CouponType.CART_WISE)
                .details(Map.of("threshold", -1, "discount", 10))
                .build();

        assertThatThrownBy(() -> couponService.createCoupon(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Threshold must be non-negative");
    }

    @Test
    @DisplayName("createCoupon: throws when cart-wise missing threshold key")
    void createCoupon_cartWise_missingThreshold() {
        CouponDto.CreateRequest request = CouponDto.CreateRequest.builder()
                .type(CouponType.CART_WISE)
                .details(Map.of("discount", 10))
                .build();

        assertThatThrownBy(() -> couponService.createCoupon(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("threshold");
    }

    @Test
    @DisplayName("createCoupon: throws when cart-wise missing discount key")
    void createCoupon_cartWise_missingDiscount() {
        CouponDto.CreateRequest request = CouponDto.CreateRequest.builder()
                .type(CouponType.CART_WISE)
                .details(Map.of("threshold", 100))
                .build();

        assertThatThrownBy(() -> couponService.createCoupon(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("discount");
    }

    @Test
    @DisplayName("createCoupon: throws when product-wise missing product_id")
    void createCoupon_productWise_missingProductId() {
        CouponDto.CreateRequest request = CouponDto.CreateRequest.builder()
                .type(CouponType.PRODUCT_WISE)
                .details(Map.of("discount", 20))
                .build();

        assertThatThrownBy(() -> couponService.createCoupon(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("product_id");
    }

    @Test
    @DisplayName("createCoupon: throws when product-wise discount is invalid")
    void createCoupon_productWise_invalidDiscount() {
        CouponDto.CreateRequest request = CouponDto.CreateRequest.builder()
                .type(CouponType.PRODUCT_WISE)
                .details(Map.of("product_id", 1, "discount", 0))
                .build();

        assertThatThrownBy(() -> couponService.createCoupon(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Discount must be between 0 and 100");
    }

    @Test
    @DisplayName("createCoupon: throws when bxgy missing buy_products")
    void createCoupon_bxgy_missingBuyProducts() {
        CouponDto.CreateRequest request = CouponDto.CreateRequest.builder()
                .type(CouponType.BXGY)
                .details(Map.of("get_products", List.of(Map.of("product_id", 1, "quantity", 1))))
                .build();

        assertThatThrownBy(() -> couponService.createCoupon(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("buy_products");
    }

    @Test
    @DisplayName("createCoupon: throws when bxgy buy_products is empty list")
    void createCoupon_bxgy_emptyBuyProducts() {
        CouponDto.CreateRequest request = CouponDto.CreateRequest.builder()
                .type(CouponType.BXGY)
                .details(Map.of(
                        "buy_products", List.of(),
                        "get_products", List.of(Map.of("product_id", 1, "quantity", 1))
                ))
                .build();

        assertThatThrownBy(() -> couponService.createCoupon(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("buy_products");
    }

    @Test
    @DisplayName("createCoupon: throws when bxgy get_products is empty list")
    void createCoupon_bxgy_emptyGetProducts() {
        CouponDto.CreateRequest request = CouponDto.CreateRequest.builder()
                .type(CouponType.BXGY)
                .details(Map.of(
                        "buy_products", List.of(Map.of("product_id", 1, "quantity", 1)),
                        "get_products", List.of()
                ))
                .build();

        assertThatThrownBy(() -> couponService.createCoupon(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("get_products");
    }


    @Test
    @DisplayName("getAllCoupons: returns mapped list of all coupons")
    void getAllCoupons_returnsMappedList() {
        Coupon c1 = buildCoupon(1L, CouponType.CART_WISE);
        Coupon c2 = buildCoupon(2L, CouponType.PRODUCT_WISE);
        given(couponRepository.findAll()).willReturn(List.of(c1, c2));
        given(couponMapper.toResponse(c1)).willReturn(buildCouponResponse(1L, CouponType.CART_WISE));
        given(couponMapper.toResponse(c2)).willReturn(buildCouponResponse(2L, CouponType.PRODUCT_WISE));

        List<CouponDto.Response> result = couponService.getAllCoupons();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getId()).isEqualTo(1L);
        assertThat(result.get(1).getId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("getAllCoupons: returns empty list when no coupons exist")
    void getAllCoupons_empty() {
        given(couponRepository.findAll()).willReturn(List.of());

        List<CouponDto.Response> result = couponService.getAllCoupons();

        assertThat(result).isEmpty();
    }


    @Test
    @DisplayName("getCouponById: returns coupon when found")
    void getCouponById_found() {
        Coupon coupon = buildCoupon(1L, CouponType.CART_WISE);
        CouponDto.Response expected = buildCouponResponse(1L, CouponType.CART_WISE);
        given(couponRepository.findById(1L)).willReturn(Optional.of(coupon));
        given(couponMapper.toResponse(coupon)).willReturn(expected);

        CouponDto.Response result = couponService.getCouponById(1L);

        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("getCouponById: throws CouponNotFoundException when not found")
    void getCouponById_notFound() {
        given(couponRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> couponService.getCouponById(999L))
                .isInstanceOf(CouponNotFoundException.class)
                .hasMessageContaining("999");
    }


    @Test
    @DisplayName("updateCoupon: updates and returns coupon")
    void updateCoupon_success() {
        Coupon existing = buildCoupon(1L, CouponType.CART_WISE);
        CouponDto.CreateRequest request = buildCartWiseRequest();
        CouponDto.Response expected = buildCouponResponse(1L, CouponType.CART_WISE);

        given(couponRepository.findById(1L)).willReturn(Optional.of(existing));
        given(couponMapper.serializeDetails(any())).willReturn("{\"threshold\":100,\"discount\":10}");
        given(couponRepository.save(existing)).willReturn(existing);
        given(couponMapper.toResponse(existing)).willReturn(expected);

        CouponDto.Response result = couponService.updateCoupon(1L, request);

        assertThat(result.getId()).isEqualTo(1L);
        verify(couponRepository).save(existing);
    }

    @Test
    @DisplayName("updateCoupon: throws CouponNotFoundException when coupon does not exist")
    void updateCoupon_notFound() {
        given(couponRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> couponService.updateCoupon(999L, buildCartWiseRequest()))
                .isInstanceOf(CouponNotFoundException.class);
    }


    @Test
    @DisplayName("deleteCoupon: deletes coupon successfully")
    void deleteCoupon_success() {
        Coupon coupon = buildCoupon(1L, CouponType.CART_WISE);
        given(couponRepository.findById(1L)).willReturn(Optional.of(coupon));

        couponService.deleteCoupon(1L);

        verify(couponRepository).deleteById(1L);
    }

    @Test
    @DisplayName("deleteCoupon: throws CouponNotFoundException when not found")
    void deleteCoupon_notFound() {
        given(couponRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> couponService.deleteCoupon(999L))
                .isInstanceOf(CouponNotFoundException.class);

        verify(couponRepository, never()).deleteById(any());
    }


    @Test
    @DisplayName("getApplicableCoupons: returns applicable coupons with discount")
    void getApplicableCoupons_returnsApplicable() {
        Coupon coupon = buildCoupon(1L, CouponType.CART_WISE);
        CartDto.CartRequest request = buildCartRequest();

        given(couponRepository.findAllActive(any())).willReturn(List.of(coupon));
        given(cartWiseStrategy.isApplicable(eq(coupon), any())).willReturn(true);
        given(cartWiseStrategy.calculateDiscount(eq(coupon), any())).willReturn(15.0);

        CartDto.ApplicableCouponsResponse result = couponService.getApplicableCoupons(request);

        assertThat(result.getApplicableCoupons()).hasSize(1);
        assertThat(result.getApplicableCoupons().get(0).getCouponId()).isEqualTo(1L);
        assertThat(result.getApplicableCoupons().get(0).getDiscount()).isEqualTo(15.0);
    }

    @Test
    @DisplayName("getApplicableCoupons: excludes non-applicable coupons")
    void getApplicableCoupons_excludesNonApplicable() {
        Coupon coupon = buildCoupon(1L, CouponType.CART_WISE);
        CartDto.CartRequest request = buildCartRequest();

        given(couponRepository.findAllActive(any())).willReturn(List.of(coupon));
        given(cartWiseStrategy.isApplicable(eq(coupon), any())).willReturn(false);

        CartDto.ApplicableCouponsResponse result = couponService.getApplicableCoupons(request);

        assertThat(result.getApplicableCoupons()).isEmpty();
    }

    @Test
    @DisplayName("getApplicableCoupons: skips coupon with no registered strategy")
    void getApplicableCoupons_skipsUnknownCouponType() {
        Coupon bxgyCoupon = buildCoupon(1L, CouponType.BXGY); // no BXGY strategy registered
        CartDto.CartRequest request = buildCartRequest();

        given(couponRepository.findAllActive(any())).willReturn(List.of(bxgyCoupon));

        CartDto.ApplicableCouponsResponse result = couponService.getApplicableCoupons(request);

        assertThat(result.getApplicableCoupons()).isEmpty();
    }

    @Test
    @DisplayName("getApplicableCoupons: skips coupon when strategy throws exception")
    void getApplicableCoupons_skipsOnStrategyException() {
        Coupon coupon = buildCoupon(1L, CouponType.CART_WISE);
        CartDto.CartRequest request = buildCartRequest();

        given(couponRepository.findAllActive(any())).willReturn(List.of(coupon));
        given(cartWiseStrategy.isApplicable(eq(coupon), any()))
                .willThrow(new RuntimeException("Parse error"));

        CartDto.ApplicableCouponsResponse result = couponService.getApplicableCoupons(request);

        assertThat(result.getApplicableCoupons()).isEmpty();
    }

    @Test
    @DisplayName("getApplicableCoupons: throws when cart is empty")
    void getApplicableCoupons_emptyCart_throws() {
        CartDto.CartRequest request = CartDto.CartRequest.builder()
                .cart(CartDto.Cart.builder().items(List.of()).build())
                .build();

        assertThatThrownBy(() -> couponService.getApplicableCoupons(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Cart must contain at least one item");
    }

    @Test
    @DisplayName("getApplicableCoupons: returns empty when no active coupons exist")
    void getApplicableCoupons_noActiveCoupons() {
        given(couponRepository.findAllActive(any())).willReturn(List.of());

        CartDto.ApplicableCouponsResponse result = couponService.getApplicableCoupons(buildCartRequest());

        assertThat(result.getApplicableCoupons()).isEmpty();
    }


    @Test
    @DisplayName("applyCoupon: returns updated cart with correct totals")
    void applyCoupon_success() {
        Coupon coupon = buildCoupon(1L, CouponType.CART_WISE);
        CartDto.CartRequest request = buildCartRequest();

        List<CartDto.UpdatedCartItem> updatedItems = List.of(
                CartDto.UpdatedCartItem.builder()
                        .productId(1L).quantity(3).price(50.0).totalDiscount(15.0).build()
        );

        given(couponRepository.findById(1L)).willReturn(Optional.of(coupon));
        given(cartWiseStrategy.isApplicable(eq(coupon), any())).willReturn(true);
        given(cartWiseStrategy.applyDiscount(eq(coupon), any())).willReturn(updatedItems);

        CartDto.UpdatedCartResponse result = couponService.applyCoupon(1L, request);

        assertThat(result.getUpdatedCart().getTotalPrice()).isEqualTo(150.0);
        assertThat(result.getUpdatedCart().getTotalDiscount()).isEqualTo(15.0);
        assertThat(result.getUpdatedCart().getFinalPrice()).isEqualTo(135.0);
        assertThat(result.getUpdatedCart().getItems()).hasSize(1);
    }

    @Test
    @DisplayName("applyCoupon: throws CouponNotFoundException when coupon missing")
    void applyCoupon_couponNotFound() {
        given(couponRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> couponService.applyCoupon(999L, buildCartRequest()))
                .isInstanceOf(CouponNotFoundException.class);
    }

    @Test
    @DisplayName("applyCoupon: throws CouponExpiredException for expired coupon")
    void applyCoupon_expiredCoupon() {
        Coupon expired = buildExpiredCoupon(1L);
        given(couponRepository.findById(1L)).willReturn(Optional.of(expired));

        assertThatThrownBy(() -> couponService.applyCoupon(1L, buildCartRequest()))
                .isInstanceOf(CouponExpiredException.class);
    }

    @Test
    @DisplayName("applyCoupon: throws CouponNotApplicableException when conditions not met")
    void applyCoupon_notApplicable() {
        Coupon coupon = buildCoupon(1L, CouponType.CART_WISE);
        given(couponRepository.findById(1L)).willReturn(Optional.of(coupon));
        given(cartWiseStrategy.isApplicable(eq(coupon), any())).willReturn(false);

        assertThatThrownBy(() -> couponService.applyCoupon(1L, buildCartRequest()))
                .isInstanceOf(CouponNotApplicableException.class)
                .hasMessageContaining("not applicable");
    }

    @Test
    @DisplayName("applyCoupon: throws CouponNotApplicableException when no strategy registered")
    void applyCoupon_noStrategyRegistered() {
        Coupon bxgyCoupon = buildCoupon(1L, CouponType.BXGY); // no BXGY strategy registered
        given(couponRepository.findById(1L)).willReturn(Optional.of(bxgyCoupon));

        assertThatThrownBy(() -> couponService.applyCoupon(1L, buildCartRequest()))
                .isInstanceOf(CouponNotApplicableException.class)
                .hasMessageContaining("No strategy registered");
    }

    @Test
    @DisplayName("applyCoupon: throws when cart is empty")
    void applyCoupon_emptyCart_throws() {
        Coupon coupon = buildCoupon(1L, CouponType.CART_WISE);
        given(couponRepository.findById(1L)).willReturn(Optional.of(coupon));

        CartDto.CartRequest emptyCart = CartDto.CartRequest.builder()
                .cart(CartDto.Cart.builder().items(List.of()).build())
                .build();

        assertThatThrownBy(() -> couponService.applyCoupon(1L, emptyCart))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Cart must contain at least one item");
    }

    @Test
    @DisplayName("applyCoupon: final price floored to 0 when discount exceeds total")
    void applyCoupon_discountExceedsTotal_finalPriceIsZero() {
        Coupon coupon = buildCoupon(1L, CouponType.CART_WISE);
        CartDto.CartRequest request = buildCartRequest(); // total = 150

        List<CartDto.UpdatedCartItem> updatedItems = List.of(
                CartDto.UpdatedCartItem.builder()
                        .productId(1L).quantity(3).price(50.0).totalDiscount(200.0).build() // discount > total
        );

        given(couponRepository.findById(1L)).willReturn(Optional.of(coupon));
        given(cartWiseStrategy.isApplicable(eq(coupon), any())).willReturn(true);
        given(cartWiseStrategy.applyDiscount(eq(coupon), any())).willReturn(updatedItems);

        CartDto.UpdatedCartResponse result = couponService.applyCoupon(1L, request);

        assertThat(result.getUpdatedCart().getFinalPrice()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("applyCoupon: multiple items totals are summed correctly")
    void applyCoupon_multipleItems_totalsCorrect() {
        Coupon coupon = buildCoupon(1L, CouponType.CART_WISE);
        CartDto.CartRequest request = CartDto.CartRequest.builder()
                .cart(CartDto.Cart.builder()
                        .items(List.of(
                                CartDto.CartItem.builder().productId(1L).quantity(2).price(100.0).build(),
                                CartDto.CartItem.builder().productId(2L).quantity(1).price(50.0).build()
                        ))
                        .build())
                .build();

        List<CartDto.UpdatedCartItem> updatedItems = List.of(
                CartDto.UpdatedCartItem.builder().productId(1L).quantity(2).price(100.0).totalDiscount(20.0).build(),
                CartDto.UpdatedCartItem.builder().productId(2L).quantity(1).price(50.0).totalDiscount(5.0).build()
        );

        given(couponRepository.findById(1L)).willReturn(Optional.of(coupon));
        given(cartWiseStrategy.isApplicable(eq(coupon), any())).willReturn(true);
        given(cartWiseStrategy.applyDiscount(eq(coupon), any())).willReturn(updatedItems);

        CartDto.UpdatedCartResponse result = couponService.applyCoupon(1L, request);

        assertThat(result.getUpdatedCart().getTotalPrice()).isEqualTo(250.0);
        assertThat(result.getUpdatedCart().getTotalDiscount()).isEqualTo(25.0);
        assertThat(result.getUpdatedCart().getFinalPrice()).isEqualTo(225.0);
    }
}