package com.collegedesk.config;

import com.collegedesk.common.JsonErrors;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Lightweight CSRF defence for a cookie-session JSON API: state-changing requests that carry an
 * Origin header must come from an allowed origin (or the API's own host).
 */
public class OriginCheckFilter extends OncePerRequestFilter {
    private static final Set<String> UNSAFE = Set.of("POST", "PUT", "PATCH", "DELETE");
    private final List<Pattern> allowed;

    public OriginCheckFilter(List<String> origins) {
        this.allowed = origins.stream().map(String::trim).filter(s -> !s.isEmpty())
                .map(o -> Pattern.compile(Arrays.stream(o.split("\\*", -1)).map(Pattern::quote)
                        .collect(Collectors.joining(".*"))))
                .toList();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String origin = req.getHeader("Origin");
        if (origin != null && UNSAFE.contains(req.getMethod())) {
            boolean sameHost = origin.equals(req.getScheme() + "://" + req.getHeader("Host"));
            boolean ok = sameHost || allowed.stream().anyMatch(p -> p.matcher(origin).matches());
            if (!ok) {
                JsonErrors.write(res, 403, "Origin not allowed");
                return;
            }
        }
        chain.doFilter(req, res);
    }
}
