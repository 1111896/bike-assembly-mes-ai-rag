package com.bikeassembly.ai;

import com.bikeassembly.AbstractMySqlContainerIntegrationTest;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.service.FaceEventService;
import com.bikeassembly.service.FaceTemplateStore;
import com.bikeassembly.service.RefreshTokenService;
import com.bikeassembly.utils.JwtUtil;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real HTTP authorization + isolated MySQL/Redis, with synthetic features only. */
@SpringBootTest(properties = {"ai.face.encryption-key=test-face-key-at-least-32-characters", "ai.face.vector-enabled=false"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FacePrivacyIntegrationTest extends AbstractMySqlContainerIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtUtil jwt;
    @Autowired FaceTemplateStore store;
    @Autowired FaceEventService events;
    @Autowired RefreshTokenService sessions;
    @Autowired PlatformTransactionManager manager;
    String a, b, admin;

    @BeforeAll static void migrations() throws Exception {
        executeSql("sql/patch_face_auth_v2.sql");
        executeSql("sql/patch_face_privacy_events.sql");
        executeSql("sql/patch_face_privacy_events.sql");
    }
    @BeforeEach void users() {
        jdbc.update("DELETE FROM user_face_event");
        jdbc.update("DELETE FROM face_vector_sync_task");
        jdbc.update("DELETE FROM user_face_template");
        jdbc.update("INSERT INTO sys_role(role_id, role_name, role_key, status) VALUES (9871,'隐私测试普通用户','face_privacy_test','0') ON DUPLICATE KEY UPDATE status='0'");
        jdbc.update("INSERT INTO sys_user(user_id,username,password,role_id,status,must_change_password) VALUES (9871,'face_privacy_a','unused',9871,'0',0),(9872,'face_privacy_b','unused',9871,'0',0) ON DUPLICATE KEY UPDATE status='0', must_change_password=0");
        a = jwt.createAdminAccessToken(9871L,"face_privacy_a");
        b = jwt.createAdminAccessToken(9872L,"face_privacy_b");
        Long adminId = jdbc.queryForObject("SELECT u.user_id FROM sys_user u JOIN sys_role r ON u.role_id=r.role_id WHERE r.role_key='admin' LIMIT 1",Long.class);
        admin = jwt.createAdminAccessToken(adminId,"admin");
    }
    @AfterEach void clearContext() { BaseContext.removeAll(); }

    @Test void publicReadinessContainsNoInfrastructureDiagnostics() throws Exception {
        mvc.perform(get("/admin/user/face-readiness"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.ready").isBoolean())
                .andExpect(jsonPath("$.data.demoMode").isBoolean())
                .andExpect(jsonPath("$.data.encryptionKeyConfigured").doesNotExist())
                .andExpect(jsonPath("$.data.effectiveThreshold").doesNotExist())
                .andExpect(jsonPath("$.data.weightsLoaded").doesNotExist());
        mvc.perform(get("/admin/user/face-readiness/detail")).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/user/face-readiness/detail").header("token",a)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/user/face-readiness/detail").header("token",admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.encryptionKeyConfigured").isBoolean());
        mvc.perform(get("/app/user/face-readiness")).andExpect(status().isOk()).andExpect(jsonPath("$.data").isBoolean());
    }

    @Test void personalEventsIgnoreUserIdInputAndAdminRoutesEnforcePermission() throws Exception {
        double[] v = new double[128]; v[0] = 1;
        BaseContext.setCurrentId(9871L); store.save(9871L,v,"SELF_CAMERA"); BaseContext.removeAll();
        mvc.perform(get("/admin/user/face-events").param("userId","9871").header("token",b))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get("/admin/user/face-events").header("token",a))
                .andExpect(jsonPath("$.data.length()").value(1)).andExpect(jsonPath("$.data[0].operator").value("本人"))
                .andExpect(jsonPath("$.data[0].templateVersion").doesNotExist())
                .andExpect(jsonPath("$.data[0].embedding").doesNotExist());
        mvc.perform(get("/admin/user/9871/face-events").header("token",b)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/user/9871/face-template/detail").header("token",b)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/user/9871/face-events").header("token",admin)).andExpect(jsonPath("$.data.length()").value(1));
        mvc.perform(get("/app/user/face-events").header("token",jwt.createAppAccessToken(9872L,"face_privacy_b")))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test void adminRevocationRecordsTargetActorAndCleanupState() throws Exception {
        double[] v = new double[128]; v[0] = 1;
        store.save(9871L,v,"SELF_UPLOAD");
        mvc.perform(delete("/admin/user/9871/face-template").header("token",admin)).andExpect(jsonPath("$.code").value(1));
        mvc.perform(get("/admin/user/face-template/detail").header("token",a))
                .andExpect(jsonPath("$.data.registered").value(false)).andExpect(jsonPath("$.data.usable").value(false))
                .andExpect(jsonPath("$.data.cleanupStatus").value("PENDING"));
        mvc.perform(get("/admin/user/face-events").header("token",a))
                .andExpect(jsonPath("$.data[0].action").value("REVOKE")).andExpect(jsonPath("$.data[0].operator").value("管理员"));
        assertEquals(0, jdbc.queryForObject("SELECT OCTET_LENGTH(embedding_ciphertext) FROM user_face_template WHERE user_id=9871",Integer.class));
    }

    @Test void failureAuditSurvivesRollbackAndHistoryIsBounded() {
        assertThrows(IllegalStateException.class, () -> new TransactionTemplate(manager).execute(status -> {
            events.failure(9871L,9871L,"ENROLL"); throw new IllegalStateException("rollback");
        }));
        assertEquals("FAILURE",events.recent(9871L).get(0).getResult());
        for (int i=0;i<25;i++) events.success(9871L,9871L,"LOGIN","synthetic-version");
        assertEquals(20,events.recent(9871L).size());
        assertTrue(events.recent(9872L).isEmpty());
    }

    @Test void logoutHeaderRevokesRefreshCredentialAndPreventsRotation() throws Exception {
        String rt = jwt.createAdminRefreshToken(9871L,"face_privacy_a");
        sessions.saveRefreshToken(9871L,"admin",jwt.getTokenJti(rt),rt,jwt.getAdminRefreshTtl(),null,null);
        mvc.perform(post("/admin/user/logout").header("X-Refresh-Token",rt)).andExpect(jsonPath("$.code").value(1));
        assertEquals(1,jdbc.queryForObject("SELECT revoked FROM user_refresh_token WHERE token_jti=?",Integer.class,jwt.getTokenJti(rt)));
        mvc.perform(post("/admin/user/refresh-token").header("token",rt)).andExpect(jsonPath("$.code").value(0));
    }
}
