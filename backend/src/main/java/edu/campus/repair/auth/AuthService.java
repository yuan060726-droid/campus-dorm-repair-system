package edu.campus.repair.auth;

import edu.campus.repair.common.ApiResponse;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

@Service
public class AuthService {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final SecretKey key;
    private final long expirationMinutes;

    public AuthService(JdbcTemplate jdbc, PasswordEncoder encoder,
        @Value("${app.jwt.secret}") String secret,
        @Value("${app.jwt.expiration-minutes:120}") long expirationMinutes) {
        this.jdbc = jdbc; this.encoder = encoder;
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMinutes = expirationMinutes;
    }

    public void register(AuthDtos.RegisterRequest request) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE username=?", Integer.class, request.username());
        if (count != null && count > 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "用户名已存在");
        jdbc.update("INSERT INTO app_user(username,password_hash,display_name) VALUES(?,?,?)",
            request.username(), encoder.encode(request.password()), request.displayName());
        long userId = jdbc.queryForObject("SELECT id FROM app_user WHERE username=?", Long.class, request.username());
        jdbc.update("INSERT INTO user_role(user_id,role_id) SELECT ?,id FROM app_role WHERE code='STUDENT'", userId);
    }

    public AuthDtos.LoginResponse login(AuthDtos.LoginRequest request) {
        var users = jdbc.query("SELECT id,username,password_hash,display_name,enabled FROM app_user WHERE username=?",
            (rs, row) -> new Object[]{rs.getLong("id"), rs.getString("username"), rs.getString("password_hash"),
                rs.getString("display_name"), rs.getBoolean("enabled")}, request.username());
        if (users.isEmpty() || !Boolean.TRUE.equals(users.get(0)[4]) ||
            !encoder.matches(request.password(), (String) users.get(0)[2]))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        long id = (long) users.get(0)[0];
        String role = jdbc.query("SELECT r.code FROM app_role r JOIN user_role ur ON ur.role_id=r.id WHERE ur.user_id=? ORDER BY r.id LIMIT 1",
            rs -> rs.next() ? rs.getString(1) : "STUDENT", id);
        Instant now = Instant.now(), expiry = now.plus(expirationMinutes, ChronoUnit.MINUTES);
        String jti = UUID.randomUUID().toString();
        String token = Jwts.builder().subject(Long.toString(id)).id(jti).issuedAt(Date.from(now))
            .expiration(Date.from(expiry)).signWith(key).compact();
        jdbc.update("INSERT INTO auth_session(jti,user_id,expires_at) VALUES(?,?,?)",
            jti, id, Timestamp.from(expiry));
        return new AuthDtos.LoginResponse(token, (String) users.get(0)[1], (String) users.get(0)[3], role);
    }

    public void logout(String jti) {
        if (jti != null) jdbc.update("UPDATE auth_session SET revoked=TRUE WHERE jti=?", jti);
    }
}
