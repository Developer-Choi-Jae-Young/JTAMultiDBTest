package org.example.websocket.jtamultidbtest.payment.repository;

import org.example.websocket.jtamultidbtest.payment.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    void deleteByOrderId(Long orderId);
}
