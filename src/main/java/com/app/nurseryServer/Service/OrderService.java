package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.OrderRepo;
import com.app.nurseryServer.Repo.OrderItemRepo;
import com.app.nurseryServer.Repo.ProductRepo;
import com.app.nurseryServer.dto.OrderCreateRequest;
import com.app.nurseryServer.dto.OrderItemResponse;
import com.app.nurseryServer.dto.OrderResponse;
import com.app.nurseryServer.dto.OrderStatus;
import com.app.nurseryServer.model.Order;
import com.app.nurseryServer.model.OrderItem;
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
    private final NotificationService notificationService;
    private final ProductRepo productRepo;
    private static final BigDecimal TAX_RATE = new BigDecimal("0.10");
    private static final BigDecimal SHIPPING_COST = new BigDecimal("5.00");

    public OrderService(OrderRepo orderRepo, OrderItemRepo orderItemRepo, ProductService productService,
                        DiscountService discountService,
                        NotificationService notificationService, ProductRepo productRepo) {
        this.orderRepo = orderRepo;
        this.orderItemRepo = orderItemRepo;
        this.productService = productService;
        this.discountService = discountService;
        this.notificationService = notificationService;
        this.productRepo = productRepo;
    }

    // Create order after payment succeeds, decreases stock
    public Order createOrderAfterPayment(User user, OrderCreateRequest request) {
        Order order = new Order();
        order.setUser(user);
        order.setAddress(request.address());
        order.setStatus(OrderStatus.CONFIRMED);
        order.setBookingDate(LocalDateTime.now());

        List<OrderItem> items = request.items().stream()
                .map(itemRequest -> {
                    Product product = productService.getProductByProductId(itemRequest.productId());
                    if (product == null) {
                        throw new RuntimeException("Product not found: " + itemRequest.productId());
                    }
                    if (product.getStockQuantity() < itemRequest.quantity()) {
                        throw new RuntimeException("Insufficient stock for product: " + itemRequest.productId());
                    }
                    product.setStockQuantity(product.getStockQuantity() - itemRequest.quantity());
                    productRepo.save(product);
                    
                    OrderItem item = new OrderItem();
                    item.setProduct(product);
                    item.setQuantity(itemRequest.quantity());
                    item.setPrice(product.getPrice());
                    item.setOrder(order);
                    return item;
                })
                .collect(Collectors.toList());

        order.setItems(items);
        
        BigDecimal subtotal = calculateSubtotal(items);
        BigDecimal discountAmount = applyDiscount(request.discountCode(), subtotal);
        BigDecimal taxAmount = calculateTax(subtotal, discountAmount);
        BigDecimal shippingCost = SHIPPING_COST;
        BigDecimal totalPrice = subtotal
                .subtract(discountAmount)
                .add(taxAmount)
                .add(shippingCost)
                .setScale(2, java.math.RoundingMode.HALF_UP);

        order.setSubtotal(subtotal.setScale(2, java.math.RoundingMode.HALF_UP));
        order.setDiscountAmount(discountAmount.setScale(2, java.math.RoundingMode.HALF_UP));
        order.setTaxAmount(taxAmount);
        order.setShippingCost(shippingCost);
        order.setTotalPrice(totalPrice);

        return orderRepo.save(order);
    }

    // Calculate amounts without persisting (for payment initiation)
    public Order calculateOrderAmounts(OrderCreateRequest request) {
        Order order = new Order();
        order.setAddress(request.address());
        order.setStatus(OrderStatus.PENDING);
        order.setBookingDate(LocalDateTime.now());

        List<OrderItem> items = request.items().stream()
                .map(itemRequest -> {
                    Product product = productService.getProductByProductId(itemRequest.productId());
                    if (product == null) {
                        throw new RuntimeException("Product not found: " + itemRequest.productId());
                    }
                    if (product.getStockQuantity() < itemRequest.quantity()) {
                        throw new RuntimeException("Insufficient stock for product: " + itemRequest.productId());
                    }
                    OrderItem item = new OrderItem();
                    item.setProduct(product);
                    item.setQuantity(itemRequest.quantity());
                    item.setPrice(product.getPrice());
                    return item;
                })
                .collect(Collectors.toList());

        order.setItems(items);
        
        BigDecimal subtotal = calculateSubtotal(items);
        BigDecimal discountAmount = applyDiscount(request.discountCode(), subtotal);
        BigDecimal taxAmount = calculateTax(subtotal, discountAmount);
        BigDecimal shippingCost = SHIPPING_COST;
        BigDecimal totalPrice = subtotal
                .subtract(discountAmount)
                .add(taxAmount)
                .add(shippingCost)
                .setScale(2, java.math.RoundingMode.HALF_UP);

        order.setSubtotal(subtotal.setScale(2, java.math.RoundingMode.HALF_UP));
        order.setDiscountAmount(discountAmount.setScale(2, java.math.RoundingMode.HALF_UP));
        order.setTaxAmount(taxAmount);
        order.setShippingCost(shippingCost);
        order.setTotalPrice(totalPrice);

        return order;
    }

    public List<Order> getAllOrders() {
        return orderRepo.findAll();
    }

    public Order getOrderById(UUID id) {
        return orderRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found with id: " + id));
    }

    private BigDecimal calculateSubtotal(List<OrderItem> items) {
        return items.stream()
                .map(item -> item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal applyDiscount(String discountCode, BigDecimal subtotal) {
        BigDecimal discountAmount = BigDecimal.ZERO;

        if (discountCode != null && !discountCode.isBlank()) {
            try {
                BigDecimal discountedPrice = BigDecimal.valueOf(
                        discountService.applyDiscount(discountCode, subtotal.doubleValue()));
                discountAmount = subtotal.subtract(discountedPrice);
            } catch (Exception e) {
                throw new RuntimeException("Invalid or expired discount code: " + e.getMessage());
            }
        }
        return discountAmount;
    }

    private BigDecimal calculateTax(BigDecimal subtotal, BigDecimal discountAmount) {
        return subtotal.subtract(discountAmount)
                .multiply(TAX_RATE)
                .setScale(2, java.math.RoundingMode.HALF_UP);
    }



    public Order getOrderByOrderId(String orderId) {
        return orderRepo.findByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found: " + orderId));
    }



    public List<Order> getUserOrders(String userId) {
        return orderRepo.findByUserId(userId);
    }

    public List<Order> getOrdersByStatus(OrderStatus status) {
        return orderRepo.findByStatus(status);
    }

    public Order updateOrderStatus(String orderId, OrderStatus status) {
        Order order = getOrderByOrderId(orderId);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return order;
        }
        order.setStatus(status);
        return orderRepo.save(order);
    }

    public Order cancelOrder(String orderId, String userId) {
        Order order = getOrderByOrderId(orderId);

        if (!order.getUser().getUserId().equals(userId)) {
            throw new RuntimeException("Unauthorized: This order does not belong to you");
        }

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

        for (OrderItem item : order.getItems()) {
            try {
                productService.increaseStock(item.getProduct().getId(), item.getQuantity());
            } catch (Exception e) {
                throw new RuntimeException("Failed to restore stock for product: " + item.getProduct().getName());
            }
        }

        BigDecimal refundAmount = order.getSubtotal()
                .subtract(order.getDiscountAmount())
                .add(order.getTaxAmount())
                .add(order.getShippingCost())
                .setScale(2, java.math.RoundingMode.HALF_UP);

        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(LocalDateTime.now());
        order.setRefundAmount(refundAmount);
        order.setCancellationReason("Customer requested cancellation");

        Order cancelledOrder = orderRepo.save(order);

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

    public List<OrderItem> getOrderItems(UUID orderId) {
        return orderItemRepo.findByOrderId(orderId);
    }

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
                order.getCancelledAt(),
                order.getRefundAmount(),
                order.getCancellationReason(),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}
