package com.bhanu.zorvyn.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationManager implements ReactiveAuthenticationManager {

    private final JwtUtil jwtUtil;

    @Override
    public Mono<Authentication> authenticate(Authentication authentication) {
        String token = authentication.getCredentials().toString();

        return Mono.just(token)
            .filter(jwtUtil::validateToken)
            .map(validToken -> {
                String username = jwtUtil.extractUsername(validToken);
                List<String> roles = jwtUtil.extractRoles(validToken);
                String clientId = jwtUtil.extractClientId(validToken);

                List<SimpleGrantedAuthority> authorities = roles.stream()
                    .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .collect(Collectors.toList());

                log.debug("Authenticated user: {}, roles: {}, clientId: {}", username, roles, clientId);

                UsernamePasswordAuthenticationToken auth = 
                    new UsernamePasswordAuthenticationToken(username, null, authorities);
                auth.setDetails(clientId);
                
                return (Authentication) auth;
            })
            .switchIfEmpty(Mono.empty());
    }
}
