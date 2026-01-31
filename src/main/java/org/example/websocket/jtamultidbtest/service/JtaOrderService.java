package org.example.websocket.jtamultidbtest.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.websocket.jtamultidbtest.order.entity.Order;
import org.example.websocket.jtamultidbtest.order.repository.OrderRepository;
import org.example.websocket.jtamultidbtest.payment.entity.Payment;
import org.example.websocket.jtamultidbtest.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * JTA 기반 주문 서비스
 * 
 * @Transactional 어노테이션을 사용하여 멀티 데이터베이스에 대한
 * 글로벌 트랜잭션을 관리합니다.
 * 
 * 핵심:
 * - 하나의 @Transactional 안에서 Order DB와 Payment DB 모두 접근
 * - 하나라도 실패하면 전체 자동 롤백 (2-Phase Commit)
 * - 보상 트랜잭션 불필요
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JtaOrderService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;

    /**
     * JTA를 사용한 주문 처리 - 성공 케이스
     * 
     * Order DB와 Payment DB에 대한 작업이 하나의 글로벌 트랜잭션으로 묶입니다.
     * 모두 성공하면 커밋, 하나라도 실패하면 전체 롤백됩니다.
     */
    @Transactional
    public Long processOrderWithJta(String productName, Integer quantity, Long amount) {
        log.info("=== JTA 트랜잭션 시작 ===");
        
        // Step 1: Order DB에 주문 저장
        Order order = new Order(productName, quantity, amount);
        Order savedOrder = orderRepository.save(order);
        log.info("주문 생성 완료: ID={}", savedOrder.getId());
        
        // Step 2: Payment DB에 결제 저장
        Payment payment = new Payment(savedOrder.getId(), amount);
        payment.approve();
        paymentRepository.save(payment);
        log.info("결제 처리 완료: OrderID={}, Amount={}", savedOrder.getId(), amount);

        // Step 3: 주문 확정
        savedOrder.confirm();
        orderRepository.save(savedOrder);
        log.info("주문 확정 완료: ID={}", savedOrder.getId());

        log.info("=== JTA 트랜잭션 커밋 대기 중 ===");
        // 메서드 종료 시 JTA가 2PC로 모든 DB에 커밋
        
        return savedOrder.getId();
    }

    /**
     * JTA를 사용한 주문 처리 - 실패 케이스
     * 
     * 중간에 예외가 발생하면 JTA가 자동으로 전체 롤백합니다.
     * 보상 트랜잭션을 직접 작성할 필요가 없습니다.
     */
    @Transactional
    public Long processOrderWithJtaFailure(String productName, Integer quantity, Long amount) {
        log.info("=== JTA 트랜잭션 시작 (실패 시나리오) ===");
        
        // Step 1: Order DB에 주문 저장
        Order order = new Order(productName, quantity, amount);
        Order savedOrder = orderRepository.save(order);
        log.info("주문 생성 완료: ID={}", savedOrder.getId());
        
        // Step 2: Payment DB에 결제 저장
        Payment payment = new Payment(savedOrder.getId(), amount);
        paymentRepository.save(payment);
        log.info("결제 데이터 저장 완료");
        
        // Step 3: 의도적인 예외 발생
        if (amount > 1000000L) {
            log.error("결제 금액이 너무 큽니다: {}", amount);
            throw new RuntimeException("결제 한도 초과: " + amount);
        }
        
        payment.approve();
        savedOrder.confirm();
        
        return savedOrder.getId();
        // 예외 발생 시 JTA가 자동으로 Order DB와 Payment DB 모두 롤백
    }

    /**
     * 타임아웃 테스트용
     * 
     * JTA 트랜잭션 타임아웃을 테스트합니다.
     */
    @Transactional(timeout = 2) // 2초 타임아웃
    public Long processOrderWithTimeout(String productName, Integer quantity, Long amount) 
            throws InterruptedException {
        log.info("=== JTA 타임아웃 테스트 시작 ===");
        
        Order order = new Order(productName, quantity, amount);
        Order savedOrder = orderRepository.save(order);
        
        // 의도적으로 3초 대기 (타임아웃 2초 초과)
        log.info("3초 대기 시작...");
        Thread.sleep(3000);
        
        Payment payment = new Payment(savedOrder.getId(), amount);
        paymentRepository.save(payment);
        
        return savedOrder.getId();
        // 타임아웃 발생 시 자동 롤백
    }
}
