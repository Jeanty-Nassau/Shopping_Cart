package dev.jeanty.shoppingcart;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/shop/carts")
public class ShoppingCartController {

    private final Map<String, Map<ItemKey, Item>> carts = new HashMap<>();

    @PostMapping("/{cartId}/items")
    public ResponseEntity<BigDecimal> addItem(
            @PathVariable String cartId,
            @Valid @RequestBody AddItemRequest request) {

        if (cartId == null || cartId.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        synchronized (carts) {
            Map<ItemKey, Item> cart = carts.computeIfAbsent(cartId, ignored -> new HashMap<>());
            ItemKey key = new ItemKey(request.itemName(), request.price());
            Item existing = cart.get(key);

            int updatedQuantity;
            try {
                updatedQuantity = existing == null
                        ? request.quantity()
                        : Math.addExact(existing.quantity(), request.quantity());
            } catch (ArithmeticException overflow) {
                return ResponseEntity.badRequest().build();
            }

            BigDecimal itemPrice = existing == null ? request.price() : existing.price();
            cart.put(key, new Item(key.name(), itemPrice, updatedQuantity));

            return ResponseEntity.ok(calculateTotal(cart));
        }
    }

    @GetMapping("/{cartId}/total")
    public ResponseEntity<BigDecimal> getTotal(@PathVariable String cartId) {
        if (cartId == null || cartId.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        synchronized (carts) {
            Map<ItemKey, Item> cart = carts.get(cartId);
            if (cart == null) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok(calculateTotal(cart));
        }
    }

    private static BigDecimal calculateTotal(Map<ItemKey, Item> cart) {
        BigDecimal total = BigDecimal.ZERO;
        for (Item item : cart.values()) {
            total = total.add(item.price().multiply(BigDecimal.valueOf(item.quantity())));
        }
        return total;
    }

    public record AddItemRequest(
            @NotBlank String itemName,
            @NotNull @PositiveOrZero BigDecimal price,
            @NotNull @Positive Integer quantity) {
    }

    private record Item(String name, BigDecimal price, int quantity) {
    }

    private record ItemKey(String name, BigDecimal price) {
        ItemKey {
            price = price.stripTrailingZeros();
        }
    }
}