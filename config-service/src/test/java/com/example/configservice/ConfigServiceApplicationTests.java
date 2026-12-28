package com.example.configservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {"eureka.client.enabled=false",
        "spring.cloud.config.server.native.search-locations=file:../config-repo/"})
class ConfigServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}
