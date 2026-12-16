package com.collegedesk.config;

import com.collegedesk.common.JsonErrors;
import com.collegedesk.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${app.cors.allowed-origins}")
    private String originsRaw;

    private List<String> origins() { return Arrays.stream(originsRaw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList(); }

    private static RequestMatcher m(String pattern) { return new AntPathRequestMatcher(pattern); }
    private static RequestMatcher m(HttpMethod method, String pattern) { return new AntPathRequestMatcher(pattern, method.name()); }

    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    /** Not used for login (AuthController verifies credentials itself) but stops Boot generating a default user. */
    @Bean
    public UserDetailsService userDetailsService(UserRepository users) {
        return username -> users.findByUsernameIgnoreCase(username)
                .map(u -> org.springframework.security.core.userdetails.User.withUsername(u.getUsername())
                        .password(u.getPassword()).roles(u.getRole().name()).disabled(!u.isActive()).build())
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration c = new CorsConfiguration();
        c.setAllowedOriginPatterns(origins());
        c.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        c.setAllowedHeaders(List.of("*"));
        c.setAllowCredentials(true);
        c.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource src = new UrlBasedCorsConfigurationSource();
        src.registerCorsConfiguration("/**", c);
        return src;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())   // cookie-session JSON API; OriginCheckFilter guards unsafe methods
            .formLogin(f -> f.disable())
            .httpBasic(b -> b.disable())
            .logout(l -> l.disable())
            .headers(h -> h.frameOptions(f -> f.sameOrigin()))   // H2 console
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> JsonErrors.write(res, 401, "Authentication required"))
                .accessDeniedHandler((req, res, ex) -> JsonErrors.write(res, 403, "Access denied")))
            .addFilterBefore(new OriginCheckFilter(origins()), UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(a -> a
                // public
                .requestMatchers(m("/api/v1/auth/login"), m("/api/v1/auth/signup"),
                        m("/api/v1/auth/forgot-password"), m("/api/v1/auth/reset-password"),
                        m("/api/v1/health"), m(HttpMethod.GET, "/api/v1/departments"), m("/swagger-ui/**"), m("/swagger-ui.html"),
                        m("/v3/api-docs/**"), m("/h2-console/**")).permitAll()
                // any logged-in user
                .requestMatchers(m("/api/v1/auth/**")).authenticated()
                .requestMatchers(m(HttpMethod.PATCH, "/api/v1/notifications/*/seen")).authenticated()
                .requestMatchers(m(HttpMethod.PATCH, "/api/v1/notifications/read-all")).authenticated()
                // admin only
                .requestMatchers(m("/api/v1/admin/**")).hasRole("ADMIN")
                // fees: students may only read (and the controller filters to their own rows)
                .requestMatchers(m(HttpMethod.GET, "/api/v1/fee-payments/**")).hasAnyRole("ADMIN", "STUDENT")
                .requestMatchers(m("/api/v1/fee-payments/**")).hasRole("ADMIN")
                // students may submit a leave request
                .requestMatchers(m(HttpMethod.POST, "/api/v1/leave-requests")).authenticated()
                // students pay fees and upload their own work
                .requestMatchers(m(HttpMethod.POST, "/api/v1/payments/**")).hasRole("STUDENT")
                .requestMatchers(m(HttpMethod.POST, "/api/v1/submissions")).hasRole("STUDENT")
                // reads: everyone logged in (controllers scope student data to own records)
                .requestMatchers(m(HttpMethod.GET, "/api/v1/**")).authenticated()
                // writes: faculty + admin
                .requestMatchers(m("/api/v1/attendance/**"), m("/api/v1/exams/**"), m("/api/v1/exam-results/**"),
                        m("/api/v1/assignments/**"), m("/api/v1/announcements/**"),
                        m("/api/v1/leave-requests/**"), m("/api/v1/notifications/**"),
                        m("/api/v1/submissions/**"), m("/api/v1/materials/**"))
                        .hasAnyRole("ADMIN", "FACULTY")
                // everything else (departments, courses, students, timetable, hall tickets ...): admin
                .anyRequest().hasRole("ADMIN"));
        return http.build();
    }
}
