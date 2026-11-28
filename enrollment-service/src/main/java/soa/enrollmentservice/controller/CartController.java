package soa.enrollmentservice.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import soa.enrollmentservice.dto.CartItemRequest;
import soa.enrollmentservice.dto.CartMergeRequest;
import soa.enrollmentservice.dto.CartResponse;
import soa.enrollmentservice.service.CartService;

@RestController
@RequestMapping("/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart() {
        return ResponseEntity.ok(cartService.getCart());
    }

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addItem(@RequestBody CartItemRequest request) {
        return ResponseEntity.ok(cartService.addItem(request.getCourseId()));
    }

    @DeleteMapping("/items/{courseId}")
    public ResponseEntity<CartResponse> removeItem(@PathVariable Long courseId) {
        return ResponseEntity.ok(cartService.removeItem(courseId));
    }

    @DeleteMapping
    public ResponseEntity<CartResponse> clearCart() {
        return ResponseEntity.ok(cartService.clearCart());
    }

    @PostMapping("/merge")
    public ResponseEntity<CartResponse> mergeCart(@RequestBody CartMergeRequest request) {
        return ResponseEntity.ok(cartService.mergeCart(request.getCourseIds()));
    }
}
