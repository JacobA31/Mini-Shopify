package com.minishopify.controller;

import com.minishopify.exception.EmptyCartException;
import com.minishopify.exception.InsufficientInventoryException;
import com.minishopify.exception.OrderNotFoundException;
import com.minishopify.exception.ProductNotFoundException;
import com.minishopify.model.CustomerOrder;
import com.minishopify.service.CartService;
import com.minishopify.service.CheckoutService;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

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
            // Security only lets logged-in customers check out, so principal is the customer.
            CustomerOrder order = checkoutService.checkout(principal.getName());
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
    public String confirmation(@PathVariable Long orderId, Principal principal, Model model) {
        CustomerOrder order = checkoutService.getOrder(orderId);
        // Only the customer who placed the order can see it (404, so order numbers can't be guessed).
        // Orders from before login have no customer and stay visible.
        String customer = order.getCustomerUsername();
        if (customer != null && !customer.equals(principal.getName())) {
            throw new OrderNotFoundException(orderId);
        }
        model.addAttribute("order", order);
        return "checkout/confirmation";
    }

}