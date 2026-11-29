package edu.campus.repair.auth;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final SecretKey key;
    private final JdbcTemplate jdbc;
    public JwtAuthenticationFilter(@Value("${app.jwt.secret}") String secret, JdbcTemplate jdbc) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)); this.jdbc = jdbc;
    }
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            try {
                var claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(header.substring(7)).getPayload();
                long userId = Long.parseLong(claims.getSubject());
                String jti = claims.getId();
                Integer active = jdbc.queryForObject("SELECT COUNT(*) FROM auth_session WHERE jti=? AND user_id=? AND revoked=FALSE AND expires_at>CURRENT_TIMESTAMP",
                    Integer.class, jti, userId);
                if (active != null && active == 1) {
                    AppUser user = jdbc.queryForObject("SELECT id,username,display_name FROM app_user WHERE id=? AND enabled=TRUE",
                        (rs, row) -> new AppUser(rs.getLong("id"), rs.getString("username"), rs.getString("display_name"), List.of()), userId);
                    List<org.springframework.security.core.GrantedAuthority> authorities = jdbc.query(
                        "SELECT DISTINCT p.code FROM app_permission p JOIN role_permission rp ON rp.permission_id=p.id JOIN user_role ur ON ur.role_id=rp.role_id WHERE ur.user_id=?",
                        (rs, row) -> (org.springframework.security.core.GrantedAuthority) () -> rs.getString(1), userId);
                    authorities.addAll(jdbc.query("SELECT r.code FROM app_role r JOIN user_role ur ON ur.role_id=r.id WHERE ur.user_id=?",
                        (rs, row) -> (org.springframework.security.core.GrantedAuthority) () -> "ROLE_" + rs.getString(1), userId));
                    var auth = new UsernamePasswordAuthenticationToken(user, null, authorities);
                    auth.setDetails(jti);
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (Exception ignored) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }
}
