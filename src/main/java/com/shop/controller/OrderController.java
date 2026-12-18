package com.shop.controller;

import com.shop.dto.OrderHistDto;
import com.shop.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@Controller
@RequiredArgsConstructor
public class OrderController {
    private static final String PAYMENT_DISABLED_MESSAGE = "결제 기능은 현재 제공하지 않습니다.";

    private final OrderService orderService;

    @PostMapping("/order")
    public @ResponseBody ResponseEntity<String> order() {
        return new ResponseEntity<>(PAYMENT_DISABLED_MESSAGE, HttpStatus.SERVICE_UNAVAILABLE);
    }

    @GetMapping("/orders/{page}")
    public String orderHist(@PathVariable("page") int page, Principal principal, Model model) {
        Pageable pageable = PageRequest.of(page, 5);
        Page<OrderHistDto> orderHistDtoList = orderService.getOrderList(principal.getName(), pageable);
        model.addAttribute("orders", orderHistDtoList);
        model.addAttribute("page", pageable.getPageNumber());
        model.addAttribute("maxPage", pageable.getPageSize());
        return "order/orderHist";
    }

    @GetMapping("/orders")
    public String orderHist(Principal principal, Model model) {
        return orderHist(0, principal, model);
    }

    @PostMapping("/order/{orderId}/cancel")
    public @ResponseBody ResponseEntity<String> cancelOrder() {
        return new ResponseEntity<>(PAYMENT_DISABLED_MESSAGE, HttpStatus.SERVICE_UNAVAILABLE);
    }

}
