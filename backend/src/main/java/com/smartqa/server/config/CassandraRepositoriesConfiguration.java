package com.smartqa.server.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.cassandra.repository.config.EnableCassandraRepositories;

@Configuration
@ConditionalOnProperty(prefix = "smartqa", name = "message-storage", havingValue = "cassandra")
@EnableCassandraRepositories(basePackages = "com.smartqa.server.repository.cassandra")
public class CassandraRepositoriesConfiguration {
}
