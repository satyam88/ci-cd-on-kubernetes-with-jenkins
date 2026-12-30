package com.example.mshopping.controller;

import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class ShoppingController {

    // GET Request
    @GetMapping("/hello")
    public String getHello() {
        return "Hello, Welcome to MShopping!";
    }

    // POST Request
    @PostMapping("/hello")
    public String postHello(@RequestBody String message) {
        return "Received: " + message;
    }

    // ---- In-memory catalog ----

    private static final AtomicLong ID_SEQUENCE = new AtomicLong(1);

    private final List<Item> catalog = new ArrayList<>(List.of(
            new Item(ID_SEQUENCE.getAndIncrement(), "Cotton T-Shirt", Category.CLOTHES, 499.00, 120),
            new Item(ID_SEQUENCE.getAndIncrement(), "Denim Jacket", Category.CLOTHES, 2499.00, 35),
            new Item(ID_SEQUENCE.getAndIncrement(), "Running Shoes", Category.CLOTHES, 3199.00, 60),

            new Item(ID_SEQUENCE.getAndIncrement(), "Basmati Rice 5kg", Category.FOOD, 650.00, 200),
            new Item(ID_SEQUENCE.getAndIncrement(), "Organic Honey 500g", Category.FOOD, 349.00, 80),
            new Item(ID_SEQUENCE.getAndIncrement(), "Dark Chocolate Pack", Category.FOOD, 199.00, 150),

            new Item(ID_SEQUENCE.getAndIncrement(), "Wireless Earbuds", Category.ELECTRONICS, 2999.00, 45),
            new Item(ID_SEQUENCE.getAndIncrement(), "27-inch Monitor", Category.ELECTRONICS, 15999.00, 15),
            new Item(ID_SEQUENCE.getAndIncrement(), "Smartphone Charger 65W", Category.ELECTRONICS, 899.00, 90)
    ));

    // List all items, optionally filtered by category via ?category=CLOTHES
    @GetMapping("/items")
    public List<Item> getItems(@RequestParam(required = false) Category category) {
        if (category == null) {
            return catalog;
        }
        return catalog.stream()
                .filter(item -> item.category() == category)
                .collect(Collectors.toList());
    }

    // Get a single item by id
    @GetMapping("/items/{id}")
    public Item getItem(@PathVariable long id) {
        return catalog.stream()
                .filter(item -> item.id() == id)
                .findFirst()
                .orElseThrow(() -> new ItemNotFoundException(id));
    }

    // List distinct categories
    @GetMapping("/categories")
    public List<Category> getCategories() {
        return Arrays.asList(Category.values());
    }

    // Add a new item to the catalog
    @PostMapping("/items")
    public Item addItem(@RequestBody NewItemRequest request) {
        Item item = new Item(
                ID_SEQUENCE.getAndIncrement(),
                request.name(),
                request.category(),
                request.price(),
                request.stock()
        );
        catalog.add(item);
        return item;
    }

    // Update stock for an existing item
    @PutMapping("/items/{id}/stock")
    public Item updateStock(@PathVariable long id, @RequestBody StockUpdateRequest request) {
        Item existing = getItem(id);
        Item updated = new Item(existing.id(), existing.name(), existing.category(), existing.price(), request.stock());
        catalog.remove(existing);
        catalog.add(updated);
        return updated;
    }

    // Remove an item from the catalog
    @DeleteMapping("/items/{id}")
    public void deleteItem(@PathVariable long id) {
        Item existing = getItem(id);
        catalog.remove(existing);
    }

    @ExceptionHandler(ItemNotFoundException.class)
    @ResponseStatus(org.springframework.http.HttpStatus.NOT_FOUND)
    public Map<String, String> handleNotFound(ItemNotFoundException ex) {
        return Map.of("error", ex.getMessage());
    }

    // ---- Types ----

    public enum Category {
        CLOTHES, FOOD, ELECTRONICS
    }

    public record Item(long id, String name, Category category, double price, int stock) {
    }

    public record NewItemRequest(String name, Category category, double price, int stock) {
    }

    public record StockUpdateRequest(int stock) {
    }

    public static class ItemNotFoundException extends RuntimeException {
        public ItemNotFoundException(long id) {
            super("Item not found: " + id);
        }
    }
}