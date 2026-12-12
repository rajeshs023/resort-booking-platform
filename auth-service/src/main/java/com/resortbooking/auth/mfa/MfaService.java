package com.resortbooking.auth.mfa;

import com.resortbooking.auth.user.User;
import com.resortbooking.auth.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

@Service
public class MfaService {

    private final MfaChallengeRepository challenges;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;
    private final long ttlMinutes;
    private final int maxAttempts;
    private final SecureRandom random = new SecureRandom();

    public MfaService(MfaChallengeRepository challenges,
                      UserRepository users,
                      PasswordEncoder encoder,
                      ApplicationEventPublisher publisher,
                      Clock clock,
                      @Value("${app.mfa.code-ttl-minutes:5}") long ttlMinutes,
                      @Value("${app.mfa.max-attempts:5}") int maxAttempts) {
        this.challenges = challenges;
        this.users = users;
        this.encoder = encoder;
        this.publisher = publisher;
        this.clock = clock;
        this.ttlMinutes = ttlMinutes;
        this.maxAttempts = maxAttempts;
    }

    /** Creates a 6-digit code, stores only its hash, and asks notification-service to email it. */
    @Transactional
    public UUID startChallenge(User user) {
        challenges.deleteByUserId(user.getId());
        String code = String.format("%06d", random.nextInt(1_000_000));
        MfaChallenge challenge = new MfaChallenge(user.getId(), encoder.encode(code),
                clock.instant().plus(Duration.ofMinutes(ttlMinutes)));
        MfaChallenge saved = challenges.save(challenge);
        publisher.publishEvent(new OtpRequested(user.getEmail(), code, ttlMinutes));
        return saved.getId();
    }

    /**
     * Checks the code. A wrong guess must still be counted, so this method does not roll back on
     * the 401 it throws. Every failure returns the same message so callers cannot tell why.
     */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public User verify(UUID challengeId, String code) {
        MfaChallenge challenge = challenges.findForUpdate(challengeId).orElseThrow(MfaService::invalid);

        if (challenge.getExpiresAt().isBefore(clock.instant()) || challenge.getAttempts() >= maxAttempts) {
            challenges.delete(challenge);
            throw invalid();
        }
        if (!encoder.matches(code, challenge.getCodeHash())) {
            challenge.incrementAttempts();
            throw invalid();
        }
        challenges.delete(challenge);
        return users.findById(challenge.getUserId()).orElseThrow(MfaService::invalid);
    }

    /** Removes challenges that expired without being used. */
    @Transactional
    public int purgeExpired() {
        return challenges.deleteExpired(clock.instant());
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired code");
    }
}
