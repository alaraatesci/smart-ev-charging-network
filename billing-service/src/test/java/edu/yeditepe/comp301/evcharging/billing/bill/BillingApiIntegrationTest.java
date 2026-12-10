package edu.yeditepe.comp301.evcharging.billing.bill;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import edu.yeditepe.comp301.evcharging.billing.support.TestJwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BillingApiIntegrationTest {

    private static final Instant COMPLETED_AT = Instant.parse("2026-12-05T12:31:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BillRepository billRepository;

    private Bill ownBill;
    private Bill otherUsersBill;

    @BeforeEach
    void setUp() {
        billRepository.deleteAll();
        billRepository.save(bill(14L, "demo-user-1", "5.500", COMPLETED_AT.minusSeconds(3600)));
        ownBill = billRepository.save(bill(15L, "demo-user-1", "12.000", COMPLETED_AT));
        otherUsersBill = billRepository.save(bill(16L, "demo-user-2", "3.000", COMPLETED_AT));
    }

    private static Bill bill(long sessionId, String userId, String energy, Instant createdAt) {
        return Bill.create(sessionId, UUID.randomUUID(), userId, new BigDecimal(energy), new BigDecimal("8.0000"),
                "TRY", createdAt, createdAt.plusSeconds(2));
    }

    @Test
    void listsOnlyTheCallersBillsNewestFirst() throws Exception {
        mockMvc.perform(get("/api/billing/bills").header(HttpHeaders.AUTHORIZATION, TestJwts.bearer("demo-user-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].sessionId").value(15))
                .andExpect(jsonPath("$[0].amount").value(96.0))
                .andExpect(jsonPath("$[0].currency").value("TRY"))
                .andExpect(jsonPath("$[0].paymentStatus").value("SIMULATED_PAID"))
                .andExpect(jsonPath("$[1].sessionId").value(14))
                .andExpect(jsonPath("$[1].amount").value(44.0));
    }

    @Test
    void filtersBySession() throws Exception {
        mockMvc.perform(get("/api/billing/bills").param("sessionId", "15")
                        .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer("demo-user-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(ownBill.getId()))
                .andExpect(jsonPath("$[0].energyKwh").value(12.0))
                .andExpect(jsonPath("$[0].pricePerKwh").value(8.0));
    }

    @Test
    void pendingInvoiceIsAnEmptyList() throws Exception {
        mockMvc.perform(get("/api/billing/bills").param("sessionId", "999")
                        .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer("demo-user-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void anotherUsersSessionBillIsNotListed() throws Exception {
        mockMvc.perform(get("/api/billing/bills").param("sessionId", "16")
                        .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer("demo-user-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void ownerCanReadBill() throws Exception {
        mockMvc.perform(get("/api/billing/bills/{id}", ownBill.getId())
                        .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer("demo-user-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").value(15))
                .andExpect(jsonPath("$.amount").value(96.0))
                .andExpect(jsonPath("$.sessionCompletedAt").value("2026-12-05T12:31:00Z"));
    }

    @Test
    void anotherUserCannotReadBill() throws Exception {
        mockMvc.perform(get("/api/billing/bills/{id}", otherUsersBill.getId())
                        .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer("demo-user-1")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("BILL_OWNED_BY_ANOTHER_USER"));
    }

    @Test
    void unknownBillIsNotFound() throws Exception {
        mockMvc.perform(get("/api/billing/bills/{id}", 999_999)
                        .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer("demo-user-1")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("BILL_NOT_FOUND"));
    }

    @Test
    void invalidSessionIdParameterIsBadRequest() throws Exception {
        mockMvc.perform(get("/api/billing/bills").param("sessionId", "abc")
                        .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer("demo-user-1")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void missingTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/billing/bills"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void expiredOrForgedTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/billing/bills")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwts.expiredForUser("demo-user-1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_TOKEN"));
        mockMvc.perform(get("/api/billing/bills")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwts.signedWithWrongSecret("demo-user-1")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthAndOpenApiArePublic() throws Exception {
        mockMvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Billing Service API"))
                .andExpect(jsonPath("$.paths['/api/billing/bills/{billId}']").exists());
    }
}
