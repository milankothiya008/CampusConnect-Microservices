package com.campusconnect.userservice.audit;

/** What happened. One value for each important state change (SRS S12). */
public enum AuditAction {
    PASSWORD_RESET,
    PASSWORD_CHANGED,
    ACCOUNT_ACTIVATED,
    ACCOUNT_DEACTIVATED,
    ADMIN_ACCOUNT_CREATED,
    DEPARTMENT_CREATED,
    DEPARTMENT_UPDATED,
    BATCH_CREATED,
    BATCH_UPDATED
}
