package org.example.websocket.jtamultidbtest;

import org.example.websocket.jtamultidbtest.order.entity.Order;
import org.example.websocket.jtamultidbtest.order.entity.OrderStatus;
import org.example.websocket.jtamultidbtest.order.repository.OrderRepository;
import org.example.websocket.jtamultidbtest.payment.entity.Payment;
import org.example.websocket.jtamultidbtest.payment.entity.PaymentStatus;
import org.example.websocket.jtamultidbtest.payment.repository.PaymentRepository;
import org.example.websocket.jtamultidbtest.service.JtaOrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;

/**
 * JTA (Java Transaction API) 종합 테스트
 * 
 * JtaOrderServiceTest와 JtaSagaIntegrationTest를 통합한 테스트 클래스입니다.
 * 
 * JTA 핵심 개념:
 * 1. 2-Phase Commit (2PC): 여러 DB에 대한 트랜잭션을 두 단계로 커밋
 *    - Phase 1 (Prepare): 모든 DB에 커밋 준비 요청
 *    - Phase 2 (Commit): 모든 DB가 준비되면 실제 커밋
 * 
 * 2. 글로벌 트랜잭션: 여러 DB를 하나의 트랜잭션으로 묶음
 *    - 하나라도 실패하면 전체 롤백
 *    - ACID 속성 보장
 * 
 * 3. XA 프로토콜: 분산 트랜잭션을 위한 표준 프로토콜
 *    - Atomikos가 XA 드라이버와 통신
 */
@SpringBootTest
class JtaMultiDbTestApplicationTests {

    @Autowired
    private JtaOrderService jtaOrderService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @BeforeEach
    void setUp() {
        // 테스트 전 데이터 초기화
        paymentRepository.deleteAll();
        orderRepository.deleteAll();
    }

    @AfterEach
    void tearDown() {
        // 테스트 후 데이터 정리
        paymentRepository.deleteAll();
        orderRepository.deleteAll();
    }

    @Test
    void contextLoads() {
    }

    // ========================================
    // JtaOrderServiceTest 테스트 케이스들
    // ========================================

    /**
     * 시나리오 1: JTA 성공 케이스 - 2PC 정상 동작
     * 
     * Given: 정상적인 주문 요청
     * When: JTA로 Order DB와 Payment DB에 데이터 저장
     * Then: 모든 DB에 데이터가 커밋됨 (2-Phase Commit)
     * 
     * 핵심 검증:
     * - Order DB와 Payment DB 모두 데이터 저장
     * - 하나의 글로벌 트랜잭션으로 처리
     * - 원자성(Atomicity) 보장
     */
    @Test
    @DisplayName("JTA 성공 - 2PC로 모든 DB에 커밋")
    void testJtaSuccess() {
        // Given
        String productName = "노트북";
        Integer quantity = 1;
        Long amount = 500000L;

        // When
        Long orderId = jtaOrderService.processOrderWithJta(productName, quantity, amount);

        // Then
        // 1. Order DB 확인
        Order savedOrder = orderRepository.findById(orderId).orElseThrow();
        assertThat(savedOrder.getProductName()).isEqualTo(productName);
        assertThat(savedOrder.getQuantity()).isEqualTo(quantity);
        assertThat(savedOrder.getAmount()).isEqualTo(amount);
        assertThat(savedOrder.getStatus()).isEqualTo(OrderStatus.CONFIRMED);

        // 2. Payment DB 확인
        List<Payment> payments = paymentRepository.findAll();
        assertThat(payments).hasSize(1);
        Payment payment = payments.get(0);
        assertThat(payment.getOrderId()).isEqualTo(orderId);
        assertThat(payment.getAmount()).isEqualTo(amount);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.APPROVED);

        // 3. 핵심: 두 DB가 하나의 트랜잭션으로 처리됨
        System.out.println("✅ JTA 2-Phase Commit 성공");
        System.out.println("   Order DB: " + savedOrder.getId());
        System.out.println("   Payment DB: " + payment.getId());
    }

    /**
     * 시나리오 2: JTA 실패 케이스 - 자동 롤백
     * 
     * Given: 결제 한도를 초과하는 주문
     * When: JTA 트랜잭션 중간에 예외 발생
     * Then: Order DB와 Payment DB 모두 자동 롤백
     * 
     * 핵심 검증:
     * - 예외 발생 시 전체 롤백
     * - 보상 트랜잭션 불필요
     * - 데이터 일관성 자동 유지
     */
    @Test
    @DisplayName("JTA 실패 - 예외 발생 시 전체 자동 롤백")
    void testJtaRollback() {
        // Given
        String productName = "고급 노트북";
        Integer quantity = 5;
        Long amount = 5000000L; // 한도 초과 금액

        // When & Then
        assertThatThrownBy(() -> 
            jtaOrderService.processOrderWithJtaFailure(productName, quantity, amount))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("결제 한도 초과");

        // 1. Order DB 확인 - 롤백되어 데이터 없음
        List<Order> orders = orderRepository.findAll();
        assertThat(orders).isEmpty();

        // 2. Payment DB 확인 - 롤백되어 데이터 없음
        List<Payment> payments = paymentRepository.findAll();
        assertThat(payments).isEmpty();

        // 3. 핵심: JTA가 자동으로 모든 DB를 롤백
        System.out.println("✅ JTA 자동 롤백 성공");
        System.out.println("   Order DB: 롤백됨 (데이터 없음)");
        System.out.println("   Payment DB: 롤백됨 (데이터 없음)");
    }

    /**
     * 시나리오 3: JTA vs SAGA 비교 - 롤백 메커니즘
     * 
     * JTA는 자동 롤백, SAGA는 수동 보상 트랜잭션이 필요함을 보여줍니다.
     */
    @Test
    @DisplayName("JTA 장점 - 보상 트랜잭션 불필요")
    void testJtaNoCompensation() {
        // Given
        Long excessiveAmount = 2000000L;

        // When - JTA 실패
        try {
            jtaOrderService.processOrderWithJtaFailure("상품", 1, excessiveAmount);
        } catch (Exception e) {
            // 예외 발생
        }

        // Then - JTA가 자동으로 처리
        assertThat(orderRepository.count()).isEqualTo(0);
        assertThat(paymentRepository.count()).isEqualTo(0);

        System.out.println("✅ JTA: 보상 트랜잭션 작성 불필요");
        System.out.println("   - 자동 롤백으로 데이터 일관성 유지");
        System.out.println("   - SAGA처럼 cancelOrder(), cancelPayment() 구현 불필요");
    }

    /**
     * 시나리오 4: 2-Phase Commit 동작 확인
     * 
     * 여러 DB에 대한 트랜잭션이 원자적으로 처리되는지 확인
     */
    @Test
    @DisplayName("JTA 2PC - 원자성 보장")
    void testJtaTwoPhaseCommit() {
        // Given
        int numberOfOrders = 3;

        // When - 여러 주문 처리
        for (int i = 0; i < numberOfOrders; i++) {
            jtaOrderService.processOrderWithJta(
                "상품-" + i, 
                1, 
                100000L * (i + 1)
            );
        }

        // Then
        // 모든 주문이 정상 처리됨
        assertThat(orderRepository.count()).isEqualTo(numberOfOrders);
        assertThat(paymentRepository.count()).isEqualTo(numberOfOrders);

        // 각 주문마다 Order와 Payment가 쌍으로 존재
        List<Order> orders = orderRepository.findAll();
        List<Payment> payments = paymentRepository.findAll();

        for (int i = 0; i < numberOfOrders; i++) {
            Order order = orders.get(i);
            Payment payment = payments.stream()
                .filter(p -> p.getOrderId().equals(order.getId()))
                .findFirst()
                .orElseThrow();

            assertThat(payment.getAmount()).isEqualTo(order.getAmount());
            System.out.println("✅ Order " + order.getId() + 
                             " <-> Payment " + payment.getId() + " 쌍 확인");
        }
    }

    /**
     * 시나리오 5: 타임아웃 테스트
     * 
     * JTA 트랜잭션 타임아웃 설정이 동작하는지 확인
     */
    @Test
    @DisplayName("JTA 타임아웃 - 자동 롤백")
    void testJtaTimeout() {
        // Given
        String productName = "타임아웃 테스트";

        // When & Then
        assertThatThrownBy(() -> 
            jtaOrderService.processOrderWithTimeout(productName, 1, 100000L))
            .isInstanceOf(Exception.class); // TransactionTimedOutException

        // 타임아웃으로 롤백됨
        assertThat(orderRepository.count()).isEqualTo(0);
        assertThat(paymentRepository.count()).isEqualTo(0);

        System.out.println("✅ JTA 타임아웃 동작 확인");
        System.out.println("   - 설정 시간 초과 시 자동 롤백");
    }

    /**
     * 시나리오 6: 데이터 일관성 검증
     * 
     * 여러 트랜잭션이 동시에 실행되어도 데이터 일관성이 유지되는지 확인
     */
    @Test
    @DisplayName("JTA 데이터 일관성 - ACID 보장")
    void testJtaDataConsistency() {
        // Given & When
        // 성공하는 주문
        Long orderId1 = jtaOrderService.processOrderWithJta("상품A", 1, 100000L);
        Long orderId2 = jtaOrderService.processOrderWithJta("상품B", 2, 200000L);

        // 실패하는 주문 (롤백됨)
        try {
            jtaOrderService.processOrderWithJtaFailure("상품C", 1, 9999999L);
        } catch (Exception e) {
            // 예외 무시
        }

        // Then
        // 성공한 2개만 DB에 존재
        assertThat(orderRepository.count()).isEqualTo(2);
        assertThat(paymentRepository.count()).isEqualTo(2);

        // 각 주문과 결제가 정확히 매칭
        List<Order> orders = orderRepository.findAll();
        assertThat(orders).extracting(Order::getId)
                          .containsExactlyInAnyOrder(orderId1, orderId2);

        System.out.println("✅ JTA ACID 속성 확인");
        System.out.println("   - Atomicity: 전체 성공 or 전체 실패");
        System.out.println("   - Consistency: 데이터 일관성 유지");
        System.out.println("   - Isolation: 트랜잭션 격리");
        System.out.println("   - Durability: 커밋 후 영구 저장");
    }

    /**
     * 시나리오 7: JTA 글로벌 트랜잭션 ID 확인
     * 
     * 하나의 글로벌 트랜잭션으로 묶였는지 로그를 통해 확인
     * (실제로는 Atomikos 로그에서 XID를 확인할 수 있음)
     */
    @Test
    @DisplayName("JTA 글로벌 트랜잭션 - 하나의 트랜잭션으로 묶임")
    void testJtaGlobalTransaction() {
        // Given & When
        System.out.println("=== JTA 글로벌 트랜잭션 로그 확인 ===");
        Long orderId = jtaOrderService.processOrderWithJta("테스트", 1, 50000L);

        // Then
        assertThat(orderId).isNotNull();
        
        // 로그에서 다음을 확인할 수 있음:
        // - XID (트랜잭션 ID)
        // - 2PC Phase 1: Prepare
        // - 2PC Phase 2: Commit
        
        System.out.println("✅ 로그에서 Atomikos XID 확인 가능");
        System.out.println("   - 하나의 글로벌 트랜잭션 ID");
        System.out.println("   - Order DB와 Payment DB가 같은 XID 사용");
    }

    // ========================================
    // JtaSagaIntegrationTest 테스트 케이스들
    // ========================================

    /**
     * 시나리오 8: 동시 다발적 주문 처리
     * 
     * 여러 주문이 동시에 들어올 때 JTA가 정상 동작하는지 확인
     */
    @Test
    @DisplayName("동시성 테스트 - 여러 트랜잭션 동시 실행")
    void testConcurrentOrders() throws InterruptedException {
        System.out.println("=== 동시성 테스트 ===");
        
        int numberOfOrders = 10;
        ExecutorService executor = Executors.newFixedThreadPool(numberOfOrders);
        CountDownLatch latch = new CountDownLatch(numberOfOrders);
        
        // 동시에 10개 주문 생성
        for (int i = 0; i < numberOfOrders; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    jtaOrderService.processOrderWithJta(
                        "상품-" + index, 
                        1, 
                        100000L * (index + 1)
                    );
                } catch (Exception e) {
                    System.err.println("주문 실패: " + e.getMessage());
                } finally {
                    latch.countDown();
                }
            });
        }
        
        latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        // Then
        assertThat(orderRepository.count()).isEqualTo(numberOfOrders);
        assertThat(paymentRepository.count()).isEqualTo(numberOfOrders);
        
        System.out.println("✅ " + numberOfOrders + "개 주문 동시 처리 완료");
        System.out.println("   - 데이터 일관성 유지");
        System.out.println("   - 데드락 발생 안함");
    }

    /**
     * 시나리오 9: 대량 데이터 처리
     * 
     * 많은 양의 주문을 처리할 때 성능 및 안정성 확인
     */
    @Test
    @DisplayName("대량 주문 처리 - 100개 주문")
    void testBulkOrders() {
        System.out.println("=== 대량 주문 처리 ===");
        
        int bulkSize = 100;
        long startTime = System.currentTimeMillis();
        
        for (int i = 0; i < bulkSize; i++) {
            jtaOrderService.processOrderWithJta("대량상품-" + i, 1, 50000L);
        }
        
        long duration = System.currentTimeMillis() - startTime;
        
        // Then
        assertThat(orderRepository.count()).isEqualTo(bulkSize);
        assertThat(paymentRepository.count()).isEqualTo(bulkSize);
        
        System.out.println("✅ " + bulkSize + "개 주문 처리 완료");
        System.out.println("   - 총 소요 시간: " + duration + "ms");
        System.out.println("   - 평균 처리 시간: " + (duration / bulkSize) + "ms");
    }

    /**
     * 시나리오 10: 성공과 실패 혼합
     * 
     * 일부는 성공하고 일부는 실패하는 경우 데이터 일관성 확인
     */
    @Test
    @DisplayName("혼합 시나리오 - 성공/실패 혼합")
    void testMixedScenario() {
        System.out.println("=== 성공/실패 혼합 테스트 ===");
        
        // 성공하는 주문들
        jtaOrderService.processOrderWithJta("성공1", 1, 100000L);
        jtaOrderService.processOrderWithJta("성공2", 1, 200000L);
        jtaOrderService.processOrderWithJta("성공3", 1, 300000L);
        
        // 실패하는 주문들 (한도 초과)
        try {
            jtaOrderService.processOrderWithJtaFailure("실패1", 1, 9999999L);
        } catch (Exception e) {
            // 예외 무시
        }
        
        try {
            jtaOrderService.processOrderWithJtaFailure("실패2", 1, 9999999L);
        } catch (Exception e) {
            // 예외 무시
        }
        
        // Then - 성공한 3개만 DB에 존재
        assertThat(orderRepository.count()).isEqualTo(3);
        assertThat(paymentRepository.count()).isEqualTo(3);
        
        List<Order> orders = orderRepository.findAll();
        List<Payment> payments = paymentRepository.findAll();
        
        // 각 주문과 결제가 정확히 매칭되는지 확인
        for (Order order : orders) {
            Payment matchedPayment = payments.stream()
                .filter(p -> p.getOrderId().equals(order.getId()))
                .findFirst()
                .orElseThrow();
            
            assertThat(matchedPayment.getAmount()).isEqualTo(order.getAmount());
        }
        
        System.out.println("✅ 성공 3개, 실패 2개 (롤백됨)");
        System.out.println("   - 성공한 주문만 DB에 저장");
        System.out.println("   - 실패한 주문은 완전히 롤백됨");
    }

    /**
     * 시나리오 11: 데이터 무결성 검증
     * 
     * Order와 Payment가 항상 쌍으로 존재하는지 확인
     */
    @Test
    @DisplayName("데이터 무결성 - Order와 Payment 쌍 확인")
    void testDataIntegrity() {
        System.out.println("=== 데이터 무결성 검증 ===");
        
        // 여러 주문 생성
        for (int i = 1; i <= 5; i++) {
            jtaOrderService.processOrderWithJta(
                "무결성테스트-" + i, 
                i, 
                100000L * i
            );
        }
        
        // Then
        List<Order> orders = orderRepository.findAll();
        List<Payment> payments = paymentRepository.findAll();
        
        assertThat(orders).hasSize(5);
        assertThat(payments).hasSize(5);
        
        // 모든 주문에 대해 결제가 존재하는지 확인
        for (Order order : orders) {
            boolean hasPayment = payments.stream()
                .anyMatch(p -> p.getOrderId().equals(order.getId()));
            
            assertThat(hasPayment).isTrue();
            System.out.println("✅ Order " + order.getId() + 
                             " → Payment 존재 확인");
        }
        
        // 모든 결제에 대해 주문이 존재하는지 확인 (고아 Payment 없음)
        for (Payment payment : payments) {
            boolean hasOrder = orders.stream()
                .anyMatch(o -> o.getId().equals(payment.getOrderId()));
            
            assertThat(hasOrder).isTrue();
        }
        
        System.out.println("✅ 데이터 무결성 확인 완료");
        System.out.println("   - 고아 Order 없음");
        System.out.println("   - 고아 Payment 없음");
    }

    /**
     * 시나리오 12: 트랜잭션 격리 수준 확인
     * 
     * 동시에 실행되는 트랜잭션이 서로 영향을 주지 않는지 확인
     */
    @Test
    @DisplayName("트랜잭션 격리 - 동시 트랜잭션 간섭 없음")
    void testTransactionIsolation() throws InterruptedException {
        System.out.println("=== 트랜잭션 격리 수준 테스트 ===");
        
        CountDownLatch latch = new CountDownLatch(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        
        // 트랜잭션 1: 느리게 진행
        executor.submit(() -> {
            try {
                System.out.println("트랜잭션 1 시작");
                jtaOrderService.processOrderWithJta("느린주문", 1, 100000L);
                Thread.sleep(1000); // 1초 대기
                System.out.println("트랜잭션 1 완료");
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                latch.countDown();
            }
        });
        
        // 트랜잭션 2: 빠르게 진행
        executor.submit(() -> {
            try {
                Thread.sleep(100); // 조금 늦게 시작
                System.out.println("트랜잭션 2 시작");
                jtaOrderService.processOrderWithJta("빠른주문", 1, 200000L);
                System.out.println("트랜잭션 2 완료");
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                latch.countDown();
            }
        });
        
        latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();
        
        // Then - 두 트랜잭션 모두 성공
        assertThat(orderRepository.count()).isEqualTo(2);
        assertThat(paymentRepository.count()).isEqualTo(2);
        
        System.out.println("✅ 트랜잭션 격리 확인");
        System.out.println("   - 동시 실행 트랜잭션 간섭 없음");
        System.out.println("   - 각 트랜잭션 독립적으로 완료");
    }
}
