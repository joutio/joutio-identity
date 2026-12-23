package com.joutio.identity.application.entity;

import com.joutio.identity.application.aggregate.UserReportThreadAggregate;
import com.joutio.identity.domain.identifier.UserReportIdentifier;
import com.joutio.identity.domain.model.UserReportStatus;
import org.jmolecules.ddd.types.Entity;

/** Un signalement du fil : ouvert jusqu'à la décision de l'administration. */
public class UserReportEntity implements Entity<UserReportThreadAggregate, UserReportIdentifier> {

    private final UserReportIdentifier id;
    private UserReportStatus status = UserReportStatus.OPEN;

    public UserReportEntity(UserReportIdentifier id) {
        this.id = id;
    }

    @Override
    public UserReportIdentifier getId() {
        return id;
    }

    public boolean isOpen() {
        return status == UserReportStatus.OPEN;
    }

    public void review(UserReportStatus decision) {
        this.status = decision;
    }

    /** Une entité se reconnaît à son identité. */
    @Override
    public boolean equals(Object other) {
        return other instanceof UserReportEntity entity && id.equals(entity.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
