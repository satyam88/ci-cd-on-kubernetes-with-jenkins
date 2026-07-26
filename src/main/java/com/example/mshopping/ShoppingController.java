package com.example.mshopping.controller;

import org.springframework.web.bind.annotation.*;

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
}