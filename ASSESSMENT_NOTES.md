# Assessment Notes — Shopping Cart Refactoring

## 1. Approach and preservation of business capability

I first reviewed the original code to identify correctness and maintainability problems, then made the smallest cohesive changes that address them. I preserved the two core behaviours:

1. Add a specified item to a cart, creating the cart if necessary. An existing item with the same name and **numeric price** accumulates quantity; the same name with a different price is a separate entry.
2. Retrieve the sum of item prices multiplied by their quantities; an unknown cart is distinguishable from an existing cart.

I prioritised (a) modelling data explicitly, (b) monetary correctness, (c) removing duplicated logic, (d) validating input and reporting appropriate HTTP statuses, and (e) avoiding lost updates in the deliberately in-memory, single-instance implementation.

## 2. Main implementation decisions

| Problem in the supplied code | Improvement and reason |
|---|---|
| `Map<String, Object>` and casts | Use `Item` and `ItemKey` records with explicit fields and types. This makes the model understandable and removes unsafe casts. |
| Price encoded in string key, then split and parsed | Use `ItemKey(name, price)` rather than string parsing. Normalise its `BigDecimal` price because `10.0` and `10.00` are numerically equal but have different scales. |
| `double` for money | Use `BigDecimal` for exact decimal multiplication and addition. |
| Duplicated total loops | Extract a private `calculateTotal` method. |
| Incorrect/absent input handling | Validate a JSON `AddItemRequest` via Bean Validation. Reject malformed or invalid inputs with `400`; return `404` for an unknown cart. Allow a zero-priced item because it was not forbidden by the original exercise. |
| Potential integer overflow when accumulating quantity | Use `Math.addExact`; reject overflow without replacing the existing item. |
| Unprotected mutable in-memory maps | Synchronise the whole add and get-total operations on one lock to prevent lost updates and inconsistent reads within one instance. This simple approach is deliberately conservative for the exercise. |
| Action-style endpoints and plain-string responses | Introduce resource-style paths, JSON input, and numeric totals. This alters the HTTP contract but preserves the core shopping-cart business operations. |

The improved code snippet is in [`ShoppingCartController.java`](src/main/java/dev/jeanty/shoppingcart/ShoppingCartController.java).

## 3. Assumptions and trade-offs

- **Item identity:** Same name and numerically equivalent price means the same cart item. Names are case-sensitive and whitespace is not silently trimmed, retaining original-style literal name matching. An item's price is treated as part of its identity; a changed price creates a separate entry.
- **Price representation:** The key uses a normalised price for equality. When quantities are merged, the originally stored price representation is retained; arithmetic uses the same numeric value.
- **Validation:** Quantities must be positive and prices nonnegative. Free items are allowed. Missing request fields are rejected by the validation/binding layer.
- **HTTP compatibility:** Endpoint paths, request representation, success-body representation and error statuses differ from the original snippet. They would be breaking changes for existing clients and would require versioning or migration in an established production API. The requested business functionality remains intact.
- **Concurrency:** A single lock makes updates/read totals consistent inside one application process, at the expense of serialising all cart operations. For a larger system, per-cart concurrency management and persistent shared storage could be appropriate, but are intentionally not implemented here.
- **Storage:** Process-local in-memory state is lost on restart, and multiple deployed instances would not share state. Persistence was explicitly excluded from the exercise.
- **Other omissions:** Currency handling, discounts, taxes, stock checks, user authentication and idempotent retry handling are not specified and have not been invented.
- **Error detail:** Error responses intentionally use HTTP statuses with no custom error body, keeping the solution concise.

## 4. Library/framework usage

- **Spring MVC:** `@RestController`, `@RequestMapping`, `@PostMapping`, `@GetMapping`, `@PathVariable`, `@RequestBody`, and `ResponseEntity` handle routing, JSON binding and HTTP responses.
- **Jakarta Bean Validation:** `@Valid` activates constraints on the `AddItemRequest` record; `@NotBlank`, `@NotNull`, `@Positive`, and `@PositiveOrZero` describe the input requirements. The project includes `spring-boot-starter-validation` for this support. Invalid JSON/type conversion or validation errors produce `400` using Spring defaults.
- **Java:** `BigDecimal` avoids binary floating-point money errors; `stripTrailingZeros()` provides canonical numeric equality for the `ItemKey` record. `Math.addExact` detects integer overflow.

There were no intentionally unresolved library usages; Spring's request-body validation and `BigDecimal` value-versus-scale equality were topics I reviewed during implementation. The project targets Java 17+ and Spring Boot 3.5.x. The assessment does not require runnable code.

## 5. Checks and learning

Focused test cases are included for adding items, accumulating quantities, same-name/different-price items, equivalent numeric price scales, zero/invalid prices, quantity validation, unknown carts, separate carts, quantity overflow and concurrent operations within a single instance.

The controller and tests were compiled with Java 17 using lightweight offline stand-ins, and all 10 tests passed in that harness. The full Spring Boot test suite has not been run here, so `mvn test` is still needed to verify the real framework integration.

The key lessons were that data modelling changes what correctness means (especially item identity); a `BigDecimal` can be numerically equal yet not `equals()`-equal if its scale differs; and a thread-safe collection alone does not automatically make a multi-step update atomic. I also had to weigh clean API conventions against preserving an existing client contract.

## 6. AI usage disclosure
I began by reviewing the original controller and working through several revisions myself. I used ChatGPT for feedback on my approach and to explore edge cases, including `BigDecimal` equality, concurrency and overflow. It also helped prepare the final implementation, tests and documentation. I reviewed the changes and can explain the decisions made.