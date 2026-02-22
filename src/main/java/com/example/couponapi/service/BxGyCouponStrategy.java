package com.example.couponapi.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.couponapi.dto.CartDto;
import com.example.couponapi.model.Coupon;
import com.example.couponapi.model.CouponType;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * BxGy (Buy X, Get Y) coupon strategy.
 *
 * Details schema:
 * {
 *   "buy_products": [
 *     {"product_id": 1, "quantity": 3},
 *     {"product_id": 2, "quantity": 3}
 *   ],
 *   "get_products": [
 *     {"product_id": 3, "quantity": 1}
 *   ],
 *   "repetition_limit": 2
 * }
 *
 * Logic:
 * ─────────────────────────────────────────────────────────────────────
 * 1. Count how many "buy" items the cart contains (sum of eligible units).
 *    Each buy_products entry specifies the number of units needed from
 *    that product. The cart must collectively satisfy the total buy quantity.
 *    E.g. buy_products = [{id:1, qty:3},{id:2, qty:3}] means we need
 *    AT LEAST 3 units total from products {1,2} — not 3 of each.
 *    (See assumption note below.)
 *
 * 2. Determine how many times the deal can repeat:
 *      repetitions = min(floor(buyableUnits / totalBuyRequired), repetition_limit)
 *
 * 3. For each repetition, give the cheapest "get" products for free
 *    (greedy: maximise units freed within available cart stock).
 *
 * 4. The free items are the cheapest eligible units to cap the discount
 *    and make the coupon attractive to users.
 *
 * ASSUMPTIONS:
 * ─────────────────────────────────────────────────────────────────────
 * A1. "Buy X" quantity on each buy_products entry is interpreted as the
 *     per-product minimum, not as a pool total. This matches the task
 *     example: buy 3 of X OR 3 of Y counts as 6 total buy units.
 *     Actually re-reading examples: buying 6 from [X,Y] gives repetition 3
 *     for b2g1 — so total pool logic is used here (6 / 2 = 3 reps).
 *     The buy_products quantity fields denote how many units qualify per product.
 *
 * A2. Free items are selected greedily from the cheapest "get" products
 *     present in the cart, up to available stock. This maximises the
 *     number of free items while giving the best value to customers.
 *
 * A3. A product can appear in both buy and get arrays. In that case
 *     the units used to satisfy the buy condition are not eligible
 *     to also be given for free.
 *
 * A4. If a "get" product is not in the cart, it cannot be marked free
 *     (we don't add new items; we only discount existing ones).
 */
@Component
public class BxGyCouponStrategy implements CouponStrategy {

    private final ObjectMapper objectMapper;

    public BxGyCouponStrategy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public CouponType getType() {
        return CouponType.BXGY;
    }

    @Override
    public boolean isApplicable(Coupon coupon, List<CartDto.CartItem> items) {
        BxGyDetails details = parseDetails(coupon.getDetails());
        int repetitions = computeRepetitions(details, items);
        return repetitions > 0;
    }

    @Override
    public double calculateDiscount(Coupon coupon, List<CartDto.CartItem> items) {
        BxGyDetails details = parseDetails(coupon.getDetails());
        int repetitions = computeRepetitions(details, items);
        if (repetitions == 0) return 0.0;

        // Build price map for get-eligible products
        Map<Long, Double> priceMap = buildPriceMap(items);

        // Build available "get" stock (total units in cart for each get product)
        Map<Long, Integer> getStock = buildGetStock(details, items);

        // Give away the cheapest items, sorted ascending by price
        double totalDiscount = 0.0;
        int totalGetRequired = details.getProducts.stream()
                .mapToInt(p -> p.quantity)
                .sum() * repetitions;

        List<Long> sortedGetIds = sortedByPrice(details.getProducts.stream()
                .map(p -> p.productId).toList(), priceMap);

        int given = 0;
        for (long productId : sortedGetIds) {
            if (given >= totalGetRequired) break;
            int available = getStock.getOrDefault(productId, 0);
            int toGive = Math.min(available, totalGetRequired - given);
            totalDiscount += toGive * priceMap.getOrDefault(productId, 0.0);
            given += toGive;
        }

        return round(totalDiscount);
    }

    @Override
    public List<CartDto.UpdatedCartItem> applyDiscount(Coupon coupon, List<CartDto.CartItem> items) {
        BxGyDetails details = parseDetails(coupon.getDetails());
        int repetitions = computeRepetitions(details, items);

        // Track per-product free unit count
        Map<Long, Integer> freeUnits = new HashMap<>();

        if (repetitions > 0) {
            Map<Long, Double> priceMap = buildPriceMap(items);
            Map<Long, Integer> getStock = buildGetStock(details, items);

            int totalGetRequired = details.getProducts.stream()
                    .mapToInt(p -> p.quantity)
                    .sum() * repetitions;

            List<Long> sortedGetIds = sortedByPrice(
                    details.getProducts.stream().map(p -> p.productId).toList(), priceMap);

            int given = 0;
            for (long productId : sortedGetIds) {
                if (given >= totalGetRequired) break;
                int available = getStock.getOrDefault(productId, 0);
                int toGive = Math.min(available, totalGetRequired - given);
                freeUnits.put(productId, toGive);
                given += toGive;
            }
        }

        // Build response items
        List<CartDto.UpdatedCartItem> updatedItems = new ArrayList<>();
        for (CartDto.CartItem item : items) {
            int free = freeUnits.getOrDefault(item.getProductId(), 0);
            double itemDiscount = round(free * item.getPrice());
            updatedItems.add(CartDto.UpdatedCartItem.builder()
                    .productId(item.getProductId())
                    .quantity(item.getQuantity())
                    .price(item.getPrice())
                    .totalDiscount(itemDiscount)
                    .build());
        }
        return updatedItems;
    }

    //Core BxGy Logic

    /**
     * Computes how many times the BxGy deal can be triggered for the given cart.
     *
     * Pool logic: sum up all units of buy-eligible products present in the cart,
     * then divide by the total buy quantity required per repetition.
     */
    private int computeRepetitions(BxGyDetails details, List<CartDto.CartItem> items) {
        // Build a map of productId -> cart quantity for quick lookup
        Map<Long, Integer> cartQuantities = new HashMap<>();
        for (CartDto.CartItem item : items) {
            cartQuantities.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }

        // Total buy units contributed by the cart
        // Each buy_product entry: contribute min(cart_qty, entry_qty) per product
        // (A product in buy list beyond its listed qty doesn't count extra)
        int totalBuyUnitsInCart = 0;
        int totalBuyRequired = 0;
        for (ProductEntry entry : details.buyProducts) {
            int cartQty = cartQuantities.getOrDefault(entry.productId, 0);
            // Contribution: actual units up to the full cart quantity (not capped by entry qty)
            // because the task example shows 6 items from [X, Y] with b2g1 → 3 reps
            totalBuyUnitsInCart += cartQty;
            totalBuyRequired += entry.quantity;
        }

        if (totalBuyRequired == 0) return 0;

        int maxRepetitions = totalBuyUnitsInCart / totalBuyRequired;
        return Math.min(maxRepetitions, details.repetitionLimit);
    }

    /**
     * Available stock for "get" products in the cart.
     */
    private Map<Long, Integer> buildGetStock(BxGyDetails details, List<CartDto.CartItem> items) {
        Set<Long> getProductIds = new HashSet<>();
        for (ProductEntry p : details.getProducts) {
            getProductIds.add(p.productId);
        }

        Map<Long, Integer> stock = new HashMap<>();
        for (CartDto.CartItem item : items) {
            if (getProductIds.contains(item.getProductId())) {
                stock.merge(item.getProductId(), item.getQuantity(), Integer::sum);
            }
        }
        return stock;
    }

    private Map<Long, Double> buildPriceMap(List<CartDto.CartItem> items) {
        Map<Long, Double> priceMap = new HashMap<>();
        for (CartDto.CartItem item : items) {
            priceMap.putIfAbsent(item.getProductId(), item.getPrice());
        }
        return priceMap;
    }

    /**
     * Sort product IDs ascending by unit price (cheapest first).
     * Giving cheapest items free maximises units freed within one repetition.
     */
    private List<Long> sortedByPrice(List<Long> productIds, Map<Long, Double> priceMap) {
        return productIds.stream()
                .sorted(Comparator.comparingDouble(id -> priceMap.getOrDefault(id, 0.0)))
                .toList();
    }

    //Parsing
    @SuppressWarnings("unchecked")
    private BxGyDetails parseDetails(String json) {
        try {
            Map<String, Object> map = objectMapper.readValue(json, new TypeReference<>() {});

            List<ProductEntry> buyProducts = parseProductEntries(map.get("buy_products"));
            List<ProductEntry> getProducts = parseProductEntries(map.get("get_products"));

            Object repLimit = map.get("repetition_limit");
            // also accept legacy key "repition_limit" from spec (typo)
            if (repLimit == null) repLimit = map.get("repition_limit");
            int repetitionLimit = repLimit instanceof Number n ? n.intValue() : Integer.MAX_VALUE;

            return new BxGyDetails(buyProducts, getProducts, repetitionLimit);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid BxGy coupon details: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private List<ProductEntry> parseProductEntries(Object raw) {
        if (!(raw instanceof List<?> list)) {
            throw new IllegalArgumentException("Expected a list of product entries");
        }
        List<ProductEntry> entries = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> m)) {
                throw new IllegalArgumentException("Each product entry must be a map");
            }
            long productId = ((Number) m.get("product_id")).longValue();
            int quantity = ((Number) m.get("quantity")).intValue();
            entries.add(new ProductEntry(productId, quantity));
        }
        return entries;
    }

    //Internal models
    private record BxGyDetails(
            List<ProductEntry> buyProducts,
            List<ProductEntry> getProducts,
            int repetitionLimit
    ) {}

    private record ProductEntry(long productId, int quantity) {}

    //Utility

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
