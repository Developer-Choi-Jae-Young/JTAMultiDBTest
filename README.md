# JTA Multi-Database Transaction Example

## 📋 프로젝트 개요

이 프로젝트는 **JTA(Java Transaction API)**를 사용하여 멀티 데이터베이스 환경에서 분산 트랜잭션을 처리하는 방법을 학습하기 위한 예제입니다.

### 🎯 핵심 목적
- JTA의 2-Phase Commit(2PC) 메커니즘 이해
- Atomikos를 사용한 분산 트랜잭션 관리 학습
- 멀티 데이터베이스 환경에서 ACID 속성 보장
- 실무에서의 JTA 적용 방법 이해

### 📁 프로젝트 구조
```
JTAMultiDBTest/
├── src/
│   ├── main/
│   │   ├── java/org/example/websocket/jtamultidbtest/
│   │   │   ├── config/
│   │   │   │   ├── JtaConfig.java              # JTA 및 XA 데이터소스 설정
│   │   │   │   ├── OrderJpaConfig.java         # Order DB JPA 설정
│   │   │   │   └── PaymentJpaConfig.java       # Payment DB JPA 설정
│   │   │   ├── order/
│   │   │   │   ├── entity/
│   │   │   │   │   ├── Order.java              # 주문 엔티티
│   │   │   │   │   └── OrderStatus.java        # 주문 상태 Enum
│   │   │   │   └── repository/
│   │   │   │       └── OrderRepository.java    # 주문 저장소
│   │   │   ├── payment/
│   │   │   │   ├── entity/
│   │   │   │   │   ├── Payment.java            # 결제 엔티티
│   │   │   │   │   └── PaymentStatus.java      # 결제 상태 Enum
│   │   │   │   └── repository/
│   │   │   │       └── PaymentRepository.java  # 결제 저장소
│   │   │   ├── service/
│   │   │   │   └── JtaOrderService.java        # JTA 주문 서비스
│   │   │   └── JtaMultiDbTestApplication.java  # 메인 애플리케이션
│   │   └── resources/
│   │       └── application.properties           # 설정 파일 (선택)
│   └── test/
│       └── java/org/example/websocket/jtamultidbtest/
│           └── JtaMultiDbTestApplicationTests.java  # 통합 테스트 (12개 시나리오)
├── build.gradle                                  # Gradle 빌드 설정
└── README.md                                     # 프로젝트 문서
```

---

## 🏗️ 아키텍처

### 전체 시스템 구조

```
┌─────────────────────────────────────────────────────────┐
│              Application Layer                          │
│                                                         │
│              ┌──────────────────┐                       │
│              │ JtaOrderService  │                       │
│              │  @Transactional  │                       │
│              └────────┬─────────┘                       │
│                       │                                 │
└───────────────────────┼─────────────────────────────────┘
                        │
                        ▼
┌─────────────────────────────────────────────────────────┐
│          JTA Transaction Manager (Atomikos)             │
│                                                         │
│  ┌────────────────────────────────────────────────┐     │
│  │       2-Phase Commit Coordinator               │     │
│  │                                                │     │
│  │  Phase 1: Prepare (모든 DB에 준비 요청)         │     │
│  │  Phase 2: Commit/Rollback (일괄 처리)           │     │
│  └────────────────────────────────────────────────┘     │
└─────────────────────────────────────────────────────────┘
            │                          │
     ┌──────┴────────┐          ┌──────┴────────┐
     ▼               ▼          ▼               ▼
┌──────────┐   ┌──────────┐   XA Protocol   
│ Order DB │   │Payment DB│   (2-Phase Commit)
│  (H2-1)  │   │  (H2-2)  │
└──────────┘   └──────────┘
```

### 2-Phase Commit 상세 동작

```
┌─────────────────────────────────────────────────────────┐
│ Phase 1: Prepare (준비 단계)                             │
├─────────────────────────────────────────────────────────┤
│                                                         │
│  Transaction Manager (Atomikos)                         │
│           │                                             │
│           ├──────────────┬───────────────┐              │
│           │              │               │              │
│           ▼              ▼               ▼              │
│       Order DB      Payment DB      ... DB              │
│           │              │               │              │
│      "준비됐나?"     "준비됐나?"     "준비됐나?"          │
│           │              │               │              │
│           ▼              ▼               ▼              │
│         Yes ✓          Yes ✓          Yes ✓            │
│                                                         │
└─────────────────────────────────────────────────────────┘

만약 하나라도 No라면? → 전체 Rollback!

┌─────────────────────────────────────────────────────────┐
│ Phase 2: Commit (커밋 단계)                              │
├─────────────────────────────────────────────────────────┤
│                                                         │
│  Transaction Manager (Atomikos)                         │
│           │                                             │
│           ├──────────────┬───────────────┐              │
│           │              │               │              │
│           ▼              ▼               ▼              │
│       Order DB      Payment DB      ... DB              │
│           │              │               │              │
│       "커밋!"         "커밋!"         "커밋!"            │
│           │              │               │              │
│           ▼              ▼               ▼              │
│       COMMIT ✓       COMMIT ✓       COMMIT ✓           │
│                                                         │
│  → 모든 DB에 동시에 커밋 완료!                            │
└─────────────────────────────────────────────────────────┘
```

---

## 📚 JTA (Java Transaction API) 핵심 개념

### 1. JTA란?

**정의**: 여러 리소스(데이터베이스, 메시지 큐 등)에 걸친 **분산 트랜잭션**을 관리하기 위한 Java 표준 API입니다.

**핵심 목적**: 
- 여러 데이터베이스를 하나의 트랜잭션으로 묶어 **원자성(Atomicity)** 보장
- 모두 성공하거나, 모두 실패하도록 보장

### 2. 2-Phase Commit (2PC)

JTA의 핵심 메커니즘으로, 분산 트랜잭션을 두 단계로 나누어 처리합니다.

#### Phase 1: Prepare (준비)
```
Transaction Manager → 각 DB에게: "커밋 가능한가?"
각 DB → Transaction Manager: "Yes" or "No"
```

- 모든 DB가 "Yes"를 응답해야 다음 단계 진행
- 하나라도 "No"면 즉시 Rollback

#### Phase 2: Commit (커밋)
```
Transaction Manager → 각 DB에게: "커밋해라!"
각 DB → 실제 커밋 수행
```

- 모든 DB가 동시에 커밋됨
- 중간에 실패하면 자동 롤백

### 3. 핵심 컴포넌트

#### Transaction Manager (Atomikos)
- 분산 트랜잭션의 중앙 관리자
- 2PC 프로토콜 조정
- XA 프로토콜을 통해 각 DB와 통신

#### XA Resource
- XA 프로토콜을 지원하는 데이터베이스
- 2PC에 참여할 수 있는 리소스
- 대부분의 상용 DB가 지원 (MySQL, PostgreSQL, Oracle 등)

#### Global Transaction (글로벌 트랜잭션)
- 여러 로컬 트랜잭션을 하나로 묶은 트랜잭션
- XID(Transaction ID)로 식별
- 하나의 단위로 커밋 또는 롤백

### 4. ACID 속성 보장

JTA는 분산 환경에서도 ACID를 보장합니다:

- **Atomicity (원자성)**: 모두 성공 or 모두 실패
- **Consistency (일관성)**: 트랜잭션 전후 데이터 일관성 유지
- **Isolation (격리성)**: 동시 실행 트랜잭션 간 간섭 없음
- **Durability (지속성)**: 커밋 후 영구 저장

---

## 🛠️ 기술 스택

```yaml
Language: Java 17
Framework: Spring Boot 4.0.2
Database: H2 (인메모리 DB, 2개)
  - orderdb (Order 데이터 - 주문 정보)
  - paymentdb (Payment 데이터 - 결제 정보)
ORM: JPA (Hibernate)
JTA Implementation: Atomikos 6.0.0 (transactions-spring-boot3-starter)
Transaction: Spring JTA Transaction
Build Tool: Gradle
Testing: JUnit 5, AssertJ
Additional: Lombok (어노테이션 기반 코드 생성)
```

### 핵심 의존성

```gradle
dependencies {
    // Spring Boot 스타터
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    implementation 'org.springframework.boot:spring-boot-starter-web'

    // JTA (Atomikos) - 분산 트랜잭션 관리
    implementation 'com.atomikos:transactions-spring-boot3-starter:6.0.0'
    
    // H2 데이터베이스
    implementation 'com.h2database:h2'
    runtimeOnly 'com.h2database:h2'

    // Lombok - 보일러플레이트 코드 제거
    compileOnly 'org.projectlombok:lombok'
    annotationProcessor 'org.projectlombok:lombok'
    
    // 테스트
    testImplementation 'org.springframework.boot:spring-boot-starter-test'
}
```

---

## 🚀 실행 방법

### 1. 프로젝트 클론 및 빌드

```bash
# Gradle 빌드
./gradlew clean build

# 테스트 포함 빌드
./gradlew build
```

### 2. 애플리케이션 실행

```bash
# Gradle로 실행
./gradlew bootRun

# 또는 IDE에서 JtaMultiDbTestApplication 실행
```

### 3. 테스트 실행

```bash
# 전체 테스트 실행
./gradlew test

# 통합 테스트 실행 (12개 시나리오 모두 포함)
./gradlew test --tests JtaMultiDbTestApplicationTests

# 특정 테스트만 실행
./gradlew test --tests JtaMultiDbTestApplicationTests.testJtaSuccess
./gradlew test --tests JtaMultiDbTestApplicationTests.testConcurrentOrders
```

**테스트 구성**:
- `JtaMultiDbTestApplicationTests`: 모든 JTA 테스트를 포함한 통합 테스트 클래스
  - 시나리오 1~7: JTA 기본 동작 테스트 (성공, 실패, 보상 불필요, 2PC, 타임아웃, ACID, 글로벌 트랜잭션)
  - 시나리오 8~12: JTA 통합 테스트 (동시성, 대량 처리, 혼합 시나리오, 데이터 무결성, 트랜잭션 격리)

---

## 🧪 테스트 시나리오 상세 설명

### JtaMultiDbTestApplicationTests (통합 테스트 - 12개 시나리오)

이 테스트 클래스는 JTA의 모든 주요 기능을 검증하는 통합 테스트입니다.
기존의 `JtaOrderServiceTest`와 `JtaSagaIntegrationTest`를 하나로 통합하여 관리합니다.

---

### 📌 기본 동작 테스트 (시나리오 1~7)

#### ✅ 시나리오 1: 2PC 정상 동작
```java
@Test
@DisplayName("JTA 성공 - 2PC로 모든 DB에 커밋")
void testJtaSuccess()
```

**목적**: 2-Phase Commit이 정상적으로 동작하는지 확인

**테스트 흐름**:
```
1. @Transactional 메서드 시작
2. Order 저장 (아직 커밋 안됨, Prepare 상태)
3. Payment 저장 (아직 커밋 안됨, Prepare 상태)
4. 메서드 정상 종료
5. Atomikos 2PC 시작:
   - Phase 1: Order DB "준비됐나?" → Yes
   - Phase 1: Payment DB "준비됐나?" → Yes
   - Phase 2: 모든 DB에 Commit 명령
6. Order DB와 Payment DB 동시 커밋
```

**검증 포인트**:
- ✅ Order DB에 데이터 저장 확인
- ✅ Payment DB에 데이터 저장 확인
- ✅ OrderId와 PaymentId 매칭 확인
- ✅ 글로벌 트랜잭션으로 묶였음을 확인

**실행 로그 예시**:
```
=== JTA 트랜잭션 시작 ===
주문 생성 완료: ID=1
결제 처리 완료: OrderID=1, Amount=500000
주문 확정 완료: ID=1
=== JTA 트랜잭션 커밋 대기 중 ===
[Atomikos] Starting 2PC for XID=...
[Atomikos] Phase 1 - Preparing resources
[Atomikos] Phase 2 - Committing all resources
✅ JTA 2-Phase Commit 성공
```

---

#### ✅ 시나리오 2: 자동 롤백
```java
@Test
@DisplayName("JTA 실패 - 예외 발생 시 전체 자동 롤백")
void testJtaRollback()
```

**목적**: 예외 발생 시 전체 자동 롤백 확인

**테스트 흐름**:
```
1. @Transactional 메서드 시작
2. Order 저장 (Prepare 상태)
3. Payment 저장 (Prepare 상태)
4. 금액 검증 실패 → RuntimeException 발생!
5. Atomikos가 예외 감지
6. Phase 1도 진행하지 않고 즉시 Rollback
7. Order DB Rollback
8. Payment DB Rollback
```

**검증 포인트**:
- ✅ Order DB에 데이터 없음
- ✅ Payment DB에 데이터 없음
- ✅ 보상 트랜잭션 작성 불필요
- ✅ 자동으로 데이터 일관성 유지

**실행 로그 예시**:
```
=== JTA 트랜잭션 시작 (실패 시나리오) ===
주문 생성 완료: ID=1
결제 데이터 저장 완료
결제 금액이 너무 큽니다: 5000000
[Atomikos] Exception detected, rolling back
[Atomikos] Rolling back Order DB
[Atomikos] Rolling back Payment DB
✅ JTA 자동 롤백 성공
```

**JTA의 핵심 장점**:
```java
// 보상 트랜잭션 불필요!
@Transactional
public void processOrder() {
    orderRepository.save(order);
    paymentRepository.save(payment);
    // 예외 발생 시 Atomikos가 알아서 롤백
    // cancelOrder(), cancelPayment() 같은 메서드 불필요!
}
```

---

#### ✅ 시나리오 3: 보상 트랜잭션 불필요
```java
@Test
@DisplayName("JTA 장점 - 보상 트랜잭션 불필요")
void testJtaNoCompensation()
```

**목적**: JTA의 핵심 장점인 자동 롤백 확인

**비교**:
```
일반 멀티 DB (보상 트랜잭션 필요):
1. createOrder() → Order DB 커밋
2. processPayment() → Payment DB 커밋
3. 실패 발생!
4. cancelPayment() 직접 호출 필요 ← 수동 보상
5. cancelOrder() 직접 호출 필요 ← 수동 보상

JTA (자동 롤백):
1. createOrder() → 아직 커밋 안됨
2. processPayment() → 아직 커밋 안됨
3. 실패 발생!
4. Atomikos가 자동 롤백 ← 보상 불필요!
```

**검증 포인트**:
- ✅ 개발자가 보상 로직 작성 안해도 됨
- ✅ 데이터 일관성 자동 보장
- ✅ 코드 복잡도 감소

---

#### ✅ 시나리오 4: 2PC 원자성 보장
```java
@Test
@DisplayName("JTA 2PC - 원자성 보장")
void testJtaTwoPhaseCommit()
```

**목적**: 여러 DB에 대한 트랜잭션이 원자적으로 처리되는지 확인

**테스트 흐름**:
```
3개의 주문을 연속으로 처리
각 주문마다:
  - Order DB에 저장
  - Payment DB에 저장
  - 2PC로 동시 커밋
```

**검증 포인트**:
- ✅ 모든 주문이 정상 처리됨
- ✅ Order와 Payment가 항상 쌍으로 존재
- ✅ 고아 레코드 없음

**원자성 보장**:
```
Order 1 → Payment 1 ✓ (쌍)
Order 2 → Payment 2 ✓ (쌍)
Order 3 → Payment 3 ✓ (쌍)

절대 발생하지 않는 경우:
Order 1 존재, Payment 1 없음 ✗
Order 2 없음, Payment 2 존재 ✗
```

---

#### ✅ 시나리오 5: 타임아웃 처리
```java
@Test
@DisplayName("JTA 타임아웃 - 자동 롤백")
void testJtaTimeout()
```

**목적**: JTA 트랜잭션 타임아웃 설정이 동작하는지 확인

**설정**:
```java
@Transactional(timeout = 2) // 2초 타임아웃
public Long processOrderWithTimeout(...) {
    // ... 작업 수행
    Thread.sleep(3000); // 3초 대기 (타임아웃 초과!)
    // ...
}
```

**테스트 흐름**:
```
1. 트랜잭션 시작 (타임아웃 2초)
2. Order 저장
3. 3초 대기 → 타임아웃!
4. TransactionTimedOutException 발생
5. Atomikos가 자동 롤백
```

**검증 포인트**:
- ✅ 타임아웃 초과 시 예외 발생
- ✅ 자동 롤백으로 데이터 없음
- ✅ 리소스 정리됨

---

#### ✅ 시나리오 6: ACID 속성 검증
```java
@Test
@DisplayName("JTA 데이터 일관성 - ACID 보장")
void testJtaDataConsistency()
```

**목적**: ACID 속성이 보장되는지 확인

**테스트 흐름**:
```
1. 성공하는 주문 2개 처리
2. 실패하는 주문 1개 처리 (롤백)
3. ACID 검증
```

**ACID 검증**:
```
✅ Atomicity (원자성):
   - 성공한 주문: Order + Payment 모두 존재
   - 실패한 주문: Order + Payment 모두 없음
   
✅ Consistency (일관성):
   - 모든 Order에 대응하는 Payment 존재
   - 고아 레코드 없음
   
✅ Isolation (격리성):
   - 동시 실행 트랜잭션 간 간섭 없음
   
✅ Durability (지속성):
   - 커밋 후 영구 저장
   - 애플리케이션 재시작해도 데이터 유지
```

---

#### ✅ 시나리오 7: 글로벌 트랜잭션 ID 확인
```java
@Test
@DisplayName("JTA 글로벌 트랜잭션 - 하나의 트랜잭션으로 묶임")
void testJtaGlobalTransaction()
```

**목적**: 하나의 글로벌 트랜잭션으로 묶였는지 확인

**확인 방법**:
- Atomikos 로그에서 XID 확인
- Order DB와 Payment DB가 같은 XID 사용

**로그 예시**:
```
[Atomikos] Creating new transaction: XID=130942ABC...
[Atomikos] Enlisting resource: OrderDataSource
[Atomikos] Enlisting resource: PaymentDataSource
[Atomikos] Starting 2PC for XID=130942ABC...
[Atomikos] All resources committed for XID=130942ABC...
```

**검증 포인트**:
- ✅ 하나의 XID로 모든 DB 관리
- ✅ 글로벌 트랜잭션으로 묶임
- ✅ 2PC 프로토콜 동작 확인

---

### 📌 통합 및 성능 테스트 (시나리오 8~12)

#### ✅ 시나리오 8: 동시 다발적 주문 처리
```java
@Test
@DisplayName("동시성 테스트 - 여러 트랜잭션 동시 실행")
void testConcurrentOrders()
```

**목적**: 여러 주문이 동시에 들어올 때 JTA가 정상 동작하는지 확인

**테스트 흐름**:
```
10개의 스레드가 동시에 주문 생성
→ Atomikos가 각 트랜잭션을 독립적으로 관리
→ 데드락 발생 없이 모두 완료
```

**검증 포인트**:
- ✅ 10개 주문 모두 성공
- ✅ 데이터 일관성 유지
- ✅ 데드락 발생 안함

---

#### ✅ 시나리오 9: 대량 데이터 처리
```java
@Test
@DisplayName("대량 주문 처리 - 100개 주문")
void testBulkOrders()
```

**목적**: 많은 양의 주문을 처리할 때 성능 및 안정성 확인

**성능 측정**:
```
100개 주문 처리
- 총 소요 시간: 측정
- 평균 처리 시간: 계산
```

**검증 포인트**:
- ✅ 100개 주문 모두 성공
- ✅ 메모리 누수 없음
- ✅ 안정적인 처리

---

#### ✅ 시나리오 10: 성공과 실패 혼합
```java
@Test
@DisplayName("혼합 시나리오 - 성공/실패 혼합")
void testMixedScenario()
```

**목적**: 일부는 성공하고 일부는 실패하는 경우 데이터 일관성 확인

**테스트 흐름**:
```
3개 성공 주문 + 2개 실패 주문
→ 성공한 3개만 DB에 저장
→ 실패한 2개는 롤백되어 데이터 없음
```

**검증 포인트**:
- ✅ 성공한 주문만 DB에 존재
- ✅ 실패한 주문은 완전히 롤백
- ✅ 각 주문과 결제가 정확히 매칭

---

#### ✅ 시나리오 11: 데이터 무결성 검증
```java
@Test
@DisplayName("데이터 무결성 - Order와 Payment 쌍 확인")
void testDataIntegrity()
```

**목적**: Order와 Payment가 항상 쌍으로 존재하는지 확인

**검증 포인트**:
- ✅ 모든 Order에 대해 Payment 존재
- ✅ 모든 Payment에 대해 Order 존재
- ✅ 고아 레코드 없음

---

#### ✅ 시나리오 12: 트랜잭션 격리 수준 확인
```java
@Test
@DisplayName("트랜잭션 격리 - 동시 트랜잭션 간섭 없음")
void testTransactionIsolation()
```

**목적**: 동시에 실행되는 트랜잭션이 서로 영향을 주지 않는지 확인

**테스트 흐름**:
```
트랜잭션 1: 느리게 진행 (1초 대기)
트랜잭션 2: 빠르게 진행

→ 두 트랜잭션 모두 독립적으로 완료
```

**검증 포인트**:
- ✅ 동시 실행 트랜잭션 간섭 없음
- ✅ 각 트랜잭션 독립적으로 완료
- ✅ 격리 수준 유지

---

## 🔍 주요 코드 설명

### 1. JtaConfig.java - JTA 및 XA 데이터소스 설정

```java
@Configuration
public class JtaConfig {
    
    // Order DB용 XA 데이터소스
    @Primary
    @Bean(name = "orderDataSource")
    public DataSource orderDataSource() {
        AtomikosDataSourceBean ds = new AtomikosDataSourceBean();
        ds.setUniqueResourceName("orderDB");  // XA Resource 이름
        ds.setXaDataSourceClassName("org.h2.jdbcx.JdbcDataSource");
        
        Properties props = new Properties();
        props.put("user", "sa");
        props.put("password", "");
        props.put("url", "jdbc:h2:mem:orderdb;DB_CLOSE_DELAY=-1");
        ds.setXaProperties(props);
        ds.setPoolSize(5);
        
        return ds;
    }

    // Payment DB용 XA 데이터소스
    @Bean(name = "paymentDataSource")
    public DataSource paymentDataSource() {
        AtomikosDataSourceBean ds = new AtomikosDataSourceBean();
        ds.setUniqueResourceName("paymentDB");  // XA Resource 이름
        ds.setXaDataSourceClassName("org.h2.jdbcx.JdbcDataSource");
        
        Properties props = new Properties();
        props.put("user", "sa");
        props.put("password", "");
        props.put("url", "jdbc:h2:mem:paymentdb;DB_CLOSE_DELAY=-1");
        ds.setXaProperties(props);
        ds.setPoolSize(5);
        
        return ds;
    }

    // Atomikos 트랜잭션 매니저
    @Bean(initMethod = "init", destroyMethod = "close")
    public TransactionManager atomikosTransactionManager() throws Exception {
        UserTransactionManager utm = new UserTransactionManager();
        utm.setForceShutdown(false);
        return utm;
    }

    // Atomikos UserTransaction
    @Bean
    public UserTransaction atomikosUserTransaction() throws Exception {
        UserTransactionImp uti = new UserTransactionImp();
        uti.setTransactionTimeout(300);  // 기본 타임아웃 300초
        return uti;
    }

    // Spring JTA 트랜잭션 매니저 (Atomikos와 통합)
    @Primary
    @Bean(name = "transactionManager")
    public JtaTransactionManager transactionManager() throws Exception {
        return new JtaTransactionManager(
            atomikosUserTransaction(), 
            atomikosTransactionManager()
        );
    }
}
```

**핵심 포인트**:
- `AtomikosDataSourceBean`: XA 프로토콜을 지원하는 DataSource Wrapper
- `uniqueResourceName`: 각 DataSource를 고유하게 식별 (2PC에서 사용)
- `UserTransactionManager`: 여러 XA Resource를 관리하는 Atomikos TM
- `JtaTransactionManager`: Spring의 @Transactional과 Atomikos를 연결

---

### 2. OrderJpaConfig.java - Order DB JPA 설정

```java
@Configuration
@EnableJpaRepositories(
    basePackages = "org.example.websocket.jtamultidbtest.order.repository",
    entityManagerFactoryRef = "orderEntityManagerFactory",
    transactionManagerRef = "transactionManager"
)
public class OrderJpaConfig {
    
    @Primary
    @Bean(name = "orderEntityManagerFactory")
    public LocalContainerEntityManagerFactoryBean orderEntityManagerFactory(
            @Qualifier("orderDataSource") DataSource orderDataSource,
            EntityManagerFactoryBuilder builder) {
        
        Map<String, Object> properties = new HashMap<>();
        properties.put("hibernate.hbm2ddl.auto", "create-drop");
        properties.put("hibernate.dialect", "org.hibernate.dialect.H2Dialect");
        properties.put("hibernate.show_sql", true);
        properties.put("hibernate.format_sql", true);
        // JTA 트랜잭션 사용 설정
        properties.put("hibernate.transaction.jta.platform", 
                      AtomikosJtaPlatform.class.getName());
        properties.put("jakarta.persistence.transactionType", "JTA");
        
        return builder
                .dataSource(orderDataSource)
                .packages("org.example.websocket.jtamultidbtest.order.entity")
                .persistenceUnit("orderPU")
                .properties(properties)
                .jta(true)  // JTA 사용 명시
                .build();
    }
}
```

**핵심 포인트**:
- `@EnableJpaRepositories`: Order 도메인의 Repository 스캔
- `transactionManagerRef`: JTA 트랜잭션 매니저 참조
- `hibernate.transaction.jta.platform`: Hibernate가 Atomikos를 사용하도록 설정
- `jta(true)`: JTA 모드로 EntityManager 생성

---

### 3. JtaOrderService.java - 비즈니스 로직

```java
@Service
@RequiredArgsConstructor
@Slf4j
public class JtaOrderService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;

    @Transactional  // JTA 글로벌 트랜잭션 시작
    public Long processOrderWithJta(String productName, Integer quantity, Long amount) {
        log.info("=== JTA 트랜잭션 시작 ===");
        
        // Step 1: Order DB에 저장 (아직 커밋 안됨)
        Order order = new Order(productName, quantity, amount);
        Order savedOrder = orderRepository.save(order);
        log.info("주문 생성 완료: ID={}", savedOrder.getId());
        
        // Step 2: Payment DB에 저장 (아직 커밋 안됨)
        Payment payment = new Payment(savedOrder.getId(), amount);
        payment.approve();
        paymentRepository.save(payment);
        log.info("결제 처리 완료: OrderID={}, Amount={}", savedOrder.getId(), amount);

        // Step 3: 주문 확정
        savedOrder.confirm();
        orderRepository.save(savedOrder);
        log.info("주문 확정 완료: ID={}", savedOrder.getId());

        log.info("=== JTA 트랜잭션 커밋 대기 중 ===");
        
        return savedOrder.getId();
        // 메서드 종료 시:
        // 1. Atomikos가 2PC Phase 1 실행 (Prepare)
        // 2. 모든 DB가 OK 응답
        // 3. Atomikos가 2PC Phase 2 실행 (Commit)
        // 4. Order DB와 Payment DB 동시 커밋
    }

    @Transactional
    public Long processOrderWithJtaFailure(String productName, Integer quantity, Long amount) {
        log.info("=== JTA 트랜잭션 시작 (실패 시나리오) ===");
        
        Order order = new Order(productName, quantity, amount);
        Order savedOrder = orderRepository.save(order);
        
        Payment payment = new Payment(savedOrder.getId(), amount);
        paymentRepository.save(payment);
        
        // 의도적인 예외 발생
        if (amount > 1000000L) {
            log.error("결제 금액이 너무 큽니다: {}", amount);
            throw new RuntimeException("결제 한도 초과: " + amount);
        }
        
        payment.approve();
        savedOrder.confirm();
        
        return savedOrder.getId();
        // 예외 발생 시:
        // 1. Atomikos가 예외 감지
        // 2. 2PC 중단
        // 3. Order DB와 Payment DB 모두 자동 롤백
        // 4. 보상 트랜잭션 불필요!
    }

    @Transactional(timeout = 2)  // 2초 타임아웃
    public Long processOrderWithTimeout(String productName, Integer quantity, Long amount) 
            throws InterruptedException {
        Order order = new Order(productName, quantity, amount);
        orderRepository.save(order);
        
        Thread.sleep(3000);  // 3초 대기 (타임아웃!)
        
        Payment payment = new Payment(order.getId(), amount);
        paymentRepository.save(payment);
        
        return order.getId();
        // 타임아웃 발생 시 자동 롤백
    }
}
```

**핵심 포인트**:
1. `@Transactional`: Spring이 JtaTransactionManager를 사용하여 글로벌 트랜잭션 시작
2. 여러 DB 작업이 하나의 트랜잭션으로 묶임
3. 예외 발생 시 자동 롤백 (보상 로직 불필요)
4. 메서드 종료 시 Atomikos가 2PC 실행

---

### 4. 엔티티 구조

#### Order.java (주문 엔티티)
```java
@Entity
@Table(name = "orders")
@Getter
@NoArgsConstructor
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String productName;
    private Integer quantity;
    private Long amount;
    
    @Enumerated(EnumType.STRING)
    private OrderStatus status = OrderStatus.PENDING;
    
    public Order(String productName, Integer quantity, Long amount) {
        this.productName = productName;
        this.quantity = quantity;
        this.amount = amount;
        this.status = OrderStatus.PENDING;
    }
    
    public void confirm() {
        this.status = OrderStatus.CONFIRMED;
    }
}
```

#### Payment.java (결제 엔티티)
```java
@Entity
@Table(name = "payments")
@Getter
@NoArgsConstructor
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private Long orderId;  // Order와의 연관 (외래키 X, 느슨한 결합)
    private Long amount;
    
    @Enumerated(EnumType.STRING)
    private PaymentStatus status = PaymentStatus.PENDING;
    
    public Payment(Long orderId, Long amount) {
        this.orderId = orderId;
        this.amount = amount;
        this.status = PaymentStatus.PENDING;
    }
    
    public void approve() {
        this.status = PaymentStatus.APPROVED;
    }
}
```

**핵심 포인트**:
- 서로 다른 DB에 있으므로 JPA `@ManyToOne`, `@OneToMany` 관계 설정 불가
- `orderId`로 논리적 연관만 유지
- 데이터 무결성은 JTA가 보장

---

## 💡 실무 적용 가이드

### 언제 JTA를 사용해야 할까?

**✅ JTA 사용 권장**

1. **금융 거래 시스템**
```java
@Transactional
public void transferMoney(Account from, Account to, BigDecimal amount) {
    accountRepository.deduct(from, amount);     // Account DB
    accountRepository.credit(to, amount);       // Account DB
    transactionLogRepository.save(log);         // Log DB
    // 하나라도 실패하면 전체 롤백 (정확한 금액 필수)
}
```

2. **재고 관리 시스템**
```java
@Transactional
public void processOrder(Order order) {
    orderRepository.save(order);                // Order DB
    inventoryRepository.decrease(productId);    // Inventory DB
    warehouseRepository.update(location);       // Warehouse DB
    // 재고 정확성이 중요하므로 JTA 필수
}
```

3. **예약 시스템**
```java
@Transactional
public void bookFlight(Booking booking) {
    bookingRepository.save(booking);            // Booking DB
    seatRepository.reserve(seatNo);             // Seat DB
    paymentRepository.charge(payment);          // Payment DB
    // 좌석 중복 예약 방지 필수
}
```

**❌ JTA 사용 지양**

1. **성능이 중요한 경우**
   - 2PC 오버헤드로 인한 성능 저하
   - 대량 트래픽 처리 시 병목 가능

2. **마이크로서비스 아키텍처**
   - 서비스 간 독립성 필요
   - 느슨한 결합 선호
   - 이벤트 기반 아키텍처로 대체

3. **단일 데이터베이스**
   - 굳이 JTA 불필요
   - 일반 Spring Transaction으로 충분

---

## 📊 JTA 장단점 정리

### 장점

| 장점 | 설명 | 예시 |
|------|------|------|
| **강한 일관성** | ACID 속성 보장 | 금융 거래: 정확한 잔액 필수 |
| **자동 롤백** | 보상 트랜잭션 불필요 | 개발 편의성 증가 |
| **표준화** | Java EE 표준 | Atomikos, Narayana 등 선택 가능 |
| **신뢰성** | 검증된 기술 | 오랜 기간 사용된 안정적 솔루션 |

### 단점

| 단점 | 설명 | 해결 방법 |
|------|------|----------|
| **성능 오버헤드** | 2PC로 인한 지연 | 캐싱, 비동기 처리 활용 |
| **확장성 제한** | 수평 확장 어려움 | 샤딩, 읽기 전용 복제본 활용 |
| **복잡한 설정** | Transaction Manager 설정 | Spring Boot Auto Configuration |
| **단일 장애점** | TM 장애 시 전체 영향 | TM 이중화, 모니터링 강화 |
---

## 📚 참고 자료

### 공식 문서
- [Atomikos Documentation](https://www.atomikos.com/Documentation/WebHome)
- [Spring JTA Documentation](https://docs.spring.io/spring-boot/docs/current/reference/html/data.html#data.jta)
- [Java Transaction API Specification](https://jcp.org/en/jsr/detail?id=907)

### 기술 블로그
- [기술 블로그1](https://until.blog/@sinnake/spring-boot%EC%97%90-jta-%EC%82%AC%EC%9A%A9%ED%95%98%EA%B8%B0-1)
- [기술 블로그2](https://thornapp.tistory.com/12)
- [기술 블로그3](https://jinsb1995.tistory.com/8)

### 2-Phase Commit 이론
- [Two-Phase Commit Protocol (Wikipedia)](https://en.wikipedia.org/wiki/Two-phase_commit_protocol)

---
## ✨ 핵심 요약

```
┌─────────────────────────────────────────────────────────────┐
│              JTA를 왜 사용하는가?                            │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│  문제: 여러 DB를 사용하는데 데이터 일관성을 어떻게 보장?        │
│       예) Order DB에는 저장됐는데 Payment DB는 실패?          │
│                                                             │
│  해결: JTA (2-Phase Commit)                                 │
│       ✅ 모두 성공 or 모두 실패 (원자성)                     │
│       ✅ 자동 롤백 (보상 트랜잭션 불필요)                     │
│       ✅ ACID 속성 보장                                     │
│                                                             │
│  구현:                                                      │
│       1. Atomikos로 XA DataSource 설정                      │
│       2. @Transactional로 글로벌 트랜잭션 시작                │
│       3. 여러 DB 작업을 하나의 메서드에서 실행                 │
│       4. 메서드 종료 시 Atomikos가 2PC 자동 실행              │
│                                                             │
│  적용 사례: 금융, 재고, 예약, 주문 시스템                      │
│                                                             │
└─────────────────────────────────────────────────────────────┘

프로젝트 핵심 파일:
├── JtaConfig.java              # Atomikos 및 XA DataSource 설정
├── OrderJpaConfig.java         # Order DB JPA 설정 (JTA 모드)
├── PaymentJpaConfig.java       # Payment DB JPA 설정 (JTA 모드)
├── JtaOrderService.java        # @Transactional 비즈니스 로직
└── JtaMultiDbTestApplicationTests.java  # 12개 시나리오 통합 테스트

학습 흐름:
1. README 정독 → 2PC 이론 이해
2. 코드 분석 → XA DataSource, JTA 설정 이해
3. 테스트 실행 → 로그에서 2PC 확인
4. 직접 구현 → 새로운 도메인 추가
```

### 🎯 빠른 시작 가이드

```bash
# 1. 프로젝트 빌드
./gradlew clean build

# 2. 테스트 실행 (전체)
./gradlew test

# 3. 특정 시나리오 테스트
./gradlew test --tests JtaMultiDbTestApplicationTests.testJtaSuccess
./gradlew test --tests JtaMultiDbTestApplicationTests.testJtaRollback

# 4. 애플리케이션 실행
./gradlew bootRun
```

### 🔑 핵심 개념 3줄 요약

1. **2-Phase Commit**: Prepare(준비) → 모두 OK? → Commit(커밋)
2. **Atomikos**: 여러 DB를 하나의 트랜잭션으로 묶어주는 JTA 구현체
3. **자동 롤백**: 예외 발생 시 모든 DB 자동 롤백 (보상 로직 불필요)
