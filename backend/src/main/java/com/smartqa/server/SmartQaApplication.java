package com.smartqa.server;

import com.smartqa.server.client.DeepSeekProperties;
import com.smartqa.server.config.SmartqaAttachmentProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({DeepSeekProperties.class, SmartqaAttachmentProperties.class})
public class SmartQaApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartQaApplication.class, args);
    }
}
