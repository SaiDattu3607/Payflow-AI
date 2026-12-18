package com.payflow.security;

import java.util.Locale;
import java.util.UUID;

import com.payflow.entity.User;
import com.payflow.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class PayflowUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public PayflowUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public PayflowUserDetails loadUserByUsername(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
        return new PayflowUserDetails(user);
    }

    public PayflowUserDetails loadUserById(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User no longer exists"));
        return new PayflowUserDetails(user);
    }
}
