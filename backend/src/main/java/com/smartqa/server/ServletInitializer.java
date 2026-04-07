package com.smartqa.server;

import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;

/**
 * 外置 Tomcat 部署 WAR 时的入口（{@code java -jar} 仍由 {@link SmartQaApplication} 负责）。
 */
public class ServletInitializer extends SpringBootServletInitializer {

    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder application) {
        return application.sources(SmartQaApplication.class);
    }
}
