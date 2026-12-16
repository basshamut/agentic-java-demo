package com.demo.agentic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.demo.agentic.service.governance.GuardrailService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "agentic.llm.provider=mock")
class ScalarOpenApiTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void rootRedirectsToScalarAndOpenApiSpecIsExposed() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/scalar"));

        mockMvc.perform(get("/scalar"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("@scalar/api-reference")))
                .andExpect(content().string(containsString("/v3/api-docs")));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Agentic Java Demo API")))
                .andExpect(content().string(containsString("/api/agents/run")))
                .andExpect(content().string(containsString("/api/multiagent/swarm")));

        mockMvc.perform(get("/bootcamp"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/bootcamp/index.html"));

        mockMvc.perform(get("/bootcamp/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("AI Agents Bootcamp")));
    }

    @Test
    void emptyPromptReturnsClean400AndStringAmountParsesSafely() throws Exception {
        mockMvc.perform(post("/api/agents/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"CUST-01\",\"userRole\":\"SUPPORT_AGENT\",\"prompt\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("prompt")));

        assertThat(GuardrailService.parseAmount(objectMapper.readTree("\"420\"")))
                .isEqualByComparingTo(new BigDecimal("420"));
        assertThat(GuardrailService.parseAmount(objectMapper.readTree("420.50")))
                .isEqualByComparingTo(new BigDecimal("420.50"));
    }
}
