package com.marketplace.service;

import com.marketplace.dto.AuthDtos;
import com.marketplace.entity.SellerProfile;
import com.marketplace.entity.User;
import com.marketplace.entity.UserAuditLog;
import com.marketplace.repository.SellerProfileRepository;
import com.marketplace.repository.UserAuditLogRepository;
import com.marketplace.repository.UserRepository;
import com.marketplace.security.JwtService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final SellerProfileRepository sellerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserAuditLogRepository auditLogRepository;

    @Autowired
    public AuthService(
        UserRepository userRepository,
        SellerProfileRepository sellerRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        UserAuditLogRepository auditLogRepository
    ) {
        this.userRepository = userRepository;
        this.sellerRepository = sellerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditLogRepository = auditLogRepository;
    }

    public AuthService(
        UserRepository userRepository,
        SellerProfileRepository sellerRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService
    ) {
        this(userRepository, sellerRepository, passwordEncoder, jwtService, null);
    }

    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }

        User.Role role = request.role() == null ? User.Role.CUSTOMER : request.role();
        if (role == User.Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot register an administrator");
        }

        User user = new User();
        user.setEmail(request.email().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setRole(role);
        user = userRepository.save(user);

        if (role == User.Role.SELLER) {
            if (request.shopName() == null || request.shopName().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "shopName is required for sellers");
            }
            SellerProfile seller = new SellerProfile();
            seller.setUser(user);
            seller.setShopName(request.shopName().trim());
            sellerRepository.save(seller);
        }

        if (auditLogRepository != null) {
            UserAuditLog log = new UserAuditLog();
            log.setActorEmail("SYSTEM");
            log.setTargetUser(user);
            log.setAction("CREATE_USER");
            log.setOldValue(null);
            log.setNewValue(user.getRole().name());
            log.setDetails("self-registration");
            auditLogRepository.save(log);
        }

        return buildResponse(user);
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim().toLowerCase())
            .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid credentials");
        }
        return buildResponse(user);
    }

    private AuthDtos.AuthResponse buildResponse(User user) {
        String token = jwtService.generateToken(user.getEmail(), user.getRole().name());
        return new AuthDtos.AuthResponse(token, user.getId(), user.getEmail(), user.getRole().name());
    }
}
