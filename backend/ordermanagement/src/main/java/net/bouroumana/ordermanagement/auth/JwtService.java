package net.bouroumana.ordermanagement.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import net.bouroumana.ordermanagement.user.User;
import org.springframework.stereotype.Service;


import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {
    public static final String ISSUER = "ordermanagement";

    private final SecretKey key;
    private final Duration accessTokenTtl;

    public JwtService(JwtProperties properties){
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(properties.secret()));
        this.accessTokenTtl = properties.accessTokenTtl();
    }

    public AccessToken createAccessToken(User user){
        Instant now = Instant.now();
        Instant expiresAt = now.plus(accessTokenTtl);

        String value = Jwts.builder()
                .issuer(ISSUER)
                .subject(user.getId().toString())
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        return new AccessToken(value, expiresAt);


    }

    public Long verifyAccessToken(String token){
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(ISSUER)
                .clockSkewSeconds(60)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return Long.valueOf(claims.getSubject());
    }

}
