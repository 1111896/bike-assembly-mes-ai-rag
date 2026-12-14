package com.bikeassembly.service;

import com.bikeassembly.exception.BaseException;
import com.bikeassembly.mapper.FaceEventMapper;
import com.bikeassembly.mapper.SysUserMapper;
import com.bikeassembly.mapper.UserFaceTemplateMapper;
import com.bikeassembly.vo.FaceEventVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class FaceEventService {
    private final FaceEventMapper events;
    private final UserFaceTemplateMapper templates;
    private final SysUserMapper users;

    public void success(Long userId, Long actorId, String action, String version) {
        events.append(userId, actorId, action, "SUCCESS", version);
    }

    /** Keep worker failure status, retry job and history in the same transaction. */
    public void syncFailure(Long userId, String action, String version) {
        events.append(userId, null, action, "FAILURE", version);
    }

    /** Failure survives the rejected authentication transaction; never include exception text. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void failure(Long userId, Long actorId, String action) {
        if (userId == null) return;
        try {
            if (users.selectById(userId) != null) {
                String version = templates.versionByUserId(userId);
                events.append(userId, actorId, "ENROLL".equals(action) && version != null ? "UPDATE" : action, "FAILURE", version);
            }
        } catch (Exception ignored) {
            log.warn("人脸操作记录暂不可用");
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void loginFailure(String username) {
        // An anonymous 1:N rejection cannot safely be attributed to any enrolled user.
        if (username == null || username.isBlank()) return;
        try {
            var user = users.findByUsername(username.trim());
            if (user != null) events.append(user.getUserId(), null, "LOGIN", "FAILURE", templates.versionByUserId(user.getUserId()));
        } catch (Exception ignored) {
            log.warn("人脸操作记录暂不可用");
        }
    }

    public List<FaceEventVO> recent(Long userId) {
        if (userId == null) throw new BaseException("请先登录");
        return events.recent(userId);
    }
}
