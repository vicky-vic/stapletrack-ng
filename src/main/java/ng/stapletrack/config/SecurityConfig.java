package ng.stapletrack.config;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Public visitors can read every chart page and the JSON API. Only the admin can
 * open /admin/**, which is where data gets imported. There is one admin account;
 * its credentials come from configuration (ADMIN_USERNAME / ADMIN_PASSWORD), never
 * from source code.
 */
@Configuration
public class SecurityConfig {

	private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
			.authorizeHttpRequests(auth -> auth
				.requestMatchers("/admin/**").hasRole("ADMIN")
				.anyRequest().permitAll())
			.formLogin(form -> form
				.loginPage("/login")
				.defaultSuccessUrl("/admin/upload", true)
				.permitAll())
			.logout(logout -> logout
				.logoutSuccessUrl("/login?logout")
				.permitAll());
		return http.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	/**
	 * If no admin password is configured, a random one is generated and printed in the
	 * log once at startup, so a fresh checkout still runs but never has a guessable default.
	 */
	@Bean
	UserDetailsService adminUser(
			@Value("${stapletrack.admin.username}") String username,
			@Value("${stapletrack.admin.password}") String password,
			PasswordEncoder encoder) {
		if (password == null || password.isBlank()) {
			password = UUID.randomUUID().toString();
			log.warn("No admin password set (ADMIN_PASSWORD). Generated one for this run: {}", password);
		}
		return new InMemoryUserDetailsManager(User.withUsername(username)
				.password(encoder.encode(password))
				.roles("ADMIN")
				.build());
	}

}
