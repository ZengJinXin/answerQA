package com.smartqa.server.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@Profile("!test")
@EnableJpaRepositories(basePackages = "com.smartqa.server.repository.mysql")
public class MysqlJpaRepositoriesConfig {}
