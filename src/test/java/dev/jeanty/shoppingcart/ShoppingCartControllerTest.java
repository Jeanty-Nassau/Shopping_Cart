package dev.jeanty.shoppingcart;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ShoppingCartControllerTest {

    @Autowired
    private MockMvc mockMvc;


    @Test
    void addItem_newCart_returnsCorrectTotal() throws Exception {
        String cartId = UUID.randomUUID().toString();
        add(cartId, "Apple", "10.00", 2, 200);
        assertTotal(cartId, "20.00");
    }

    @Test
    void addItem_existingItem_accumulatesQuantity() throws Exception {
        String cartId = UUID.randomUUID().toString();
        add(cartId, "Apple", "10.00", 2, 200);
        add(cartId, "Apple", "10.00", 3, 200);
        assertTotal(cartId, "50.00");
    }

    @Test
    void addItem_sameNameWithDifferentPrice_keepsItemsSeparate() throws Exception {
        String cartId = UUID.randomUUID().toString();
        add(cartId, "Apple", "10.00", 2, 200);
        add(cartId, "Apple", "10.00", 3, 200);
        add(cartId, "Apple", "15.00", 1, 200);
        assertTotal(cartId, "65.00");
    }

    @Test
    void addItem_equivalentPriceScales_usesSameItemKey() throws Exception {
        String cartId = UUID.randomUUID().toString();
        add(cartId, "Red_Apple", "10.0", 1, 200);
        add(cartId, "Red_Apple", "10.00", 1, 200);
        assertTotal(cartId, "20.00");
    }

    @Test
    void addItem_zeroPrice_acceptsFreeItem() throws Exception {
        String cartId = UUID.randomUUID().toString();
        add(cartId, "Complimentary item", "0.00", 2, 200);
        assertTotal(cartId, "0");
    }

    @Test
    void addItem_invalidInputs_returnsBadRequest() throws Exception {
        String cartId = UUID.randomUUID().toString();
        add(cartId, " ", "10.00", 1, 400);
        add(cartId, "Apple", "-1.00", 1, 400);
        add(cartId, "Apple", "10.00", 0, 400);
        mockMvc.perform(post("/shop/carts/{cartId}/items", cartId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemName\":\"Apple\",\"price\":10.00}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getTotal_unknownCart_returnsNotFound() throws Exception {
        mockMvc.perform(get("/shop/carts/{cartId}/total", UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void getTotal_differentCarts_returnsIndependentTotals() throws Exception {
        String cartA = UUID.randomUUID().toString();
        String cartB = UUID.randomUUID().toString();
        add(cartA, "Apple", "10.00", 2, 200);
        add(cartB, "Apple", "10.00", 3, 200);
        assertTotal(cartA, "20.00");
        assertTotal(cartB, "30.00");
    }

    @Test
    void addItem_quantityOverflow_rejectsWithoutChangingCart() throws Exception {
        String cartId = UUID.randomUUID().toString();
        add(cartId, "Apple", "1.00", Integer.MAX_VALUE, 200);
        add(cartId, "Apple", "1.00", 1, 400);
        assertTotal(cartId, "2147483647.00");
    }

    @Test
    void addItem_concurrentRequests_preservesAllQuantities() throws Exception {
        ShoppingCartController controller = new ShoppingCartController();
        var request = new ShoppingCartController.AddItemRequest("Apple", new BigDecimal("1.00"), 1);
        int requests = 100;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            var tasks = IntStream.range(0, requests)
                    .<java.util.concurrent.Callable<Void>>mapToObj(i -> () -> {
                        controller.addItem("cart-concurrent", request);
                        return null;
                    }).toList();
            for (Future<Void> future : pool.invokeAll(tasks)) {
                future.get();
            }
            assertEquals(0, controller.getTotal("cart-concurrent").getBody()
                    .compareTo(new BigDecimal("100.00")));
        } finally {
            pool.shutdownNow();
        }
    }

    private void add(String cartId, String name, String price, int quantity, int expectedStatus)
            throws Exception {
        String json = "{\"itemName\":\"%s\",\"price\":%s,\"quantity\":%d}"
                .formatted(name, price, quantity);
        mockMvc.perform(post("/shop/carts/{cartId}/items", cartId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().is(expectedStatus));
    }

    private void assertTotal(String cartId, String expected) throws Exception {
        MvcResult response = mockMvc.perform(get("/shop/carts/{cartId}/total", cartId))
                .andExpect(status().isOk()).andReturn();
        BigDecimal actual = new BigDecimal(response.getResponse().getContentAsString());
        assertEquals(0, actual.compareTo(new BigDecimal(expected)));
    }
}