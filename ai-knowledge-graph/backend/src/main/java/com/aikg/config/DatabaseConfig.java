package com.aikg.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.neo4j.repository.config.EnableNeo4jRepositories;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.neo4j.core.transaction.Neo4jTransactionManager;
import org.springframework.data.neo4j.core.DatabaseSelectionProvider;
import org.springframework.orm.jpa.JpaTransactionManager;
import jakarta.persistence.EntityManagerFactory;
import org.neo4j.driver.Driver;
import org.springframework.context.annotation.Bean;
import org.neo4j.driver.Driver;
import org.springframework.context.annotation.Bean;

@Configuration
@EnableNeo4jRepositories(
    basePackages = "com.aikg.repository",
    excludeFilters = @Filter(
        type = FilterType.REGEX,
        pattern = "com\\.aikg\\.repository\\.jpa\\..*"
    ),
    transactionManagerRef = "neo4jTransactionManager"
)
@EnableJpaRepositories(
    basePackages = "com.aikg.repository.jpa",
    transactionManagerRef = "transactionManager"
)
public class DatabaseConfig {

    @Bean(name = "neo4jTransactionManager")
    public Neo4jTransactionManager neo4jTransactionManager(Driver driver, DatabaseSelectionProvider databaseNameProvider) {
        return new Neo4jTransactionManager(driver, databaseNameProvider);
    }

    @Bean(name = "transactionManager")
    public JpaTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
        return new JpaTransactionManager(entityManagerFactory);
    }
}
