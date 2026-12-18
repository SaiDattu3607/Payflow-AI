package com.payflow.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import com.payflow.dto.LoginRequest;
import com.payflow.dto.LoginResponse;
import com.payflow.dto.RegisterRequest;
import com.payflow.dto.UserResponse;
import com.payflow.entity.User;
import com.payflow.entity.Wallet;
import com.payflow.exception.DuplicateEmailException;
import com.payflow.exception.InvalidCredentialsException;
import com.payflow.exception.InvalidRequestException;
import com.payflow.repository.UserRepository;
import com.payflow.repository.WalletRepository;
import com.payflow.security.JwtService;
import com.payflow.security.PayflowUserDetails;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            WalletRepository walletRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidRequestException("Password must not exceed 72 UTF-8 bytes");
        }

        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()) {
            throw new DuplicateEmailException();
        }

        User user = new User(request.name().trim(), normalizedEmail, passwordEncoder.encode(request.password()));
        try {
            userRepository.saveAndFlush(user);
            walletRepository.saveAndFlush(new Wallet(user, BigDecimal.ZERO));
        } catch (DataIntegrityViolationException exception) {
            if (isDuplicateEmail(exception)) {
                throw new DuplicateEmailException();
            }
            throw exception;
        }
        return UserResponse.from(user);
    }

    public LoginResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(normalizedEmail, request.password()));
        } catch (BadCredentialsException | UsernameNotFoundException exception) {
            throw new InvalidCredentialsException();
        }

        PayflowUserDetails user = (PayflowUserDetails) authentication.getPrincipal();
        return new LoginResponse(
                jwtService.generateToken(user.getUserId()),
                "Bearer",
                jwtService.getExpirationSeconds(),
                new UserResponse(user.getUserId(), user.getName(), user.getUsername(), user.getCreatedAt()));
    }

    private boolean isDuplicateEmail(DataIntegrityViolationException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                return "uq_users_email".equals(violation.getConstraintName());
            }
        }
        return false;
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
