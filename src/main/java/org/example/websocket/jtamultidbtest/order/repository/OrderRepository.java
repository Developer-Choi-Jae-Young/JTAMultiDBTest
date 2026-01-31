package org.example.websocket.jtamultidbtest.order.repository;

import org.example.websocket.jtamultidbtest.order.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {
}
