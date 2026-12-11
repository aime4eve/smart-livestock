package com.smartlivestock.shared.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.MissingServletRequestParameterException;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Unit tests for the conflict/bad-request mappings added for issues #66 and
 * #61: a unique-constraint {@link DataIntegrityViolationException} behind a
 * lost race answers 409 DUPLICATE_RESOURCE (instead of the generic state
 * conflict), any other integrity violation keeps the generic data-conflict
 * treatment, and a missing required request parameter gets a localized 400
 * VALIDATION_ERROR.
 */
class GlobalExceptionHandlerConflictMappingTest {

    private static final String DUPLICATE_TEXT = "Resource already exists; do not add it again";
    private static final String MISSING_PARAM_TEXT = "Missing required parameter: {0}";
    private static final String DATA_CONFLICT_TEXT = "Data constraint conflict; the operation was not completed";

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        StaticMessageSource messages = new StaticMessageSource();
        messages.addMessage("common.duplicateResource", Locale.ENGLISH, DUPLICATE_TEXT);
        messages.addMessage("common.missingParameter", Locale.ENGLISH, MISSING_PARAM_TEXT);
        messages.addMessage("error.dataIntegrityConflict", Locale.ENGLISH, DATA_CONFLICT_TEXT);
        handler = new GlobalExceptionHandler(new MessageResolver(messages));
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void uniqueConstraintViolationMapsToDuplicateResource409() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException(
                "could not execute statement",
                new RuntimeException("ERROR: duplicate key value violates unique constraint "
                        + "\"uq_devices_code_active\""));

        ResponseEntity<ApiResponse<Void>> response =
                handler.handleDataIntegrityViolation(ex, new MockHttpServletRequest());

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(ErrorCode.DUPLICATE_RESOURCE.name(), response.getBody().getCode());
        assertEquals(DUPLICATE_TEXT, response.getBody().getMessage());
    }

    @Test
    void nonUniqueConstraintViolationKeepsGenericDataConflict() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException(
                "could not execute statement",
                new RuntimeException("ERROR: insert or update on table \"devices\" "
                        + "violates foreign key constraint \"fk_devices_tenant\""));

        ResponseEntity<ApiResponse<Void>> response =
                handler.handleDataIntegrityViolation(ex, new MockHttpServletRequest());

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(ErrorCode.STATE_CONFLICT.name(), response.getBody().getCode());
        assertEquals(DATA_CONFLICT_TEXT, response.getBody().getMessage());
    }

    @Test
    void missingRequestParameterIsLocalizedBadRequest() throws Exception {
        MissingServletRequestParameterException ex =
                new MissingServletRequestParameterException("ticket", "String");

        ResponseEntity<ApiResponse<Void>> response =
                handler.handleServletRequestBinding(ex, new MockHttpServletRequest());

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(ErrorCode.VALIDATION_ERROR.name(), response.getBody().getCode());
        assertNotNull(response.getBody());
        assertEquals("Missing required parameter: ticket", response.getBody().getMessage());
    }
}
