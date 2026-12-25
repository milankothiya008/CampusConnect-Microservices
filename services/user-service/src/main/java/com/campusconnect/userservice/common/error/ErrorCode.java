package com.campusconnect.userservice.common.error;

import org.springframework.http.HttpStatus;

/**
 * Every error this service can return, in one place.
 *
 * <p>Each code fixes its HTTP status, so the same problem always gets the same status, and a reviewer
 * can see the whole error contract of the API in this one file.
 */
public enum ErrorCode {

    // 400: the request itself is wrong
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Some fields are invalid."),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "The request body is missing or is not valid JSON for this endpoint."),
    EMAIL_NOT_STUDENT_FORMAT(HttpStatus.BAD_REQUEST, "This is not a student email address."),
    EMAIL_NOT_FACULTY_FORMAT(HttpStatus.BAD_REQUEST, "This is not a faculty email address."),
    DEPARTMENT_NOT_ACTIVE(HttpStatus.BAD_REQUEST, "Your department is not open for registration."),
    BATCH_NOT_ACTIVE(HttpStatus.BAD_REQUEST, "Your batch is not open for registration."),
    VERIFICATION_FAILED(HttpStatus.BAD_REQUEST, "The code is wrong or has expired."),
    INVALID_UPLOAD(HttpStatus.BAD_REQUEST, "This upload could not be confirmed. Please upload the photo again."),
    INVALID_PARAMETER(HttpStatus.BAD_REQUEST, "A query parameter or a value in the URL is missing or invalid."),
    RESET_SESSION_EXPIRED(HttpStatus.BAD_REQUEST, "Your password reset has expired. Please request a new code."),
    INVALID_CURRENT_PASSWORD(HttpStatus.BAD_REQUEST, "Your current password is wrong."),
    PASSWORD_UNCHANGED(HttpStatus.BAD_REQUEST, "Choose a password that is different from your current one."),

    // 401: who are you? / 403: not allowed / 404, 405, 415: no such endpoint, method or body format
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid email or password."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "Your session has ended. Please sign in again."),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Please sign in."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "You are not allowed to do this."),
    ACCOUNT_DISABLED(HttpStatus.FORBIDDEN, "This account has been deactivated. Contact the university admin."),
    DEPARTMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "There is no department with this code."),
    BATCH_NOT_FOUND(HttpStatus.NOT_FOUND, "There is no batch with this code."),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "User not found."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Not found."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "This method is not allowed here."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Send the body as application/json."),

    // 409: conflicts with data that already exists
    DEPARTMENT_ALREADY_EXISTS(HttpStatus.CONFLICT, "A department with this code already exists."),
    BATCH_ALREADY_EXISTS(HttpStatus.CONFLICT, "A batch with this code already exists."),
    CANNOT_CHANGE_ADMIN(HttpStatus.CONFLICT, "The admin account can't be deactivated."),
    PHONE_ALREADY_IN_USE(HttpStatus.CONFLICT, "This mobile number is already linked to another account."),
    ACCOUNT_ALREADY_EXISTS(HttpStatus.CONFLICT, "This email is already verified. Please sign in."),

    // 429: slow down
    RESEND_TOO_SOON(HttpStatus.TOO_MANY_REQUESTS, "Please wait before requesting another code."),
    CODE_LIMIT_REACHED(HttpStatus.TOO_MANY_REQUESTS, "Too many codes were requested for this email. Try again later."),
    TOO_MANY_LOGIN_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "Too many sign-in attempts. Please try again later."),

    // 500: our fault; details go to the log, never to the client
    MEDIA_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "Photo uploads are not available right now."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong on our side. Please try again.");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
