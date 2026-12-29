package com.thinklab.domain.exception;

import com.thinklab.kit.domain.BusinessException;

/**
 * Domain Exception: the caller's role may not administer identity providers or links (ADR-035).
 *
 * <p>RFC 7807 mapping: HTTP 403 Forbidden.
 */
public class AdministratorRequiredException extends BusinessException {

    private static final String ERROR_CODE = "ERR-FED-00403";

    public AdministratorRequiredException() {
        super(ERROR_CODE, "Only an administrator may manage identity providers and links.");
    }
}
