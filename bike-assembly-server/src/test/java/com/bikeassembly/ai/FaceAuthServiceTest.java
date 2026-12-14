package com.bikeassembly.ai;

import com.bikeassembly.dto.*;
import com.bikeassembly.entity.*;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.*;
import com.bikeassembly.service.*;
import com.bikeassembly.service.impl.LoginFailService;
import com.bikeassembly.utils.RedisService;
import com.bikeassembly.vo.UserLoginVO;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class FaceAuthServiceTest {
    private final FaceEmbeddingClient client = mock(FaceEmbeddingClient.class);
    private final UserFaceTemplateMapper templates = mock(UserFaceTemplateMapper.class);
    private final SysUserMapper users = mock(SysUserMapper.class);
    private final SysUserService accounts = mock(SysUserService.class);
    private final LoginFailService failures = mock(LoginFailService.class);
    private final FaceVectorRepository vectors = mock(FaceVectorRepository.class);
    private final FaceTemplateStore store = mock(FaceTemplateStore.class);
    private final RedisService redis = mock(RedisService.class);
    private final FaceEventService events = mock(FaceEventService.class);
    private final FaceTemplateCrypto crypto = new FaceTemplateCrypto("0123456789abcdef0123456789abcdef");

    private FaceAuthService service(boolean calibrated) {
        return service(calibrated, false);
    }
    private FaceAuthService service(boolean calibrated, boolean demoMode) {
        when(client.health()).thenReturn(new FaceEmbeddingClient.FaceHealth(true, true, "ready"));
        when(vectors.isEnabled()).thenReturn(true);
        when(vectors.isReady()).thenReturn(true);
        when(redis.isAvailable()).thenReturn(true);
        return new FaceAuthService(client, templates, users, accounts, failures, vectors, store, crypto, redis, events, .42, .06, calibrated, demoMode);
    }
    private static double[] vector(int index) { double[] v = new double[128]; v[index] = 1; return v; }
    private static SysUser user(long id, String status) {
        SysUser u = new SysUser(); u.setUserId(id); u.setUsername("u" + id); u.setStatus(status); return u;
    }
    private static UserFaceTemplate template(long id, String version, String status, boolean revoked) {
        UserFaceTemplate t = new UserFaceTemplate(); t.setUserId(id); t.setTemplateVersion(version);
        t.setIndexStatus(status); t.setRevoked(revoked); return t;
    }
    private static FaceTemplateDTO upload(String... images) {
        FaceTemplateDTO d = new FaceTemplateDTO(); d.setConsent(true); d.setImages(List.of(images)); return d;
    }
    private FaceLoginDTO loginRequest() {
        FaceLoginDTO d = new FaceLoginDTO(); d.setChallengeId("fresh"); d.setFrames(List.of("a", "b", "c"));
        when(redis.get("face:capture:fresh", String.class)).thenReturn("1");
        when(redis.setIfAbsent(eq("face:capture:used:fresh"), eq("1"), any())).thenReturn(true);
        when(client.verifyFrames(any())).thenReturn(Collections.nCopies(3, new FaceEmbeddingClient.FaceResult(vector(0), true)));
        return d;
    }
    private void candidate(long id, String version, String status, boolean revoked) {
        when(users.selectById(id)).thenReturn(user(id, "0"));
        when(users.lockByUserId(id)).thenReturn(user(id, "0"));
        UserFaceTemplate row = template(id, version, status, revoked);
        when(templates.selectById(id)).thenReturn(row); when(templates.lockByUserId(id)).thenReturn(row);
    }
    @Test void readinessSeparatesEnrollmentFromLoginAndVectorOutage() {
        var s = service(false);
        assertTrue(s.readiness().isEnrollmentReady()); assertFalse(s.readiness().isReady());
        when(vectors.isReady()).thenReturn(false);
        assertTrue(s.readiness().isEnrollmentReady()); assertFalse(s.readiness().isVectorStoreReady());
        when(vectors.isEnabled()).thenReturn(false); assertFalse(s.readiness().isEnrollmentReady());
    }
    @Test void demoModeOpensLoginWithoutClaimingThresholdCalibration() {
        var s = service(false, true);
        assertTrue(s.readiness().isReady());
        assertFalse(s.readiness().isThresholdCalibrated());
        assertTrue(s.readiness().isDemoMode());
        assertEquals("DEMO_MODE_UNCALIBRATED", s.readiness().getCalibrationStatus());
        assertTrue(s.readiness().getReason().contains("演示模式"));
    }
    @Test void missingKeyPreventsEnrollment() {
        service(true);
        var s = new FaceAuthService(client, templates, users, accounts, failures, vectors, store,
                new FaceTemplateCrypto(""), redis, events, .42, .06, true, false);
        assertFalse(s.readiness().isEnrollmentReady());
        assertThrows(BaseException.class, () -> s.register(1L, upload("photo")));
        verifyNoInteractions(store);
    }
    @Test void staticPhotoEnrollsWithoutLivenessEvenWhenLoginUncalibratedAndPgDown() {
        var s = service(false); when(vectors.isReady()).thenReturn(false); when(users.selectById(1L)).thenReturn(user(1,"0"));
        when(client.extractTemplate("photo")).thenReturn(new FaceEmbeddingClient.FaceResult(vector(0), false));
        s.register(1L, upload("photo"), true);
        verify(client, never()).verifyFrames(any()); verify(store).save(eq(1L), argThat(v -> Arrays.equals(v, vector(0))), eq("ADMIN_UPLOAD"));
    }
    @Test void requiresConsentAndExclusiveInputs() {
        var s = service(true); FaceTemplateDTO dto = upload("photo"); dto.setConsent(false);
        assertThrows(BaseException.class, () -> s.register(1L, dto));
        when(users.selectById(1L)).thenReturn(user(1,"0")); dto.setConsent(true); dto.setFrames(List.of("a","b","c"));
        assertThrows(BaseException.class, () -> s.register(1L, dto)); verifyNoInteractions(store);
    }
    @Test void rejectsMixedPeopleBeforeSavingAndInvalidEmbeddings() {
        var s = service(true); when(users.selectById(1L)).thenReturn(user(1,"0"));
        when(client.extractTemplate("a")).thenReturn(new FaceEmbeddingClient.FaceResult(vector(0), false));
        when(client.extractTemplate("b")).thenReturn(new FaceEmbeddingClient.FaceResult(vector(1), false));
        assertThrows(BaseException.class, () -> s.register(1L, upload("a","b")));
        when(client.extractTemplate("a")).thenReturn(new FaceEmbeddingClient.FaceResult(new double[128], false));
        assertThrows(BaseException.class, () -> s.register(1L, upload("a"))); verifyNoInteractions(store);
    }
    @Test void cameraEnrollmentUsesThreeFrameLivenessAndStoresCameraSource() {
        var s = service(true); when(users.selectById(1L)).thenReturn(user(1,"0"));
        FaceTemplateDTO d = new FaceTemplateDTO(); d.setConsent(true); d.setFrames(List.of("a","b","c"));
        when(client.verifyFrames(d.getFrames())).thenReturn(Collections.nCopies(3, new FaceEmbeddingClient.FaceResult(vector(0), true)));
        s.register(1L,d); verify(store).save(eq(1L), argThat(v -> Arrays.equals(v, vector(0))), eq("SELF_CAMERA"));
        verify(client,never()).extractTemplate(any());
    }
    @Test void staleRevokedPendingAndFailedVectorsNeverLogin() {
        for (String state : List.of("PENDING", "ERROR", "REVOKED", "STALE", "REVOKED_READY")) {
            var s = service(true); FaceLoginDTO d = loginRequest();
            candidate(1, state.equals("STALE") ? "new" : "old", state.equals("STALE") || state.equals("REVOKED_READY") ? "READY" : state, state.startsWith("REVOKED"));
            when(vectors.search(any(), isNull())).thenReturn(List.of(new FaceVectorRepository.Candidate(1L,"old",.95)));
            assertThrows(BaseException.class, () -> s.login(d,"admin"), state);
        }
        verifyNoInteractions(accounts);
    }
    @Test void disabledAccountsAreRemovedBeforeAmbiguityAndSharedAuthIsUsed() {
        var s = service(true); var d = loginRequest(); candidate(1,"v1","READY",false); candidate(2,"v2","READY",false);
        when(users.selectById(2L)).thenReturn(user(2,"1"));
        when(vectors.search(any(),isNull())).thenReturn(List.of(new FaceVectorRepository.Candidate(2L,"v2",.99),new FaceVectorRepository.Candidate(1L,"v1",.98)));
        UserLoginVO session = UserLoginVO.builder().id(1L).build(); when(accounts.faceLogin(1L,"app")).thenReturn(session);
        assertSame(session,s.login(d,"app")); verify(redis).delete("face:capture:fresh");
        verify(events).success(1L,1L,"LOGIN","v1");
    }
    @Test void finalLockRejectsConcurrentUpdateOrRevocation() {
        var s = service(true); var d = loginRequest(); candidate(1,"old","READY",false);
        when(vectors.search(any(),isNull())).thenReturn(List.of(new FaceVectorRepository.Candidate(1L,"old",.99)));
        when(templates.lockByUserId(1L)).thenReturn(template(1,"new","PENDING",false));
        assertThrows(BaseException.class, () -> s.login(d,"admin")); verifyNoInteractions(accounts);
    }
    @Test void accountFaceMismatchCountsFailureAndLockedUserCannotLogin() {
        var s = service(true); var d = loginRequest(); d.setUsername("u1"); candidate(1,"v1","READY",false);
        when(users.findByUsername("u1")).thenReturn(user(1,"0"));
        when(vectors.search(any(),eq(1L))).thenReturn(List.of(new FaceVectorRepository.Candidate(1L,"v1",.1)));
        assertThrows(BaseException.class, () -> s.login(d,"app")); verify(failures).incrementFailCount("u1");
        verify(events).loginFailure("u1");
        when(failures.isLocked("u1")).thenReturn(true);
        assertThrows(BaseException.class, () -> s.login(d,"app")); verifyNoInteractions(accounts);
    }
    @Test void ambiguityRequiresAccountFaceAndFramesMustBeSamePerson() {
        var s = service(true); var d = loginRequest(); candidate(1,"v1","READY",false); candidate(2,"v2","READY",false);
        when(vectors.search(any(),isNull())).thenReturn(List.of(new FaceVectorRepository.Candidate(1L,"v1",.9),new FaceVectorRepository.Candidate(2L,"v2",.89)));
        assertThrows(BaseException.class, () -> s.login(d,"app"));
        when(client.verifyFrames(any())).thenReturn(List.of(new FaceEmbeddingClient.FaceResult(vector(0),true),new FaceEmbeddingClient.FaceResult(vector(1),true),new FaceEmbeddingClient.FaceResult(vector(0),true)));
        assertThrows(BaseException.class, () -> s.login(d,"app")); verifyNoInteractions(accounts);
    }
    @Test void expiredAndReusedChallengeStopsBeforeModelWork() {
        var s = service(true); var d = loginRequest(); when(redis.get("face:capture:fresh",String.class)).thenReturn(null);
        assertThrows(BaseException.class, () -> s.login(d,"app"));
        when(redis.get("face:capture:fresh",String.class)).thenReturn("1");
        when(redis.setIfAbsent(eq("face:capture:used:fresh"),eq("1"),any())).thenReturn(false);
        assertThrows(BaseException.class, () -> s.login(d,"app")); verify(client,never()).verifyFrames(any());
    }
    @Test void cryptoIsRandomizedRoundTripsAndRejectsTampering() {
        byte[] first = crypto.encrypt(vector(0)), second = crypto.encrypt(vector(0));
        assertFalse(Arrays.equals(first,second)); assertArrayEquals(vector(0),crypto.decrypt(first));
        first[first.length-1] ^= 1; assertThrows(BaseException.class, () -> crypto.decrypt(first));
    }
}
