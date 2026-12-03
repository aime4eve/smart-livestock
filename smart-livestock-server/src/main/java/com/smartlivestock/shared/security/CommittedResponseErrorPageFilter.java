package com.smartlivestock.shared.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Ends the container's error-page INCLUDE for an already committed response
 * before the security chain and Spring MVC can see it (issue #43).
 * <p>
 * When a request fails after its response was committed (an SSE stream or a
 * download whose client went away), the Servlet container renders the error
 * page with an INCLUDE dispatch, because status and headers are long gone.
 * That include is pointless (nobody is left to read it) and harmful: the
 * security chain rejects it for anonymous endpoints, Spring MVC replays and
 * consumes the pending async result while handling the error page, and both
 * log at ERROR or WARN. Ending the dispatch here keeps the async result for
 * the ASYNC dispatch that the application already queued, which is where the
 * failure is handled quietly.
 * <p>
 * Other includes are passed through untouched, so a servlet-side include
 * added later keeps working.
 */
public class CommittedResponseErrorPageFilter implements Filter {

    static final String INCLUDE_REQUEST_URI_ATTRIBUTE = "jakarta.servlet.include.request_uri";

    private final String errorPagePath;

    /**
     * @param errorPagePath the error page location as configured through
     *                      {@code server.error.path}; a relative value is
     *                      taken as relative to the context root, as in this
     *                      application (the DispatcherServlet is mapped there)
     */
    public CommittedResponseErrorPageFilter(String errorPagePath) {
        this.errorPagePath = errorPagePath.startsWith("/") ? errorPagePath : "/" + errorPagePath;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest httpRequest
                && response instanceof HttpServletResponse httpResponse
                && endsHere(httpRequest, httpResponse)) {
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean endsHere(HttpServletRequest request, HttpServletResponse response) {
        return request.getDispatcherType() == DispatcherType.INCLUDE
                && response.isCommitted()
                && (request.getContextPath() + errorPagePath)
                        .equals(request.getAttribute(INCLUDE_REQUEST_URI_ATTRIBUTE));
    }
}
