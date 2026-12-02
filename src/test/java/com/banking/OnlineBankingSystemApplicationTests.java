package com.banking;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.banking.entity.Role;
import com.banking.entity.User;
import com.banking.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@Transactional
class OnlineBankingSystemApplicationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void contextLoads() {
    }

    @Test
    void validationRejectsInvalidRegistrationAndLogin() throws Exception {
        String invalidRegister = objectMapper.writeValueAsString(Map.of(
                "fullName", "A",
                "email", "not-an-email",
                "mobileNumber", "123",
                "password", "short"
        ));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRegister))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.fullName").exists())
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.mobileNumber").exists())
                .andExpect(jsonPath("$.validationErrors.password").exists());

        String invalidLogin = objectMapper.writeValueAsString(Map.of(
                "email", "bad-email",
                "password", ""
        ));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidLogin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.password").exists());
    }

    @Test
    void fullBankingCustomerAndAdminFlowWorksEndToEnd() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        String email1 = "user1_" + suffix + "@example.com";
        String mobile1 = "91" + suffix.substring(Math.max(0, suffix.length() - 8));
        String email2 = "user2_" + suffix + "@example.com";
        String mobile2 = "92" + suffix.substring(Math.max(0, suffix.length() - 8));

        // 1. Register two customers
        registerAndLogin(email1, mobile1, "User One");
        String token1 = loginAndGetToken(email1);

        registerAndLogin(email2, mobile2, "User Two");
        String token2 = loginAndGetToken(email2);

        // 2. Create SAVINGS & CURRENT accounts for User 1, SAVINGS for User 2
        JsonNode acc1 = createAccount(token1, "SAVINGS");
        JsonNode acc2 = createAccount(token1, "CURRENT");
        JsonNode user2Acc = createAccount(token2, "SAVINGS");

        long acc1Id = acc1.get("id").asLong();
        String acc1Num = acc1.get("accountNumber").asText();
        String acc2Num = acc2.get("accountNumber").asText();
        String user2AccNum = user2Acc.get("accountNumber").asText();

        // 3. View my-accounts, account details, and cross-user authorization check
        mockMvc.perform(get("/api/accounts/my-accounts")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/accounts/" + acc1Id)
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value(acc1Num));

        mockMvc.perform(get("/api/accounts/" + acc1Id)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isForbidden());

        // 4. Deposit, withdraw, insufficient balance, and transfer
        MvcResult depositRes = mockMvc.perform(post("/api/transactions/deposit")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "accountNumber", acc1Num,
                                "amount", new BigDecimal("1000.00")
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionType").value("DEPOSIT"))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andReturn();

        JsonNode depositJson = objectMapper.readTree(depositRes.getResponse().getContentAsString());
        long depositTxnId = depositJson.get("id").asLong();
        String depositRef = depositJson.get("referenceNumber").asText();

        mockMvc.perform(post("/api/transactions/withdraw")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "accountNumber", acc1Num,
                                "amount", new BigDecimal("250.00")
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionType").value("WITHDRAWAL"));

        mockMvc.perform(post("/api/transactions/withdraw")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "accountNumber", acc1Num,
                                "amount", new BigDecimal("9999.00")
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Insufficient money"));

        // Self-transfer between acc1 and acc2 (also tests history deduplication)
        mockMvc.perform(post("/api/transactions/transfer")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fromAccountNumber", acc1Num,
                                "toAccountNumber", acc2Num,
                                "amount", new BigDecimal("150.00"),
                                "description", "Own transfer"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionType").value("TRANSFER"));

        // Transfer to User 2
        mockMvc.perform(post("/api/transactions/transfer")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fromAccountNumber", acc1Num,
                                "toAccountNumber", user2AccNum,
                                "amount", new BigDecimal("100.00"),
                                "description", "Payment to User 2"
                        ))))
                .andExpect(status().isOk());

        // Verify balance: 1000 - 250 - 150 - 100 = 500.00
        mockMvc.perform(get("/api/accounts/" + acc1Id + "/balance")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(500.0));

        // Verify history deduplication (4 unique transactions, not 5) and lookup by id & reference
        mockMvc.perform(get("/api/transactions/history")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));

        mockMvc.perform(get("/api/transactions/" + depositTxnId)
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.referenceNumber").value(depositRef));

        mockMvc.perform(get("/api/transactions/reference/" + depositRef)
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(depositTxnId));

        // 5. Beneficiaries: add, list, duplicate check, cross-user delete check, delete
        MvcResult benRes = mockMvc.perform(post("/api/beneficiaries/add")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "beneficiaryName", "User Two",
                                "accountNumber", user2AccNum,
                                "ifscCode", "OBMS0000001",
                                "bankName", "Online Bank"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.beneficiaryName").value("User Two"))
                .andReturn();

        long benId = objectMapper.readTree(benRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/beneficiaries/all")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(delete("/api/beneficiaries/" + benId)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/beneficiaries/" + benId)
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk());

        // 6. Admin endpoints: forbidden for CUSTOMER, allowed for ADMIN
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isForbidden());

        User adminUser = userRepository.findByEmail(email2).orElseThrow();
        adminUser.setRole(Role.ADMIN);
        userRepository.save(adminUser);

        mockMvc.perform(get("/api/admin/dashboard")
                        .with(user(email2).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAccounts").value(greaterThanOrEqualTo(3)));

        mockMvc.perform(get("/api/admin/customers")
                        .with(user(email2).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].password").doesNotExist());

        mockMvc.perform(get("/api/admin/accounts")
                        .with(user(email2).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(3))));

        mockMvc.perform(get("/api/admin/transactions")
                        .with(user(email2).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(4))));
    }

    private void registerAndLogin(String email, String mobile, String fullName) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", fullName,
                                "email", email,
                                "mobileNumber", mobile,
                                "password", "Password@123"
                        ))))
                .andExpect(status().isOk());
    }

    private String loginAndGetToken(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "Password@123"
                        ))))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private JsonNode createAccount(String token, String accountType) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/accounts/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "accountType", accountType
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
