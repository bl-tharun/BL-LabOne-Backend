package com.bridgelabz.labone.filter;

import com.bridgelabz.labone.config.RequestContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

// After Spring's RequestContextFilter (-105), which binds the request scope, and before Spring Security (-100),
// so authentication log lines carry the request ID too.
@Component
@Order(-104)
public class HttpRequestContextFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String MDC_REQUEST_ID = "requestId";

    private final RequestContext requestContext;

    public HttpRequestContextFilter(RequestContext requestContext) {
        this.requestContext = requestContext;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        // Always generated here: audit_log.request_id must not be chosen by the caller.
        String requestId = UUID.randomUUID().toString();

        requestContext.setRequestId(requestId);
        requestContext.setIpAddress(request.getRemoteAddr());
        response.setHeader(REQUEST_ID_HEADER, requestId);
        MDC.put(MDC_REQUEST_ID, requestId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_REQUEST_ID);
        }
    }
}
