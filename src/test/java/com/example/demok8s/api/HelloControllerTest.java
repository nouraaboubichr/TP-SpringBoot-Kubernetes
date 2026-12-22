package com.example.demok8s.api;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class HelloControllerTest {

    @Test
    void returnsDefaultMessageAndStatus() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new HelloController("Hello from Spring Boot on Kubernetes")).build();
        mvc.perform(get("/api/hello"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("Hello from Spring Boot on Kubernetes"))
            .andExpect(jsonPath("$.status").value("OK"));
    }

    @Test
    void returnsConfiguredMessage() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new HelloController("Hello from ConfigMap in Kubernetes")).build();
        mvc.perform(get("/api/hello"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("Hello from ConfigMap in Kubernetes"))
            .andExpect(jsonPath("$.status").value("OK"));
    }
}
