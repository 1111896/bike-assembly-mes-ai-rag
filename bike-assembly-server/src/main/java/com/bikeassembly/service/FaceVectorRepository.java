package com.bikeassembly.service;

import com.bikeassembly.exception.BaseException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Repository
public class FaceVectorRepository {
    private final JdbcTemplate jdbc;
    private final boolean enabled;

    public FaceVectorRepository(@Qualifier("aiPgVectorJdbcTemplate") ObjectProvider<JdbcTemplate> jdbc,
                                @Value("${ai.face.vector-enabled:false}") boolean enabled) {
        this.jdbc = jdbc.getIfAvailable();
        this.enabled = enabled;
    }

    public boolean isEnabled() { return enabled && jdbc != null; }

    public boolean isReady() {
        if (!isEnabled()) return false;
        try {
            return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM pg_attribute WHERE attrelid = to_regclass('face_auth.face_vector') AND attname = 'embedding' AND format_type(atttypid, atttypmod) = 'vector(128)')", Boolean.class));
        } catch (Exception ignored) { return false; }
    }

    public void upsert(Long userId, String version, double[] embedding) {
        requireEnabled();
        jdbc.update("INSERT INTO face_auth.face_vector (user_id, template_version, embedding) VALUES (?, ?, CAST(? AS vector)) ON CONFLICT (user_id) DO UPDATE SET template_version = EXCLUDED.template_version, embedding = EXCLUDED.embedding, updated_at = NOW()",
                userId, version, vector(embedding));
    }

    public void delete(Long userId) {
        requireEnabled();
        jdbc.update("DELETE FROM face_auth.face_vector WHERE user_id = ?", userId);
    }

    /** Exact search over the classroom-size gallery; MySQL eligibility is checked before choosing top two. */
    public List<Candidate> search(double[] probe, Long userId) {
        requireEnabled();
        String sql = "SELECT user_id, template_version, 1 - (embedding <=> CAST(? AS vector)) AS score FROM face_auth.face_vector";
        return userId == null
                ? jdbc.query(sql + " ORDER BY score DESC, user_id", (rs, row) -> new Candidate(rs.getLong("user_id"), rs.getString("template_version"), rs.getDouble("score")), vector(probe))
                : jdbc.query(sql + " WHERE user_id = ? ORDER BY score DESC", (rs, row) -> new Candidate(rs.getLong("user_id"), rs.getString("template_version"), rs.getDouble("score")), vector(probe), userId);
    }

    private void requireEnabled() {
        if (!isEnabled()) throw new BaseException("人脸向量库尚未启用");
    }

    private static String vector(double[] values) {
        if (values == null || values.length != 128 || Arrays.stream(values).anyMatch(v -> !Double.isFinite(v))
                || Arrays.stream(values).map(v -> v * v).sum() <= 0) throw new BaseException("人脸特征无效");
        return Arrays.stream(values).mapToObj(Double::toString).collect(Collectors.joining(",", "[", "]"));
    }

    public record Candidate(Long userId, String version, double score) { }
}
