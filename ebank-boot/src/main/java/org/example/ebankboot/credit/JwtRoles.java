package org.example.ebankboot.credit;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.access.AccessDeniedException;
import java.util.List;
import java.util.Map;
public final class JwtRoles {
    private JwtRoles() { }
    public static void require(Jwt jwt, String role) {
        Object realm = jwt.getClaim("realm_access");
        Object roles = realm instanceof Map<?, ?> map ? map.get("roles") : null;
        if (!(roles instanceof List<?> list) || !list.contains(role)) throw new AccessDeniedException("Rôle requis : " + role);
    }
}
