package edu.campus.repair.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class BootstrapData implements CommandLineRunner {
    private final JdbcTemplate jdbc; private final PasswordEncoder encoder;
    public BootstrapData(JdbcTemplate jdbc, PasswordEncoder encoder) { this.jdbc=jdbc; this.encoder=encoder; }
    @Override public void run(String... args) {
        ensureUser("student_demo","学生演示", "STUDENT");
        ensureUser("technician_demo","维修演示", "TECHNICIAN");
        ensureUser("admin_demo","管理员演示", "DORM_ADMIN");
    }
    private void ensureUser(String name, String displayName, String role) {
        Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE username=?", Integer.class, name);
        if (count == null || count == 0) {
            jdbc.update("INSERT INTO app_user(username,password_hash,display_name) VALUES(?,?,?)",name,encoder.encode("Dorm1234"),displayName);
            jdbc.update("INSERT INTO user_role(user_id,role_id) SELECT u.id,r.id FROM app_user u JOIN app_role r ON r.code=? WHERE u.username=?",role,name);
        }
    }
}
