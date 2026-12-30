package com.thinklab.domain.exception;

import com.thinklab.kit.domain.BusinessException;

/**
 * Domain Exception: the external identity provider refused or answered something unusable. One that is down is the kit's 503.
 *
 * <p>RFC 7807 mapping: HTTP 502 Bad Gateway.
 */
public class IdentityProviderUnavailableException extends BusinessException {

    private static final String ERROR_CODE = "ERR-FED-00502";

    public IdentityProviderUnavailableException(String message) {
        super(ERROR_CODE, message);
    }
}
