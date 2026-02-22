# Coupon Management API — Monk Commerce 2025

A RESTful API for managing and applying discount coupons (cart-wise, product-wise, and BxGy) for an e-commerce platform. Built with **Java 21 + Spring Boot 3.2** using a Strategy pattern to make adding new coupon types trivial.

---

## Table of Contents

- [Tech Stack](#tech-stack)
- [Getting Started](#getting-started)
- [API Reference](#api-reference)
- [Coupon Types & Examples](#coupon-types--examples)
- [Implemented Cases](#implemented-cases)
- [Unimplemented Cases (Thought Of)](#unimplemented-cases-thought-of)
- [Assumptions](#assumptions)
- [Limitations](#limitations)
- [Architecture & Extensibility](#architecture--extensibility)

---

## Tech Stack

| Layer | Technology |
|-------|------------|
| Language | Java 21 |
| Framework | Spring Boot 3.2 |
| Persistence | Spring Data JPA + H2 (in-memory) |
| Validation | Jakarta Bean Validation |
| Testing | JUnit 5, MockMvc |
| Build | Maven |

---

## Getting Started

### Prerequisites
- Java 21+
- Maven 3.8+

### Run the Application

```bash
mvn spring-boot:run
```

The API will start at `http://localhost:8080/api`.

The H2 console is available at `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:mem:coupondb`).

### Run Tests

```bash
mvn test
```

---

## API Reference

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/coupons` | Create a new coupon |
| GET | `/api/coupons` | Get all coupons |
| GET | `/api/coupons/{id}` | Get a coupon by ID |
| PUT | `/api/coupons/{id}` | Update a coupon |
| DELETE | `/api/coupons/{id}` | Delete a coupon |
| POST | `/api/applicable-coupons` | Get all applicable coupons for a cart |
| POST | `/api/apply-coupon/{id}` | Apply a specific coupon to a cart |

---

## Coupon Types & Examples

### 1. Cart-Wise Coupon

Applies a percentage discount to the entire cart when the cart total exceeds a threshold.

**Create:**
POST /api/coupons

```json
{
  "type": "CART_WISE",
  "details": {
    "threshold": 100,
    "discount": 10
  },
  "expiration_date": "2025-12-31T23:59:59"
}
```

**Apply to cart with total 400 → 10% off = 40 discount:**
POST /api/apply-coupon/1
```json
{
  "cart": {
    "items": [
      {"product_id": 1, "quantity": 6, "price": 50},
      {"product_id": 2, "quantity": 3, "price": 30},
      {"product_id": 3, "quantity": 2, "price": 25}
    ]
  }
}
```

**Response:**
```json
{
  "updated_cart": {
    "items": [
      {"product_id": 1, "quantity": 6, "price": 50, "total_discount": 24.49},
      {"product_id": 2, "quantity": 3, "price": 30, "total_discount": 9.18},
      {"product_id": 3, "quantity": 2, "price": 25, "total_discount": 6.33}
    ],
    "total_price": 490.0,
    "total_discount": 40.0,
    "final_price": 450.0
  }
}
```

---

### 2. Product-Wise Coupon

Applies a percentage discount to all units of a specific product.

**Create:**
POST /api/coupons
```json
{
  "type": "PRODUCT_WISE",
  "details": {
    "product_id": 1,
    "discount": 20
  }
}
```

---

### 3. BxGy Coupon

Buy X units from a "buy" pool, get Y units from a "get" pool for free.

**Create (Buy 3 from [products 1,2], Get 1 of [product 3] free, max 2 times):**
POST /api/coupons
```json
{
  "type": "BXGY",
  "details": {
    "buy_products": [
      {"product_id": 1, "quantity": 3},
      {"product_id": 2, "quantity": 3}
    ],
    "get_products": [
      {"product_id": 3, "quantity": 1}
    ],
    "repetition_limit": 2
  }
}
```

---

### Get Applicable Coupons
POST /api/applicable-coupons
```json
{
  "cart": {
    "items": [
      {"product_id": 1, "quantity": 6, "price": 50},
      {"product_id": 2, "quantity": 3, "price": 30},
      {"product_id": 3, "quantity": 2, "price": 25}
    ]
  }
}
```

**Response:**
```json
{
  "applicable_coupons": [
    {"coupon_id": 1, "type": "CART_WISE", "discount": 40.0},
    {"coupon_id": 3, "type": "BXGY", "discount": 50.0}
  ]
}
```

---

## Implemented Cases

### Cart-Wise

| Case | Behaviour |
|------|-----------|
| Cart total > threshold | Coupon is applicable |
| Cart total ≤ threshold | Coupon is NOT applicable (strict >) |
| Discount distributed proportionally | Each item gets a proportional share; last item absorbs rounding remainder |
| Expiration date respected | Expired coupons are not returned in applicable-coupons or apply-coupon |

### Product-Wise

| Case | Behaviour |
|------|-----------|
| Target product in cart | Coupon is applicable |
| Target product absent | Coupon is NOT applicable |
| Multiple units of target product | Discount applies to ALL units (qty × price × pct) |
| Other products in cart | Receive zero discount |

### BxGy

| Case | Behaviour |
|------|-----------|
| Pool-based buy counting | All units of buy-eligible products are summed into a pool |
| Repetition calculation | `floor(total_buy_units / total_buy_required)` |
| Repetition limit cap | Repetitions are capped at the configured `repetition_limit` |
| Free item selection | Cheapest eligible items given first (maximises units freed) |
| Get stock cap | Cannot give more free items than are in the cart |
| Get product absent from cart | Discount is 0 even if repetitions > 0 |
| No-repetition-limit | If `repetition_limit` is absent from the payload, it defaults to unlimited |
| Legacy typo support | Both `repetition_limit` and `repition_limit` (typo from spec) are accepted |

### General

| Case | Behaviour |
|------|-----------|
| Coupon not found | 404 Not Found |
| Coupon expired | 410 Gone |
| Coupon not applicable | 422 Unprocessable Entity |
| Invalid request body | 400 Bad Request with field-level validation errors |
| Discount > cart total | Final price floored to 0 (no negative prices) |
| Empty cart | 400 Bad Request |

---

## Unimplemented Cases (Thought Of)

These cases were identified during design but not implemented due to scope:

### Coupon Stacking / Combination Rules
- **Not implemented:** Applying multiple coupons to the same cart simultaneously.
- Multiple coupon application raises order-of-operations questions: is cart-wise applied before or after product-wise? Does a product-wise coupon's discounted total count toward the cart-wise threshold?
- **Suggested approach:** Add a `combinable: boolean` field to coupons and a separate `POST /apply-coupons` (plural) endpoint with explicit stacking order.

### Coupon Usage Limits
- **Not implemented:** Global usage caps (e.g., "this coupon can only be used 500 times across all users").
- **Suggested approach:** Add a `max_uses: int` and `used_count: int` to the coupon entity with atomic increment on apply.

### Per-User Usage Limits
- **Not implemented:** "Each user can use this coupon at most once."
- Requires a `coupon_usage` join table tracking `(coupon_id, user_id, used_at)`.

### User/Segment Targeting
- **Not implemented:** Coupons valid only for specific users, account tiers (Gold/Silver), or new customers.
- **Suggested approach:** Add a `target_user_segment` field; validate at apply time using the authenticated user's profile.

### Minimum Quantity Conditions for Cart-Wise
- **Not implemented:** "10% off if cart has at least 5 items of any kind."
- Currently only total value is checked.

### Category-Wise Coupons
- **Not implemented:** Discount on all products belonging to a category (e.g., "20% off all electronics").
- Requires a `product_category` lookup; would need a product catalogue integration.

### Shipping Discounts
- **Not implemented:** "Free shipping when cart total > X."
- Shipping cost is not modelled in the current cart schema.

### Buy X Get X (Same Product)
- **Partially implemented:** BxGy supports the same product in both buy and get arrays (via pool logic), but the interaction between buy-consumed units and get-eligible units is not explicitly accounted for. Units already counted toward the buy threshold should be excluded from the get pool.

### Fixed-Amount Cart Discounts
- **Not implemented:** "₹50 off on carts over ₹500" (flat amount, not percentage).
- Current cart-wise only supports percentage discounts.

### Tiered Discounts
- **Not implemented:** "5% off for cart > ₹100, 10% off for cart > ₹500, 15% off for cart > ₹1000."
- **Suggested approach:** Make `details.tiers` an array of `{threshold, discount}` objects, sorted and matched greedily.

### Time-Based Restrictions
- **Not implemented:** "Valid only on weekends" or "Valid between 6PM–10PM."
- The `expiration_date` field handles end-of-life but not time-window scheduling.

### Coupon Code / Voucher Codes
- **Not implemented:** Human-readable codes like `SAVE10` instead of numeric IDs.
- **Suggested approach:** Add a unique `code` column with case-insensitive lookup endpoint.

### Cart Item Price Validation
- **Not implemented:** Server does not validate that item prices submitted in the cart match canonical prices in a product catalogue.
- In production, prices should be fetched server-side to prevent tampering.

### BxGy: Minimum Quantity Per Product (AND logic)
- **Not implemented:** "Buy at least 2 of Product A AND at least 2 of Product B" (strict per-product requirement vs pool).
- Current implementation uses pool-total logic. AND logic would require each buy_product entry's quantity to be independently satisfied.

### Coupon Priority / Ranking
- **Not implemented:** When multiple coupons are applicable, surface the "best" one automatically.

---

## Assumptions

1. **Cart prices are trusted inputs.** The API accepts product prices from the client request. In production, prices should be looked up from a product catalogue on the server side to prevent manipulation.

2. **BxGy uses pool-based counting for buy products.** All units of all buy-eligible products in the cart are summed into a single pool. Repetitions = `floor(pool_total / sum_of_buy_quantities)`. This matches the task's example of "6 items from [X, Y] → 3 repetitions of b2g1."

3. **Free items (BxGy) are selected by ascending price.** The cheapest eligible items are made free first. This maximises the number of free units per repetition and is most customer-friendly.

4. **Cart-wise discount is distributed proportionally.** Each item's discount = `(item_total / cart_total) × total_discount`. The last item absorbs any rounding remainder to ensure sum equals exactly the calculated total discount.

5. **`expirationDate` is optional.** If omitted, the coupon never expires. The `GET /coupons` endpoint returns all coupons including expired ones; only `/applicable-coupons` and `/apply-coupon` filter out expired coupons.

6. **`repetition_limit` in BxGy is optional.** If absent, repetitions are only limited by cart contents.

7. **Cart must contain at least one item.** An empty cart returns 400.

8. **Discount cannot produce negative final price.** `final_price = max(0, total_price - total_discount)`.

9. **Monetary values use `double`.** Suitable for this prototype. Production systems should use `BigDecimal` to avoid floating-point precision errors.

---

## Limitations

1. **In-memory H2 database.** All data is lost on application restart. Replace the datasource with MySQL or PostgreSQL for persistence.

2. **No authentication.** All endpoints are public. In production, add Spring Security with JWT or OAuth2.

3. **No user context.** Per-user coupon usage limits cannot be enforced without an authenticated user identity.

4. **Only one coupon per cart.** The apply endpoint accepts a single coupon ID. Stacked discounts are not supported.

5. **No product catalogue integration.** Prices are accepted from the cart request payload without server-side validation.

6. **Floating-point arithmetic.** Currency calculations use `double`, which can accumulate rounding errors on complex carts. Replace with `BigDecimal` in production.

7. **No pagination.** `GET /coupons` returns all coupons without pagination. Add `Pageable` for large datasets.

8. **No soft-delete.** Deleting a coupon is permanent. Consider an `is_active` flag instead for audit trails.

---

## Architecture & Extensibility

The project uses the **Strategy Pattern** to make adding new coupon types a one-file change:

```
CouponStrategy (interface)
├── CartWiseCouponStrategy   @Component
├── ProductWiseCouponStrategy @Component
└── BxGyCouponStrategy       @Component
```

To add a new coupon type (e.g., `SHIPPING_WISE`):

1. Add `SHIPPING_WISE` to the `CouponType` enum.
2. Create `ShippingWiseCouponStrategy implements CouponStrategy` and annotate it with `@Component`.
3. Spring automatically picks it up and registers it in `CouponService`'s strategy map.

No modifications to `CouponService`, `CouponController`, or any existing strategy are needed.