package com.resortbooking.auth.mfa;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MfaCleanupJob {

    private final MfaService mfaService;

    public MfaCleanupJob(MfaService mfaService) {
        this.mfaService = mfaService;
    }

    @Scheduled(fixedDelayString = "${app.mfa.cleanup-ms:600000}", initialDelayString = "${app.mfa.cleanup-ms:600000}")
    public void purge() {
        mfaService.purgeExpired();
    }
}
