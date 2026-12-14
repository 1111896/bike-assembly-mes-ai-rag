package com.bikeassembly.service;

import com.bikeassembly.dto.FaceLoginDTO;
import com.bikeassembly.context.BaseContext;
import com.bikeassembly.vo.FaceEnrollmentReadinessVO;
import com.bikeassembly.dto.FaceTemplateDTO;
import com.bikeassembly.entity.SysUser;
import com.bikeassembly.entity.UserFaceTemplate;
import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.SysUserMapper;
import com.bikeassembly.mapper.UserFaceTemplateMapper;
import com.bikeassembly.service.impl.LoginFailService;
import com.bikeassembly.utils.RedisService;
import com.bikeassembly.vo.UserLoginVO;
import com.bikeassembly.vo.FaceReadinessVO;
import com.bikeassembly.vo.FaceTemplateDetailVO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.time.Duration;

@Service
public class FaceAuthService {
    private final FaceEmbeddingClient embeddingClient;
    private final UserFaceTemplateMapper templateMapper;
    private final SysUserMapper userMapper;
    private final SysUserService userService;
    private final LoginFailService loginFailService;
    private final FaceVectorRepository vectors;
    private final FaceTemplateStore store;
    private final FaceTemplateCrypto crypto;
    private final RedisService redis;
    private final FaceEventService events;
    private final double matchThreshold;
    private final double ambiguityMargin;
    private final boolean thresholdCalibrated;
    private final boolean demoMode;

    public FaceAuthService(FaceEmbeddingClient embeddingClient, UserFaceTemplateMapper templateMapper,
                           SysUserMapper userMapper, SysUserService userService, LoginFailService loginFailService,
                           FaceVectorRepository vectors, FaceTemplateStore store, FaceTemplateCrypto crypto,
                           RedisService redis, FaceEventService events,
                           @Value("${ai.face.match-threshold:0.42}") double matchThreshold,
                           @Value("${ai.face.ambiguity-margin:0.06}") double ambiguityMargin,
                           @Value("${ai.face.threshold-calibrated:false}") boolean thresholdCalibrated,
                           @Value("${ai.face.demo-mode:false}") boolean demoMode) {
        this.embeddingClient = embeddingClient; this.templateMapper = templateMapper;
        this.userMapper = userMapper; this.userService = userService; this.loginFailService = loginFailService;
        this.vectors = vectors; this.store = store; this.crypto = crypto; this.redis = redis;
        this.events = events;
        if (!Double.isFinite(matchThreshold) || matchThreshold < 0 || matchThreshold > 1
                || !Double.isFinite(ambiguityMargin) || ambiguityMargin < 0 || ambiguityMargin > 2) {
            throw new IllegalArgumentException("人脸匹配阈值配置无效");
        }
        this.matchThreshold = matchThreshold; this.ambiguityMargin = ambiguityMargin;
        this.thresholdCalibrated = thresholdCalibrated;
        this.demoMode = demoMode;
    }

    public void register(Long userId, FaceTemplateDTO dto) { register(userId, dto, false); }

    public void register(Long userId, FaceTemplateDTO dto, boolean administrator) {
        try {
            registerValidated(userId, dto, administrator);
        } catch (RuntimeException error) {
            events.failure(userId, BaseContext.getCurrentId(), "ENROLL");
            throw error;
        }
    }

    private void registerValidated(Long userId, FaceTemplateDTO dto, boolean administrator) {
        if (dto == null || !Boolean.TRUE.equals(dto.getConsent())) throw new BaseException("录入前请确认本人授权");
        requireModelsReady();
        if (!vectors.isEnabled()) throw new BaseException("录入暂不可用，请稍后重试或联系管理员");
        ensureUser(userId);
        boolean camera = dto.getFrames() != null;
        List<double[]> embeddings;
        if (camera) {
            if (dto.getImages() != null || dto.getImageBase64() != null || dto.getFrames().size() != 3) {
                throw new BaseException("摄像头录入需要三帧画面，请勿混用照片上传");
            }
            validateImages(dto.getFrames(), 3);
            embeddings = embeddingClient.verifyFrames(dto.getFrames()).stream().map(FaceEmbeddingClient.FaceResult::embedding).toList();
        } else {
            if (dto.getImages() != null && dto.getImageBase64() != null) throw new BaseException("请只选择一种照片上传方式");
            List<String> images = dto.getImages() != null ? dto.getImages()
                    : dto.getImageBase64() == null ? List.of() : List.of(dto.getImageBase64());
            validateImages(images, 3);
            embeddings = images.stream().map(image -> embeddingClient.extractTemplate(image).embedding()).toList();
        }
        store.save(userId, consistentAverage(embeddings), administrator ? "ADMIN_UPLOAD" : camera ? "SELF_CAMERA" : "SELF_UPLOAD");
    }

    public void revoke(Long userId) {
        if (userId == null) throw new BaseException("未获取当前用户");
        try { store.revoke(userId); }
        catch (RuntimeException error) {
            events.failure(userId, BaseContext.getCurrentId(), "REVOKE");
            throw error;
        }
    }

    public boolean isRegistered(Long userId) { return userId != null && store.detail(userId).isRegistered(); }
    public FaceTemplateDetailVO detail(Long userId) { return store.detail(userId); }
    public boolean isConfigured() { return readiness().isReady(); }

    public FaceEnrollmentReadinessVO publicReadiness() {
        FaceReadinessVO status = readiness();
        boolean uncalibratedDemo = status.isDemoMode() && !status.isThresholdCalibrated();
        String reason = status.isReady()
                ? uncalibratedDemo ? "演示模式：阈值未标定，仅用于课程演示" : "人脸登录已就绪，请正视镜头"
                : status.isEnrollmentReady() ? "可录入人脸，刷脸登录暂未开放，请使用密码登录"
                : "人脸服务暂不可用，请使用密码登录或联系管理员";
        return FaceEnrollmentReadinessVO.builder().ready(status.isReady()).enrollmentReady(status.isEnrollmentReady())
                .demoMode(uncalibratedDemo).reason(reason).build();
    }

    public Map<String, String> issueChallenge() {
        requireConfigured();
        if (!redis.isAvailable()) throw new BaseException("人脸识别暂不可用，请使用密码登录");
        String id = UUID.randomUUID().toString();
        if (!redis.setIfAbsent("face:capture:" + id, "1", Duration.ofSeconds(15))) throw new BaseException("人脸识别暂不可用");
        return Map.of("challengeId", id, "expiresIn", "15");
    }

    public FaceReadinessVO readiness() {
        FaceEmbeddingClient.FaceHealth service = embeddingClient.health();
        boolean key = crypto.isConfigured();
        boolean enrollment = key && service.reachable() && service.ready() && vectors.isEnabled();
        boolean vectorReady = vectors.isReady();
        boolean loginPolicyReady = thresholdCalibrated || demoMode;
        boolean ready = enrollment && vectorReady && loginPolicyReady && redis.isAvailable();
        String reason;
        if (!key) reason = "尚未配置人脸特征加密密钥";
        else if (!service.reachable() || !service.ready()) reason = service.message();
        else if (!vectors.isEnabled()) reason = "尚未启用人脸向量存储";
        else if (!vectorReady) reason = "模板可录入，向量存储暂未就绪，正在等待同步";
        else if (!thresholdCalibrated && !demoMode) reason = "模板可录入，登录需先完成自愿样本阈值标定";
        else if (!redis.isAvailable()) reason = "识别会话服务暂不可用，请使用密码登录";
        else if (demoMode && !thresholdCalibrated) reason = "演示模式已开放刷脸登录，当前阈值未标定，仅用于小组演示";
        else reason = "可录入人脸并使用刷脸登录";
        return FaceReadinessVO.builder().ready(ready).enrollmentReady(enrollment).vectorStoreReady(vectorReady)
                .encryptionKeyConfigured(key).faceServiceReachable(service.reachable()).weightsLoaded(service.ready())
                .thresholdCalibrated(thresholdCalibrated).demoMode(demoMode).effectiveThreshold(matchThreshold)
                .calibrationStatus(thresholdCalibrated ? "CALIBRATED" : demoMode ? "DEMO_MODE_UNCALIBRATED" : "DEMO_THRESHOLD_NOT_CALIBRATED")
                .reason(reason).build();
    }

    @Transactional
    public UserLoginVO login(FaceLoginDTO dto, String clientType) {
        try { return loginVerified(dto, clientType); }
        catch (RuntimeException error) {
            events.loginFailure(dto == null ? null : dto.getUsername());
            throw error;
        }
    }

    private UserLoginVO loginVerified(FaceLoginDTO dto, String clientType) {
        requireConfigured();
        if (dto == null || dto.getChallengeId() == null || dto.getChallengeId().isBlank()
                || dto.getChallengeId().length() > 80 || dto.getFrames() == null || dto.getFrames().size() != 3) {
            throw new BaseException("请重新申请人脸识别");
        }
        validateImages(dto.getFrames(), 3);
        String key = "face:capture:" + dto.getChallengeId();
        if (redis.get(key, String.class) == null
                || !redis.setIfAbsent("face:capture:used:" + dto.getChallengeId(), "1", Duration.ofMinutes(2))) {
            throw new BaseException("识别会话已过期或已使用，请重新尝试");
        }
        redis.delete(key);
        double[] probe = consistentAverage(embeddingClient.verifyFrames(dto.getFrames()).stream()
                .map(FaceEmbeddingClient.FaceResult::embedding).toList());
        SysUser requested = null;
        if (dto.getUsername() != null && !dto.getUsername().isBlank()) {
            requested = userMapper.findByUsername(dto.getUsername().trim());
            if (requested == null) throw new BaseException("人脸与账号不匹配");
            ensureUser(requested.getUserId());
            ensureNotLocked(requested);
            if (!eligible(templateMapper.selectById(requested.getUserId()))) throw new BaseException("该账号未录入可用人脸，请检查录入状态");
        }
        List<FaceVectorRepository.Candidate> candidates;
        try { candidates = vectors.search(probe, requested == null ? null : requested.getUserId()); }
        catch (Exception ignored) { throw new BaseException("人脸检索暂不可用，请使用密码登录"); }
        List<FaceVectorRepository.Candidate> matches = new ArrayList<>();
        for (FaceVectorRepository.Candidate candidate : candidates) {
            if (!Double.isFinite(candidate.score())) continue;
            UserFaceTemplate template = templateMapper.selectById(candidate.userId());
            SysUser user = userMapper.selectById(candidate.userId());
            if (user != null && !"1".equals(user.getStatus()) && eligible(template)
                    && Objects.equals(template.getTemplateVersion(), candidate.version())) matches.add(candidate);
        }
        matches.sort(java.util.Comparator.comparingDouble(FaceVectorRepository.Candidate::score).reversed());
        if (matches.isEmpty() || matches.get(0).score() < matchThreshold) {
            if (requested != null) loginFailService.incrementFailCount(requested.getUsername());
            throw new BaseException(requested == null ? "未识别到已录入用户" : "人脸与账号不匹配");
        }
        if (requested == null && matches.size() > 1 && matches.get(0).score() - matches.get(1).score() < ambiguityMargin) {
            throw new BaseException("匹配结果接近，请使用账号 + 人脸核验");
        }
        var best = matches.get(0);
        // A locking read sees the latest committed version, even under MySQL REPEATABLE READ.
        UserFaceTemplate current = templateMapper.lockByUserId(best.userId());
        if (!eligible(current) || !Objects.equals(current.getTemplateVersion(), best.version())) {
            throw new BaseException("人脸模板已更新或撤销，请重新登录");
        }
        SysUser user = userMapper.lockByUserId(best.userId());
        if (user == null || "1".equals(user.getStatus())) throw new BaseException("账号不存在或已停用");
        ensureNotLocked(user);
        UserLoginVO session = userService.faceLogin(best.userId(), clientType);
        events.success(best.userId(), best.userId(), "LOGIN", current.getTemplateVersion());
        return session;
    }

    private boolean eligible(UserFaceTemplate template) {
        return template != null && !template.isRevoked() && "READY".equals(template.getIndexStatus());
    }

    private SysUser ensureUser(Long id) {
        if (id == null) throw new BaseException("未获取当前用户");
        SysUser user = userMapper.selectById(id);
        if (user == null || "1".equals(user.getStatus())) throw new BaseException("账号不存在或已停用");
        return user;
    }

    private void ensureNotLocked(SysUser user) {
        if (loginFailService.isLocked(user.getUsername())) throw new BaseException("账号已被锁定，请稍后再试");
    }

    private void requireModelsReady() {
        if (!crypto.isConfigured()) throw new BaseException("录入暂不可用，请稍后重试或联系管理员");
        var health = embeddingClient.health();
        if (!health.reachable() || !health.ready()) throw new BaseException("录入暂不可用，请稍后重试或联系管理员");
    }

    private void requireConfigured() {
        FaceEnrollmentReadinessVO status = publicReadiness();
        if (!status.isReady()) throw new BaseException(status.getReason());
    }

    private static void validateImages(List<String> images, int maximum) {
        if (images.isEmpty() || images.size() > maximum || images.stream().anyMatch(s -> s == null || s.isBlank() || s.length() > 5_600_000)) {
            throw new BaseException("请提供 1 到 3 张有效图像，每张不超过 4 MB");
        }
    }

    private double[] consistentAverage(List<double[]> vectors) {
        if (vectors == null || vectors.isEmpty()) throw new BaseException("未提取到有效人脸特征");
        for (double[] vector : vectors) {
            if (vector == null || vector.length != 128 || Arrays.stream(vector).anyMatch(v -> !Double.isFinite(v))
                    || Arrays.stream(vector).map(v -> v * v).sum() <= 0) throw new BaseException("人脸特征无效");
        }
        for (int i = 0; i < vectors.size(); i++) for (int j = i + 1; j < vectors.size(); j++) {
            if (cosine(vectors.get(i), vectors.get(j)) < matchThreshold) throw new BaseException("多张画面人脸不一致，请仅采集同一人");
        }
        double[] average = new double[128];
        for (double[] vector : vectors) for (int i = 0; i < 128; i++) average[i] += vector[i];
        double norm = Math.sqrt(Arrays.stream(average).map(v -> v * v).sum());
        if (!Double.isFinite(norm) || norm == 0) throw new BaseException("人脸特征无效");
        for (int i = 0; i < 128; i++) average[i] /= norm;
        return average;
    }

    private static double cosine(double[] a, double[] b) {
        double dot = 0, an = 0, bn = 0;
        for (int i = 0; i < a.length; i++) { dot += a[i] * b[i]; an += a[i] * a[i]; bn += b[i] * b[i]; }
        return dot / Math.sqrt(an * bn);
    }
}
