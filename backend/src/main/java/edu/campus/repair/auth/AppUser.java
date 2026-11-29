package edu.campus.repair.auth;

import java.util.List;

public record AppUser(long id, String username, String displayName, List<String> authorities) {}
