package com.joutio.identity.infrastructure.in.scheduler;

import com.joutio.identity.application.service.SuspensionExpiryService;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Déclenche à intervalle régulier la réintégration des suspensions échues. */
@Component
@PrimaryAdapter
public class SuspensionExpirySweeper {

    private final SuspensionExpiryService suspensionExpiry;

    public SuspensionExpirySweeper(SuspensionExpiryService suspensionExpiry) {
        this.suspensionExpiry = suspensionExpiry;
    }

    @Scheduled(fixedDelayString = "${joutio.account-suspension.sweep-interval-ms:60000}")
    public void reinstateExpiredSuspensions() {
        suspensionExpiry.reinstateExpiredSuspensions();
    }
}
