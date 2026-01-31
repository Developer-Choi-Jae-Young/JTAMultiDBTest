package org.example.websocket.jtamultidbtest.config;

import com.atomikos.icatch.jta.UserTransactionImp;
import com.atomikos.icatch.jta.UserTransactionManager;
import com.atomikos.jdbc.AtomikosDataSourceBean;
import jakarta.servlet.Servlet;
import jakarta.transaction.TransactionManager;
import jakarta.transaction.UserTransaction;
import org.h2.server.web.JakartaWebServlet;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.jpa.EntityManagerFactoryBuilder;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.orm.jpa.JpaVendorAdapter;
import org.springframework.orm.jpa.persistenceunit.PersistenceUnitManager;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.jta.JtaTransactionManager;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Properties;

/**
 * JTA 설정 클래스
 *
 * Atomikos를 사용하여 멀티 데이터베이스에 대한 글로벌 트랜잭션을 관리합니다.
 * 2-Phase Commit (2PC) 프로토콜을 통해 분산 트랜잭션의 원자성을 보장합니다.
 *
 * 핵심 구조:
 * - AtomikosDataSourceBean: XA 트랜잭션을 지원하는 DataSource
 * - UserTransactionManager: 여러 XA Resource를 관리하는 트랜잭션 매니저
 * - JtaTransactionManager: Spring의 @Transactional과 연동
 */
@Configuration
public class JtaConfig {
    // 1. Order 데이터소스 (XA)
    @Primary
    @Bean(name = "orderDataSource")
    public DataSource orderDataSource() {
        AtomikosDataSourceBean ds = new AtomikosDataSourceBean();
        ds.setUniqueResourceName("orderDB");
        ds.setXaDataSourceClassName("org.h2.jdbcx.JdbcDataSource");
        Properties props = new Properties();
        props.put("user", "sa");
        props.put("password", "");
        props.put("url", "jdbc:h2:mem:orderdb;DB_CLOSE_DELAY=-1");
        ds.setXaProperties(props);
        ds.setPoolSize(5);
        return ds;
    }

    // 2. Payment 데이터소스 (XA)
    @Bean(name = "paymentDataSource")
    public DataSource paymentDataSource() {
        AtomikosDataSourceBean ds = new AtomikosDataSourceBean();
        ds.setUniqueResourceName("paymentDB");
        ds.setXaDataSourceClassName("org.h2.jdbcx.JdbcDataSource");
        Properties props = new Properties();
        props.put("user", "sa");
        props.put("password", "");
        props.put("url", "jdbc:h2:mem:paymentdb;DB_CLOSE_DELAY=-1");
        ds.setXaProperties(props);
        ds.setPoolSize(5);
        return ds;
    }

    // 3. JTA 트랜잭션 매니저 설정
    @Bean(initMethod = "init", destroyMethod = "close")
    public TransactionManager atomikosTransactionManager() throws Exception {
        UserTransactionManager utm = new UserTransactionManager();
        utm.setForceShutdown(false);
        return utm;
    }

    @Bean
    public UserTransaction atomikosUserTransaction() throws Exception {
        UserTransactionImp uti = new UserTransactionImp();
        uti.setTransactionTimeout(300);
        return uti;
    }

    @Primary
    @Bean(name = "transactionManager")
    public JtaTransactionManager transactionManager() throws Exception {
        return new JtaTransactionManager(atomikosUserTransaction(), atomikosTransactionManager());
    }

    @Bean
    public ServletRegistrationBean<Servlet> h2Console() {

        ServletRegistrationBean<Servlet> registrationBean =
                new ServletRegistrationBean<>(new JakartaWebServlet(), "/h2-console/*");
        return registrationBean;
    }
}
