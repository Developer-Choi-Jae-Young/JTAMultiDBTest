package org.example.websocket.jtamultidbtest.order.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "orders")
@Getter
@NoArgsConstructor
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;
    
    private String productName;
    private Integer quantity;
    private Long amount;
    
    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    public Order(String productName, Integer quantity, Long amount) {
        this.productName = productName;
        this.quantity = quantity;
        this.amount = amount;
        this.status = OrderStatus.PENDING;
    }

    public void confirm() {
        this.status = OrderStatus.CONFIRMED;
    }

    public void cancel() {
        this.status = OrderStatus.CANCELLED;
    }
}
