package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.OrderRepo;
import com.app.nurseryServer.Repo.ProductRepo;
import com.app.nurseryServer.dto.OrderCreateRequest;
import com.app.nurseryServer.dto.OrderItemResponse;
import com.app.nurseryServer.dto.OrderResponse;
import com.app.nurseryServer.dto.OrderStatus;
import com.app.nurseryServer.dto.CheckoutItemSnapshot;
import com.app.nurseryServer.dto.CheckoutSnapshot;
import com.app.nurseryServer.model.Order;
import com.app.nurseryServer.model.OrderItem;
import com.app.nurseryServer.model.Product;
import com.app.nurseryServer.model.User;
import com.app.nurseryServer.model.PaymentOrder;
import com.app.nurseryServer.Repo.PaymentOrderRepo;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.transaction.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class OrderService {

    private final OrderRepo orderRepo;
    private final ProductService productService;
    private final DiscountService discountService;
    private final NotificationService notificationService;
    private final ProductRepo productRepo;
    private final PaymentOrderRepo paymentOrderRepo;
    private static final BigDecimal SHIPPING_COST = new BigDecimal("5.00");
    private final TaxEngine taxEngine;

    public OrderService(OrderRepo orderRepo, ProductService productService,
                        DiscountService discountService,
                        NotificationService notificationService, ProductRepo productRepo,
                        PaymentOrderRepo paymentOrderRepo, TaxEngine taxEngine) {
        this.orderRepo = orderRepo;
        this.productService = productService;
        this.discountService = discountService;
        this.notificationService = notificationService;
        this.productRepo = productRepo;
        this.paymentOrderRepo = paymentOrderRepo;
        this.taxEngine = taxEngine;
    }

    /**
     * Captures server-calculated checkout data and deducts it from available
     * inventory before the customer is sent to the payment gateway.
     */
    public CheckoutSnapshot reserveStockAndCreateSnapshot(OrderCreateRequest request) {
        Map<String, Integer> quantitiesByProductId = new LinkedHashMap<>();
        for (var item : request.items()) {
            quantitiesByProductId.merge(item.productId(), item.quantity(), Integer::sum);
        }

        List<CheckoutItemSnapshot> items = quantitiesByProductId.entrySet().stream()
                .map(entry -> {
                    Product product = productService.getProductByProductId(entry.getKey());
                    int quantity = entry.getValue();
                    if (product.getStockQuantity() < quantity) {
                        throw new RuntimeException("Insufficient stock for product: " + entry.getKey());
                    }

                    product.setStockQuantity(product.getStockQuantity() - quantity);
                    // Flush before contacting Razorpay so optimistic-lock
                    // conflicts are detected before an external payment order exists.
                    productRepo.saveAndFlush(product);

                    return new CheckoutItemSnapshot(
                            product.getId(),
                            product.getProductId(),
                            product.getName(),
                            product.getPrice(),
                            product.getTaxRate() == null ? BigDecimal.ZERO : product.getTaxRate(),
                            quantity
                    );
                })
                .collect(Collectors.toList());

        BigDecimal subtotal = items.stream()
                .map(item -> item.unitPrice().multiply(BigDecimal.valueOf(item.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal discountAmount = applyDiscount(request.discountCode(), subtotal);
        BigDecimal taxAmount = items.stream()
                .map(item -> {
                    BigDecimal itemGross = item.unitPrice().multiply(BigDecimal.valueOf(item.quantity()));
                    BigDecimal itemDiscount = discountAmount.multiply(itemGross).divide(subtotal, 2, java.math.RoundingMode.HALF_UP);
                    return taxEngine.calculate(itemGross.subtract(itemDiscount), item.taxRate(),
                            request.shippingAddress().state()).total();
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal shippingCost = SHIPPING_COST;
        BigDecimal totalPrice = subtotal
                .subtract(discountAmount)
                .add(taxAmount)
                .add(shippingCost)
                .setScale(2, java.math.RoundingMode.HALF_UP);

        return new CheckoutSnapshot(
                items,
                request.shippingAddress(),
                request.discountCode(),
                subtotal.setScale(2, java.math.RoundingMode.HALF_UP),
                discountAmount.setScale(2, java.math.RoundingMode.HALF_UP),
                taxAmount,
                shippingCost,
                totalPrice
        );
    }

    /** Creates a final order from the immutable, pre-payment checkout state. */
    public Order createOrderFromPaidCheckout(User user, CheckoutSnapshot snapshot) {
        Order order = new Order();
        order.setUser(user);
        order.setAddress(snapshot.shippingAddress().formatted());
        order.setStatus(OrderStatus.CONFIRMED);
        order.setBookingDate(LocalDateTime.now());

        List<OrderItem> items = snapshot.items().stream()
                .map(itemSnapshot -> {
                    Product product = productRepo.findById(itemSnapshot.productDatabaseId())
                            .orElseThrow(() -> new RuntimeException(
                                    "Product is no longer available: " + itemSnapshot.productId()));
                    OrderItem item = new OrderItem();
                    item.setProduct(product);
                    item.setQuantity(itemSnapshot.quantity());
                    item.setPrice(itemSnapshot.unitPrice());
                    var tax = taxEngine.calculate(
                            itemSnapshot.unitPrice().multiply(BigDecimal.valueOf(itemSnapshot.quantity())),
                            itemSnapshot.taxRate(),
                            snapshot.shippingAddress().state());
                    item.setTaxRate(tax.rate());
                    item.setCgstAmount(tax.cgst());
                    item.setSgstAmount(tax.sgst());
                    item.setIgstAmount(tax.igst());
                    item.setTaxAmount(tax.total());
                    item.setTaxType(tax.type());
                    item.setOrder(order);
                    return item;
                })
                .collect(Collectors.toList());

        order.setItems(items);
        order.setSubtotal(snapshot.subtotal());
        order.setDiscountAmount(snapshot.discountAmount());
        order.setTaxAmount(snapshot.taxAmount());
        order.setShippingCost(snapshot.shippingCost());
        order.setTotalPrice(snapshot.totalPrice());

        return orderRepo.save(order);
    }

    /** Releases inventory for a failed or expired payment attempt. */
    public void releaseReservedStock(CheckoutSnapshot snapshot) {
        for (CheckoutItemSnapshot item : snapshot.items()) {
            Product product = productRepo.findById(item.productDatabaseId())
                    .orElseThrow(() -> new RuntimeException(
                            "Cannot release stock for missing product: " + item.productId()));
            product.setStockQuantity(product.getStockQuantity() + item.quantity());
            productRepo.save(product);
        }
    }


    public Page<Order> getAllOrders(Pageable pageable) {
        return orderRepo.findAll(pageable);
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

    public Order getOrderByOrderId(String orderId) {
        return orderRepo.findDetailedByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found: " + orderId));
    }



    public Page<Order> getUserOrders(String userId, Pageable pageable) {
        return orderRepo.findByUserId(userId, pageable);
    }

    public Page<Order> getOrdersByStatus(OrderStatus status, Pageable pageable) {
        return orderRepo.findByStatus(status, pageable);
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


    public void deleteOrder(String orderId) {
        if (!orderRepo.existsOrderByOrderId(orderId)) {
            throw new RuntimeException("Order not found");
        }
        orderRepo.deleteOrderByOrderId(orderId);
    }

    public OrderResponse toOrderResponse(Order order) {
        PaymentOrder paymentOrder = getPaymentOrderForOrder(order);
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(item -> new OrderItemResponse(
                        item.getOrderItemId(),
                        item.getProduct().getProductId(),
                        item.getProduct().getName(),
                        item.getPrice(),
                        item.getQuantity(),
                        item.getTaxRate(),
                        item.getCgstAmount(),
                        item.getSgstAmount(),
                        item.getIgstAmount(),
                        item.getTaxAmount(),
                        item.getTaxType()))
                .collect(Collectors.toList());

        return new OrderResponse(
                order.getOrderId(),
                order.getUser().getUserId(),
                order.getUser().getName(),
                order.getUser().getEmail(),
                order.getUser().getPhoneNumber(),
                paymentOrder == null ? null : paymentOrder.getPaymentOrderId(),
                paymentOrder == null ? null : paymentOrder.getRazorpayOrderId(),
                paymentOrder == null ? null : paymentOrder.getRazorpayPaymentId(),
                paymentOrder == null ? null : paymentOrder.getStatus(),
                paymentOrder == null ? null : paymentOrder.getCurrency(),
                paymentOrder == null ? null : paymentOrder.getCreatedAt(),
                paymentOrder == null ? null : paymentOrder.getExpiresAt(),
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

    private PaymentOrder getPaymentOrderForOrder(Order order) {
        PaymentOrder linkedPaymentOrder = order.getPaymentOrder();
        if (linkedPaymentOrder != null) {
            return linkedPaymentOrder;
        }

        // Resolve the public surrogate orderId to the Order UUID before following
        // the payment relationship. Receipt lookup preserves compatibility with
        // older paid orders created before the entity relation was populated.
        Order persistedOrder = orderRepo.findByOrderId(order.getOrderId())
                .orElseThrow(() -> new RuntimeException("Order not found: " + order.getOrderId()));
        UUID internalOrderId = persistedOrder.getId();
        return paymentOrderRepo.findByOrder_Id(internalOrderId)
                .orElseGet(() -> paymentOrderRepo.findByReceipt(persistedOrder.getOrderId()).orElse(null));
    }
}
