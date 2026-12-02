package com.kpr.pip.security;

import com.kpr.pip.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Loads {@link UserPrincipal} records by case-insensitive email address for Spring Security authentication.
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        if (username == null || username.isBlank()) {
            throw new UsernameNotFoundException("User email must not be blank.");
        }

        String normalizedEmail = username.trim();
        return userRepository.findByEmailIgnoreCase(normalizedEmail)
            .map(UserPrincipal::fromUser)
            .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + normalizedEmail));
    }
}
