# Shopping Cart Refactoring Exercise

A focused refactor of the supplied Java/Spring shopping cart controller. The objective is to preserve the original business capability—adding cart items and calculating totals—while improving correctness, readability and maintainability. It intentionally retains in-memory state and a single controller rather than adding persistence or extra architectural layers.

## Submission contents

- [`ShoppingCartController.java`](src/main/java/dev/jeanty/shoppingcart/ShoppingCartController.java) — improved controller and small records.
- [`ASSESSMENT_NOTES.md`](ASSESSMENT_NOTES.md) — approach, reasoning, scope, assumptions, trade-offs, library usage and AI disclosure.
- [`ShoppingCartControllerTest.java`](src/test/java/dev/jeanty/shoppingcart/ShoppingCartControllerTest.java) — optional focused tests demonstrating important cases.
- `pom.xml` and `ShoppingCartApplication.java` — minimal runnable Spring Boot scaffold.

## Behaviour

An item is identified by its **name and numeric price**. Adding the same item again increments its quantity; an item with the same name but a different price remains separate. The total is the sum of `price × quantity` over all items. An unknown cart returns `404` when retrieving its total.

The HTTP interface has intentionally been modernised to resource-oriented endpoints and a JSON request body. This changes the original wire contract, **not the cart's core business behaviour**.

## API

### Add an item

```http
POST /shop/carts/cart-123/items
Content-Type: application/json
```

```json
{
  "itemName": "Apple",
  "price": 10.00,
  "quantity": 3
}
```

- `200 OK` — numeric cart total in the response body.
- `400 Bad Request` — blank item name or cart ID, negative price, nonpositive/missing quantity, malformed JSON or quantity overflow.
- Zero-priced items are permitted.

### Get the cart total

```http
GET /shop/carts/cart-123/total
```

- `200 OK` — numeric total.
- `404 Not Found` — cart has not been created.

## Running locally (optional)

Requires Java 17+ and Maven. This Spring Boot scaffold is supplied for reproducibility; the assessment does not require a runnable project.

```bash
mvn test
mvn spring-boot:run
```

Then, for example:

```bash
curl -X POST 'http://localhost:8080/shop/carts/cart-123/items' \
  -H 'Content-Type: application/json' \
  -d '{"itemName":"Apple","price":10.00,"quantity":3}'

curl 'http://localhost:8080/shop/carts/cart-123/total'
```

The tests cover quantity accumulation, distinct prices, price-scale equivalence, free items, invalid input, unknown carts, separate carts, overflow and single-instance concurrent updates.

## Scope

The in-memory map is deliberately process-local and is cleared on restart. A single lock protects writes and total reads within one application instance; it does **not** provide durability or consistency across multiple instances. Authentication, distributed coordination, database persistence, and product pricing rules (currencies, taxes, discounts) are outside the assessment.

See [assessment notes](ASSESSMENT_NOTES.md) for the requested explanation and AI-use disclosure.
