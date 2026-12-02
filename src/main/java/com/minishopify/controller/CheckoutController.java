package com.minishopify.controller;

import java.security.Principal;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.minishopify.exception.EmptyCartException;
import com.minishopify.exception.InsufficientInventoryException;
import com.minishopify.exception.ProductNotFoundException;
import com.minishopify.model.CustomerOrder;
import com.minishopify.service.CartService;
import com.minishopify.service.CheckoutService;

/** Handles checkout submission and the resulting order confirmation page. */
@Controller
public class CheckoutController {

    private final CheckoutService checkoutService;
    private final CartService cartService;

    public CheckoutController(CheckoutService checkoutService, CartService cartService) {
        this.checkoutService = checkoutService;
        this.cartService = cartService;
    }

    /**
     * A visitor's Checkout button is a GET (see cart/view.html): Spring Security sends them to the
     * login page, then back here, and this sends them on to their cart, which is kept across login.
     */
    @GetMapping("/checkout")
    public String backToCart() {
        return "redirect:/cart";
    }

    @PostMapping("/checkout")
    public String checkout(Principal principal, RedirectAttributes redirectAttributes) {
        try {
            // principal is null when nobody is logged in.
            String customerUsername = principal == null ? null : principal.getName();
            CustomerOrder order = checkoutService.checkout(customerUsername);
            // The service transaction has committed before it returns to this controller.
            cartService.clearCart();
            return "redirect:/checkout/confirmation/" + order.getId();
        } catch (EmptyCartException | InsufficientInventoryException | ProductNotFoundException e) {
            redirectAttributes.addFlashAttribute("cartError", e.getMessage());
        } catch (OptimisticLockingFailureException e) {
            redirectAttributes.addFlashAttribute("cartError",
                    "Inventory changed while checking out. Please review your cart and try again.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("cartError", e.getMessage());
        }
        return "redirect:/cart";
    }

    @GetMapping("/checkout/confirmation/{orderId}")
    public String confirmation(@PathVariable Long orderId, Model model) {
        model.addAttribute("order", checkoutService.getOrder(orderId));
        return "checkout/confirmation";
    }

}