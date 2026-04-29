package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.OrderRepo;
import com.app.nurseryServer.Repo.OrderItemRepo;
import com.app.nurseryServer.dto.OrderCreateRequest;
import com.app.nurseryServer.dto.OrderItemResponse;
import com.app.nurseryServer.dto.OrderResponse;
import com.app.nurseryServer.dto.OrderStatus;
import com.app.nurseryServer.dto.PaymentStatus;
import com.app.nurseryServer.model.Order;
import com.app.nurseryServer.model.OrderItem;
import com.app.nurseryServer.model.PaymentOrder;
import com.app.nurseryServer.model.Product;
import com.app.nurseryServer.model.User;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class OrderService {

    private final OrderRepo orderRepo;
    private final OrderItemRepo orderItemRepo;
    private final ProductService productService;
    private final DiscountService discountService;
    private final PaymentOrderService paymentOrderService;
    private final NotificationService notificationService;

    // Configuration constants (can be moved to application.properties)
    private static final BigDecimal TAX_RATE = new BigDecimal("0.10"); // 10%
    private static final BigDecimal SHIPPING_COST = new BigDecimal("5.00"); // $5 flat

    public OrderService(OrderRepo orderRepo, OrderItemRepo orderItemRepo, ProductService productService,
                        DiscountService discountService, PaymentOrderService paymentOrderService,
                        NotificationService notificationService) {
        this.orderRepo = orderRepo;
        this.orderItemRepo = orderItemRepo;
        this.productService = productService;
        this.discountService = discountService;
        this.paymentOrderService = paymentOrderService;
        this.notificationService = notificationService;
    }

    // ✅ Core business logic: Create order with full calculation
    public Order createOrder(User user, OrderCreateRequest request) {
        Order order = new Order();
        order.setUser(user);
        order.setAddress(request.address());
        order.setStatus(OrderStatus.PENDING);
        order.setBookingDate(LocalDateTime.now());

        // Step 1: Fetch products and create order items with server-calculated prices
        List<OrderItem> items = request.items().stream()
                .map(itemRequest -> {
                    Product product = productService.getProductByProductId(itemRequest.productId());

                    // Validate product exists
                    if (product == null) {
                        throw new RuntimeException("Product not found: " + itemRequest.productId());
                    }

                    // Validate stock - prevent overselling
                    if (product.getStockQuantity() < itemRequest.quantity()) {
                        throw new RuntimeException("Insufficient stock for product: " + itemRequest.productId() +
                                ". Available: " + product.getStockQuantity() + ", Requested: "
                                + itemRequest.quantity());
                    }

                    OrderItem item = new OrderItem();
                    item.setProduct(product);
                    item.setQuantity(itemRequest.quantity());
                    item.setPrice(product.getPrice()); // ✅ Server price, NOT frontend price
                    item.setOrder(order);
                    return item;
                })
                .collect(Collectors.toList());

        order.setItems(items);

        // Step 2: Calculate subtotal (sum of all items)
        BigDecimal subtotal = calculateSubtotal(items);

        // Step 3: Apply discount if provided
        BigDecimal discountAmount = applyDiscount(request.discountCode(), subtotal);

        // Step 4: Calculate taxes
        BigDecimal taxAmount = calculateTax(subtotal, discountAmount);

        // Step 5: Calculate shipping
        BigDecimal shippingCost = SHIPPING_COST;

        // Step 6: Calculate final total
        BigDecimal totalPrice = subtotal
                .subtract(discountAmount)
                .add(taxAmount)
                .add(shippingCost)
                .setScale(2, java.math.RoundingMode.HALF_UP);

        // Set calculated values
        order.setSubtotal(subtotal.setScale(2, java.math.RoundingMode.HALF_UP));
        order.setDiscountAmount(discountAmount.setScale(2, java.math.RoundingMode.HALF_UP));
        order.setTaxAmount(taxAmount);
        order.setShippingCost(shippingCost);
        order.setTotalPrice(totalPrice);

        // Save and return
        return orderRepo.save(order);
    }

    public List<Order> getAllOrders() {
        return orderRepo.findAll();
    }

    // ✅ Helper: Calculate subtotal
    private BigDecimal calculateSubtotal(List<OrderItem> items) {
        return items.stream()
                .map(item -> item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ✅ Helper: Apply discount
    private BigDecimal applyDiscount(String discountCode, BigDecimal subtotal) {
        BigDecimal discountAmount = BigDecimal.ZERO;

        if (discountCode != null && !discountCode.isBlank()) {
            try {
                // DiscountService returns discounted price, calculate discount amount
                BigDecimal discountedPrice = BigDecimal.valueOf(
                        discountService.applyDiscount(discountCode, subtotal.doubleValue()));
                discountAmount = subtotal.subtract(discountedPrice);
            } catch (Exception e) {
                throw new RuntimeException("Invalid or expired discount code: " + e.getMessage());
            }
        }

        return discountAmount;
    }

    // ✅ Helper: Calculate tax
    private BigDecimal calculateTax(BigDecimal subtotal, BigDecimal discountAmount) {
        return subtotal.subtract(discountAmount)
                .multiply(TAX_RATE)
                .setScale(2, java.math.RoundingMode.HALF_UP);
    }

    // ✅ Get order by ID
    public Order getOrderById(UUID id) {
        return orderRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found with id: " + id));
    }

    // ✅ Get order by order ID (surrogate key)
    public Order getOrderByOrderId(String orderId) {
        return orderRepo.findByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found: " + orderId));
    }

    // ✅ Verify that user owns the order
    public void verifyOrderOwnership(UUID orderId, String userId) {
        Order order = getOrderById(orderId);
        if (!order.getUser().getUserId().equals(userId)) {
            throw new RuntimeException("Unauthorized: This order does not belong to you");
        }
    }

    // ✅ Get user's orders
    public List<Order> getUserOrders(String userId) {
        return orderRepo.findByUserId(userId);
    }

    // ✅ Get orders by status
    public List<Order> getOrdersByStatus(OrderStatus status) {
        return orderRepo.findByStatus(status);
    }

    // ✅ Update order status
    public Order updateOrderStatus(String orderId, OrderStatus status) {
        Order order = getOrderByOrderId(orderId);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return order;
        }
        order.setStatus(status);
        return orderRepo.save(order);
    }

    // ✅ Cancel order with comprehensive real-world handling
    public Order cancelOrder(String orderId, String userId) {
        Order order = getOrderByOrderId(orderId);

        // ========== STEP 1: Verify authorization ==========
        if (!order.getUser().getUserId().equals(userId)) {
            throw new RuntimeException("Unauthorized: This order does not belong to you");
        }

        // ========== STEP 2: Validate cancellation eligibility ==========
        OrderStatus currentStatus = order.getStatus();
        if (currentStatus == OrderStatus.DELIVERED) {
            throw new RuntimeException("Cannot cancel a delivered order. Please contact support for returns.");
        }
        if (currentStatus == OrderStatus.CANCELLED) {
            throw new RuntimeException("Order is already cancelled");
        }
        if (currentStatus == OrderStatus.SHIPPED) {
            throw new RuntimeException(
                    "Cannot cancel a shipped order. Contact support for assistance - return/refund options available.");
        }

        // ========== STEP 3: Restore product stock ==========
        // This is critical for inventory management - restores stock to system
        for (OrderItem item : order.getItems()) {
            try {
                productService.increaseStock(item.getProduct().getId(), item.getQuantity());
            } catch (Exception e) {
                throw new RuntimeException("Failed to restore stock for product: " + item.getProduct().getName());
            }
        }

        // ========== STEP 4: Calculate refund amount ==========
        // Refund = (Subtotal - Discount) + Tax + Shipping
        // We refund what customer actually paid
        BigDecimal refundAmount = order.getSubtotal()
                .subtract(order.getDiscountAmount())
                .add(order.getTaxAmount())
                .add(order.getShippingCost())
                .setScale(2, java.math.RoundingMode.HALF_UP);

        // ========== STEP 5: Process payment refund (handle real-world payment)
        // ==========
        // Find associated payment order and process refund
        try {
            // Note: In real implementation, you might have a payment_order_id in Order
            // For now, we'll create logic that finds or marks for refund
            List<PaymentOrder> paymentOrders = paymentOrderService.getPaymentOrdersByOrderId(order.getId());

            for (PaymentOrder paymentOrder : paymentOrders) {
                // Only process refund if payment was already made
                if (paymentOrder.getStatus() == PaymentStatus.PAID ||
                        paymentOrder.getStatus() == PaymentStatus.ADVANCE_PAID) {

                    // In real-world: Call Razorpay refund API here
                    // paymentOrderService.processRefund(paymentOrder.getId(), refundAmount);

                    // For now, mark as refunded
                    paymentOrder.setStatus(PaymentStatus.REFUNDED);
                    paymentOrderService.updatePaymentOrder(paymentOrder);
                }
            }
        } catch (Exception e) {
            // Log refund failure but continue with order cancellation
            System.err.println("Warning: Failed to process refund: " + e.getMessage());
        }

        // ========== STEP 6: Update order status and timestamps ==========
        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(LocalDateTime.now());
        order.setRefundAmount(refundAmount);
        order.setCancellationReason("Customer requested cancellation");

        Order cancelledOrder = orderRepo.save(order);

        // ========== STEP 7: Send customer notification ==========
        try {
            String message = String.format(
                    "Your order #%s has been cancelled successfully. " +
                            "Refund amount: $%.2f will be processed to your account within 5-7 business days.",
                    orderId, refundAmount);
            notificationService.createNotification(
                    order.getUser(),
                    "Order Cancelled",
                    message);
        } catch (Exception e) {
            System.err.println("Warning: Failed to send notification: " + e.getMessage());
        }

        return cancelledOrder;
    }

    //  Add order item
    public void addOrderItem(String orderId, OrderItem item) {
        Order order = getOrderByOrderId(orderId);
        item.setOrder(order);
        orderItemRepo.save(item);
    }

    //  Get order items
    public List<OrderItem> getOrderItems(UUID orderId) {
        return orderItemRepo.findByOrderId(orderId);
    }

    //  Delete order
    public void deleteOrder(String orderId) {
        if (!orderRepo.existsOrderByOrderId(orderId)) {
            throw new RuntimeException("Order not found");
        }
        orderRepo.deleteOrderByOrderId(orderId);
    }

    public OrderResponse toOrderResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(item -> new OrderItemResponse(
                        item.getOrderItemId(),
                        item.getProduct().getProductId(),
                        item.getProduct().getName(),
                        item.getPrice(),
                        item.getQuantity()))
                .collect(Collectors.toList());

        return new OrderResponse(
                order.getOrderId(),
                order.getUser().getUserId(),
                itemResponses,
                order.getStatus(),
                order.getSubtotal(),
                order.getDiscountAmount(),
                order.getTaxAmount(),
                order.getShippingCost(),
                order.getTotalPrice(),
                order.getPricePaid(),
                order.getBookingDate(),
                order.getAddress(),
                order.getDeliveryDate(),
                // ✅ Include cancellation tracking fields
                order.getCancelledAt(),
                order.getRefundAmount(),
                order.getCancellationReason(),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}
